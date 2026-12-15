package com.example.sync

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.AetherApplication
import com.example.domain.model.Profile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

data class AutoSyncOutcome(
    val synced: Boolean,
    val alreadyRunning: Boolean = false,
    val channelsCount: Int = 0,
    val vodCount: Int = 0,
    val seriesCount: Int = 0,
    val epgProgramsCount: Int = 0,
    val errorMessage: String? = null
)

object AutoSyncCoordinator {
    private const val TAG = "AetherAutoSync"
    const val PERIODIC_WORK_NAME = "aether_periodic_playlist_epg_sync_6h"
    const val SYNC_INTERVAL_HOURS = 6L
    const val AUTO_SYNC_COOLDOWN_MS = 3L * 3600_000L

    // Separate mutexes so a slow XMLTV EPG download NEVER blocks playlist synchronization
    private val playlistMutex = Mutex()
    private val epgMutex = Mutex()

    fun schedulePeriodicSync(context: Context, enabled: Boolean) {
        runCatching {
            val appContext = context.applicationContext
            // Uses official On-Demand Initialization via AetherApplication (Configuration.Provider)
            // so JobScheduler/RescheduleReceiver wakes after APK updates never crash.
            val workManager = WorkManager.getInstance(appContext)
            if (!enabled) {
                workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<AutoSyncWorker>(
                SYNC_INTERVAL_HOURS,
                TimeUnit.HOURS
            )
                .setInitialDelay(SYNC_INTERVAL_HOURS, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()

            workManager.enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }.onFailure { err ->
            Log.w(TAG, "WorkManager scheduling skipped: ${err.message}")
        }
    }

    /**
     * Immediately synchronizes a specific profile (used right after creating/selecting a profile
     * or when an empty profile enters HomeScreen). Runs playlist sync first and kicks off EPG
     * asynchronously so lists appear right away.
     */
    suspend fun syncProfileNow(
        app: AetherApplication,
        profile: Profile,
        retryOnTransientError: Boolean = true
    ): AutoSyncOutcome = withContext(Dispatchers.IO) {
        if (!playlistMutex.tryLock()) {
            return@withContext AutoSyncOutcome(synced = false, alreadyRunning = true)
        }
        try {
            runCatching {
                val settings = app.preferences.settingsFlow.first()
                runPlaylistThenAsyncEpg(
                    app = app,
                    profile = profile,
                    defaultUa = settings.defaultUserAgent,
                    retryOnTransientError = retryOnTransientError
                )
            }.getOrElse { err ->
                Log.w(TAG, "syncProfileNow failed safely: ${err.message}")
                AutoSyncOutcome(
                    synced = false,
                    errorMessage = err.localizedMessage ?: "Sincronizzazione non riuscita"
                )
            }
        } finally {
            app.setAutoSyncRunning(false)
            playlistMutex.unlock()
        }
    }

    /**
     * Synchronizes the active profile's Playlist (M3U / Xtream) immediately and triggers
     * XMLTV EPG refresh asynchronously afterwards so EPG latency never delays playlist updates.
     * Enforces a 3-hour freshness cooldown for automatic startup syncs so opening or updating
     * the app never hammers Fire TV RAM/CPU with redundant full catalog re-downloads.
     */
    suspend fun syncActiveProfileAndEpg(
        app: AetherApplication,
        requireStartupSetting: Boolean = false,
        requirePeriodicSetting: Boolean = false,
        retryOnTransientError: Boolean = false
    ): AutoSyncOutcome = withContext(Dispatchers.IO) {
        if (!playlistMutex.tryLock()) {
            return@withContext AutoSyncOutcome(synced = false, alreadyRunning = true)
        }
        try {
            runCatching {
                val settings = app.preferences.settingsFlow.first()
                if (requireStartupSetting && !settings.autoSyncOnStartup) {
                    return@runCatching AutoSyncOutcome(synced = false)
                }
                if (requirePeriodicSetting && !settings.autoSyncEvery6Hours) {
                    return@runCatching AutoSyncOutcome(synced = false)
                }

                val profile = app.profileRepository.activeProfile.first()
                    ?: return@runCatching AutoSyncOutcome(synced = false)

                if (requireStartupSetting && !profile.autoSyncOnStartup && profile.lastSyncedAt > 0L) {
                    return@runCatching AutoSyncOutcome(synced = false)
                }

                // Skip redundant startup sync if profile was already synced within the last 3 hours
                val now = System.currentTimeMillis()
                if (requireStartupSetting && profile.lastSyncedAt > 0L && (now - profile.lastSyncedAt) < AUTO_SYNC_COOLDOWN_MS) {
                    return@runCatching AutoSyncOutcome(synced = false)
                }

                runPlaylistThenAsyncEpg(
                    app = app,
                    profile = profile,
                    defaultUa = settings.defaultUserAgent,
                    retryOnTransientError = retryOnTransientError
                )
            }.getOrElse { err ->
                Log.w(TAG, "syncActiveProfileAndEpg failed safely: ${err.message}")
                AutoSyncOutcome(
                    synced = false,
                    errorMessage = err.localizedMessage ?: "Sincronizzazione non riuscita"
                )
            }
        } finally {
            app.setAutoSyncRunning(false)
            playlistMutex.unlock()
        }
    }

    private suspend fun runPlaylistThenAsyncEpg(
        app: AetherApplication,
        profile: Profile,
        defaultUa: String,
        retryOnTransientError: Boolean
    ): AutoSyncOutcome {
        app.setAutoSyncRunning(true)

        var playlistResult = app.playlistRepository.syncProfile(profile, defaultUa)
        if (playlistResult.isFailure && retryOnTransientError) {
            // Fire TV Stick / Android TV Wi-Fi often takes ~2s after wake to become routable
            delay(2200L)
            playlistResult = app.playlistRepository.syncProfile(profile, defaultUa)
        }

        return playlistResult.fold(
            onSuccess = { syncRes ->
                runCatching { app.preferences.setLastAutoSyncAtMs(System.currentTimeMillis()) }

                val effectiveEpgUrl = when {
                    syncRes.detectedEpgUrl.isNotBlank() -> syncRes.detectedEpgUrl
                    profile.epgUrl.isNotBlank() -> profile.epgUrl
                    profile.serverUrl.isNotBlank() && profile.username.isNotBlank() ->
                        app.xtreamClient.buildXmltvEpgUrl(profile)
                    else -> ""
                }
                if (effectiveEpgUrl.isNotBlank()) {
                    val ua = profile.customUserAgent.ifBlank { defaultUa }
                    app.applicationScope.launch {
                        if (epgMutex.tryLock()) {
                            try {
                                runCatching { app.epgRepository.syncEpg(profile.id, effectiveEpgUrl, ua) }
                            } finally {
                                epgMutex.unlock()
                            }
                        }
                    }
                }

                AutoSyncOutcome(
                    synced = true,
                    channelsCount = syncRes.channelsCount,
                    vodCount = syncRes.vodCount,
                    seriesCount = syncRes.seriesCount
                )
            },
            onFailure = { err ->
                AutoSyncOutcome(
                    synced = false,
                    errorMessage = err.localizedMessage ?: "Sincronizzazione non riuscita"
                )
            }
        )
    }
}

class AutoSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? AetherApplication ?: return Result.failure()
        val outcome = runCatching {
            AutoSyncCoordinator.syncActiveProfileAndEpg(
                app = app,
                requirePeriodicSetting = true,
                retryOnTransientError = true
            )
        }.getOrElse {
            return Result.retry()
        }
        return if (outcome.errorMessage != null) Result.retry() else Result.success()
    }
}
