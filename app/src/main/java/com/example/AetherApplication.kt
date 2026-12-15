package com.example

import android.app.ActivityManager
import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import android.util.Log
import androidx.work.Configuration
import coil.Coil
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.AetherDatabase
import com.example.data.local.preferences.AetherPreferences
import com.example.data.remote.NetworkModule
import com.example.data.remote.archive.InternetArchiveClient
import com.example.data.remote.mediaserver.PersonalMediaServerClient
import com.example.data.remote.parser.M3uParser
import com.example.data.remote.parser.XmltvEpgParser
import com.example.data.remote.xtream.XtreamClient
import com.example.data.repository.EpgRepository
import com.example.data.repository.PlaylistRepository
import com.example.data.repository.ProfileRepository
import com.example.data.repository.TmdbRepository
import com.example.sync.AutoSyncCoordinator
import com.example.update.AppUpdateChecker
import com.example.update.AppUpdateInstaller
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

class AetherApplication : Application(), ImageLoaderFactory, Configuration.Provider {

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(Log.ERROR)
            .build()

    private val backgroundExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e("AetherApp", "Uncaught background coroutine error prevented from crashing app", throwable)
    }

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + backgroundExceptionHandler)

    val database: AetherDatabase by lazy { AetherDatabase.getInstance(this) }
    val preferences: AetherPreferences by lazy { AetherPreferences(this) }

    val xtreamClient: XtreamClient by lazy { XtreamClient() }
    val m3uParser: M3uParser by lazy { M3uParser() }
    val xmltvEpgParser: XmltvEpgParser by lazy { XmltvEpgParser() }
    val appUpdateChecker: AppUpdateChecker by lazy { AppUpdateChecker() }
    val internetArchiveClient: InternetArchiveClient by lazy { InternetArchiveClient() }
    val personalMediaServerClient: PersonalMediaServerClient by lazy { PersonalMediaServerClient() }

    private val _isAutoSyncRunning = MutableStateFlow(false)
    val isAutoSyncRunning: StateFlow<Boolean> = _isAutoSyncRunning.asStateFlow()

    private val _autoSyncNotice = MutableStateFlow<String?>(null)
    val autoSyncNotice: StateFlow<String?> = _autoSyncNotice.asStateFlow()

    internal fun setAutoSyncRunning(running: Boolean) {
        _isAutoSyncRunning.value = running
    }

    internal fun postAutoSyncNotice(message: String?) {
        _autoSyncNotice.value = message
    }

    fun clearAutoSyncNotice() {
        _autoSyncNotice.value = null
    }

    val profileRepository: ProfileRepository by lazy {
        ProfileRepository(database.profileDao())
    }

    val playlistRepository: PlaylistRepository by lazy {
        PlaylistRepository(
            context = this,
            profileDao = database.profileDao(),
            channelDao = database.channelDao(),
            vodDao = database.vodDao(),
            seriesDao = database.seriesDao(),
            watchHistoryDao = database.watchHistoryDao(),
            xtreamClient = xtreamClient,
            m3uParser = m3uParser,
            preferences = preferences,
            database = database
        )
    }

    val epgRepository: EpgRepository by lazy {
        EpgRepository(
            epgDao = database.epgDao(),
            parser = xmltvEpgParser
        )
    }

    val tmdbRepository: TmdbRepository by lazy {
        TmdbRepository(
            tmdbCacheDao = database.tmdbCacheDao(),
            vodDao = database.vodDao(),
            seriesDao = database.seriesDao(),
            watchlistDao = database.watchlistDao(),
            preferences = preferences
        )
    }

    /**
     * Device-aware high-speed Coil ImageLoader:
     * - Dedicated bounded image OkHttpClient so poster scrolling never starves Live TV sockets
     * - Allocates 14% heap on low-RAM TV sticks and 22% on standard phones/tablets/TVs
     * - Enables RGB_565 decoding (halves decoded poster/logo bitmap RAM)
     * - Persistent 64 MB disk cache ignoring missing IPTV Cache-Control headers
     */
    override fun newImageLoader(): ImageLoader {
        val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val isLowRam = activityManager?.isLowRamDevice == true
        val memCachePercent = if (isLowRam) 0.14 else 0.22
        return ImageLoader.Builder(this)
            .okHttpClient { NetworkModule.imageOkHttpClient }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(memCachePercent)
                    .strongReferencesEnabled(true)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "aether_image_cache"))
                    .maxSizeBytes(64L * 1024L * 1024L)
                    .build()
            }
            .allowRgb565(true)
            .respectCacheHeaders(false)
            .crossfade(false)
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        // Defer ALL non-urgent periodic scheduling and cache cleanup well past cold start
        // so tapping the app icon renders frame 0 immediately with zero background contention.
        applicationScope.launch {
            kotlinx.coroutines.delay(5500L)
            // Automatically remove any temporary update APK from private cache after installation
            AppUpdateInstaller.cleanupCachedApks(this@AetherApplication)
            val settings = runCatching { preferences.settingsFlow.first() }.getOrNull()
            val periodicEnabled = settings?.autoSyncEvery6Hours ?: true
            AutoSyncCoordinator.schedulePeriodicSync(this@AetherApplication, periodicEnabled)
            runCatching { tmdbRepository.pruneExpiredCache() }
        }
    }

    fun triggerAppOpenSync() {
        applicationScope.launch {
            // Wait 8s after open so intro + HomeScreen + immediate channel zapping have 100% CPU/RAM
            kotlinx.coroutines.delay(8000L)
            val outcome = AutoSyncCoordinator.syncActiveProfileAndEpg(
                app = this@AetherApplication,
                requireStartupSetting = true,
                retryOnTransientError = true
            )
            if (outcome.errorMessage != null) {
                postAutoSyncNotice("Sync iniziale: ${outcome.errorMessage}")
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Preserve warm poster/logo cache during normal foreground navigation; only purge
        // when the OS signals critical memory pressure or full background trim.
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level == ComponentCallbacks2.TRIM_MEMORY_COMPLETE
        ) {
            runCatching {
                Coil.imageLoader(this).memoryCache?.clear()
            }
        }
    }
}
