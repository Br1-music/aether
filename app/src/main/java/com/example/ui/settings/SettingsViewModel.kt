package com.example.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AetherApplication
import com.example.domain.model.BufferPreset
import com.example.domain.model.ExternalPlayerOption
import com.example.domain.model.PlayerSettings
import com.example.domain.model.VideoAspectMode
import com.example.sync.AutoSyncCoordinator
import com.example.update.AppUpdateCheckState
import com.example.update.AppUpdateInfo
import com.example.update.AppUpdateInstallState
import coil.Coil
import com.example.update.AppUpdateInstaller
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AetherApplication
    private val prefs = app.preferences
    private val profileRepo = app.profileRepository
    private val playlistRepo = app.playlistRepository
    private val tmdbRepo = app.tmdbRepository
    private val updateChecker = app.appUpdateChecker

    val settings: StateFlow<PlayerSettings> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlayerSettings())

    val activeProfile: StateFlow<com.example.domain.model.Profile?> = profileRepo.activeProfile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val isAutoSyncRunning: StateFlow<Boolean> = app.isAutoSyncRunning

    private val _syncFeedback = MutableStateFlow<String?>(null)
    val syncFeedback: StateFlow<String?> = _syncFeedback.asStateFlow()

    private val _updateState = MutableStateFlow<AppUpdateCheckState>(AppUpdateCheckState.Idle)
    val updateState: StateFlow<AppUpdateCheckState> = _updateState.asStateFlow()

    private val _installState = MutableStateFlow<AppUpdateInstallState>(AppUpdateInstallState.Idle)
    val installState: StateFlow<AppUpdateInstallState> = _installState.asStateFlow()

    private var installJob: Job? = null

    private val _updateUrlFeedback = MutableStateFlow<String?>(null)
    val updateUrlFeedback: StateFlow<String?> = _updateUrlFeedback.asStateFlow()

    private val _tmdbCacheCount = MutableStateFlow(0)
    val tmdbCacheCount: StateFlow<Int> = _tmdbCacheCount.asStateFlow()

    private val _tmdbFeedback = MutableStateFlow<String?>(null)
    val tmdbFeedback: StateFlow<String?> = _tmdbFeedback.asStateFlow()

    private val _appCacheSizeBytes = MutableStateFlow(0L)
    val appCacheSizeBytes: StateFlow<Long> = _appCacheSizeBytes.asStateFlow()

    private val _isClearingCache = MutableStateFlow(false)
    val isClearingCache: StateFlow<Boolean> = _isClearingCache.asStateFlow()

    private val _cacheFeedback = MutableStateFlow<String?>(null)
    val cacheFeedback: StateFlow<String?> = _cacheFeedback.asStateFlow()

    val builtInUpdateFeedUrl: String = com.example.update.AppUpdateChecker.defaultConfiguredFeedUrl()
    val isUpdateUrlLocked: Boolean = builtInUpdateFeedUrl.isNotBlank()
    val hasBuildConfigTmdbKey: Boolean = tmdbRepo.hasBuildConfigKey()
    val isTmdbKeyLocked: Boolean = hasBuildConfigTmdbKey

    init {
        refreshTmdbCacheCount()
        refreshAppCacheSize()
    }

    val availableCategories: StateFlow<List<String>> = profileRepo.activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else playlistRepo.observeChannels(profile.id).map { list ->
                list.map { it.categoryName }.distinct().sorted()
            }
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setAppLanguage(language: com.example.ui.i18n.AetherLanguage) {
        viewModelScope.launch {
            prefs.setAppLanguageTag(language.tag)
        }
    }

    fun setBufferPreset(preset: BufferPreset) {
        viewModelScope.launch { prefs.setBufferPreset(preset) }
    }

    fun setExternalPlayer(option: ExternalPlayerOption) {
        viewModelScope.launch { prefs.setExternalPlayer(option) }
    }

    fun setDefaultAspectMode(mode: VideoAspectMode) {
        viewModelScope.launch { prefs.setDefaultAspectMode(mode) }
    }

    fun setDefaultUserAgent(userAgent: String) {
        viewModelScope.launch { prefs.setDefaultUserAgent(userAgent) }
    }

    fun setAutoSyncOnStartup(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoSyncOnStartup(enabled) }
    }

    fun setAutoSyncEvery6Hours(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setAutoSyncEvery6Hours(enabled)
            AutoSyncCoordinator.schedulePeriodicSync(app, enabled)
        }
    }

    fun syncPlaylistAndEpgNow() {
        viewModelScope.launch {
            _syncFeedback.value = null
            val outcome = AutoSyncCoordinator.syncActiveProfileAndEpg(app)
            _syncFeedback.value = when {
                outcome.errorMessage != null -> "Errore sync: ${outcome.errorMessage}"
                outcome.synced -> "Aggiornati ${outcome.channelsCount} canali, ${outcome.vodCount} film, ${outcome.seriesCount} serie e ${outcome.epgProgramsCount} programmi EPG"
                else -> "Nessun profilo attivo configurato da sincronizzare"
            }
        }
    }

    fun setUpdateCheckUrl(url: String) {
        if (isUpdateUrlLocked) {
            _updateUrlFeedback.value = "URL aggiornamenti integrato e bloccato dalla configurazione ufficiale."
            return
        }
        viewModelScope.launch {
            val normalized = com.example.update.AppUpdateChecker.normalizeFeedUrl(url)
            prefs.setUpdateCheckUrl(normalized)
            _updateUrlFeedback.value = if (normalized.isBlank()) {
                "URL feed aggiornamenti rimosso."
            } else {
                "Feed salvato: $normalized"
            }
        }
    }

    fun checkForAppUpdates(urlOverride: String? = null) {
        viewModelScope.launch {
            val targetUrl = if (isUpdateUrlLocked) {
                builtInUpdateFeedUrl
            } else {
                val rawUrl = (urlOverride ?: settings.value.updateCheckUrl).trim()
                val normalized = com.example.update.AppUpdateChecker.normalizeFeedUrl(rawUrl)
                if (urlOverride != null) {
                    prefs.setUpdateCheckUrl(normalized)
                }
                normalized
            }
            if (targetUrl.isBlank()) {
                _updateState.value = AppUpdateCheckState.Error(
                    "Inserisci l'URL di update-feed.json oppure utente/repository GitHub per controllare gli aggiornamenti."
                )
                return@launch
            }
            _updateUrlFeedback.value = null
            _updateState.value = AppUpdateCheckState.Checking
            _updateState.value = updateChecker.checkForUpdates(targetUrl)
        }
    }

    fun resetUpdateState() {
        cancelDirectUpdateInstall()
        _updateState.value = AppUpdateCheckState.Idle
    }

    fun startDirectUpdateInstall(info: AppUpdateInfo) {
        installJob?.cancel()
        installJob = viewModelScope.launch {
            AppUpdateInstaller.downloadAndInstall(
                context = app,
                apkUrl = info.updateUrl,
                onState = { _installState.value = it }
            )
            if (_installState.value is AppUpdateInstallState.Idle) {
                prefs.setAcknowledgedUpdateKey(info.versionKey())
            }
        }
    }

    fun cancelDirectUpdateInstall() {
        installJob?.cancel()
        installJob = null
        AppUpdateInstaller.cleanupCachedApks(app)
        _installState.value = AppUpdateInstallState.Idle
    }

    fun resetInstallState() {
        _installState.value = AppUpdateInstallState.Idle
    }

    fun acknowledgeUpdateVersion(info: AppUpdateInfo) {
        cancelDirectUpdateInstall()
        _updateState.value = AppUpdateCheckState.Idle
        viewModelScope.launch {
            prefs.setAcknowledgedUpdateKey(info.versionKey())
        }
    }

    fun setBackgroundPlayback(enabled: Boolean) {
        viewModelScope.launch { prefs.setBackgroundPlayback(enabled) }
    }

    fun setParentalPin(pin: String) {
        viewModelScope.launch { prefs.setParentalPin(pin) }
    }

    fun removeParentalPin() {
        viewModelScope.launch { prefs.clearParentalPin() }
    }

    suspend fun verifyPin(pin: String): Boolean = prefs.verifyParentalPin(pin)

    fun toggleCategoryLock(categoryName: String) {
        viewModelScope.launch { prefs.toggleCategoryLock(categoryName) }
    }

    fun setTmdbApiKey(apiKey: String) {
        if (isTmdbKeyLocked) {
            _tmdbFeedback.value = "Chiave API TMDB integrata e bloccata dalla configurazione ufficiale."
            return
        }
        viewModelScope.launch {
            prefs.setTmdbApiKey(apiKey)
            _tmdbFeedback.value = if (apiKey.trim().isNotEmpty()) {
                "Chiave TMDB salvata. I dettagli VOD e Serie TV verranno arricchiti automaticamente."
            } else if (hasBuildConfigTmdbKey) {
                "Override rimosso: verrà usata la chiave TMDB configurata nell'ambiente."
            } else {
                "Chiave TMDB rimossa. Verranno mostrati i metadati nativi Xtream."
            }
        }
    }

    fun clearTmdbCache() {
        viewModelScope.launch {
            tmdbRepo.clearCache()
            _tmdbCacheCount.value = 0
            _tmdbFeedback.value = "Cache locale TMDB svuotata."
        }
    }

    fun refreshTmdbCacheCount() {
        viewModelScope.launch {
            _tmdbCacheCount.value = runCatching { tmdbRepo.getCacheCount() }.getOrDefault(0)
        }
    }

    fun refreshAppCacheSize() {
        viewModelScope.launch {
            val totalBytes = withContext(Dispatchers.IO) {
                computeTotalAppCacheBytes()
            }
            _appCacheSizeBytes.value = totalBytes
        }
    }

    fun clearAppCache() {
        if (_isClearingCache.value) return
        viewModelScope.launch {
            _isClearingCache.value = true
            _cacheFeedback.value = null
            val (freedBytes, remainingBytes) = withContext(Dispatchers.IO) {
                val before = computeTotalAppCacheBytes()
                runCatching {
                    val loader = Coil.imageLoader(app)
                    loader.memoryCache?.clear()
                    loader.diskCache?.clear()
                }
                runCatching { AppUpdateInstaller.cleanupCachedApks(app) }
                runCatching { tmdbRepo.clearCache() }
                runCatching { deleteDirectoryContents(app.cacheDir) }
                runCatching { app.externalCacheDir?.let { deleteDirectoryContents(it) } }
                val after = computeTotalAppCacheBytes()
                (before - after).coerceAtLeast(0L) to after
            }
            _tmdbCacheCount.value = 0
            _appCacheSizeBytes.value = remainingBytes
            _cacheFeedback.value = if (freedBytes > 0L) {
                "Cache dell'app pulita (${formatCacheSize(freedBytes)} liberati). Profili, preferiti e cronologia sono rimasti intatti."
            } else {
                "Cache dell'app pulita (immagini in memoria e metadati temporanei svuotati)."
            }
            _isClearingCache.value = false
        }
    }

    private fun computeTotalAppCacheBytes(): Long {
        var total = 0L
        runCatching { total += directorySizeBytes(app.cacheDir) }
        runCatching { app.externalCacheDir?.let { total += directorySizeBytes(it) } }
        return total
    }

    private fun directorySizeBytes(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        val children = dir.listFiles() ?: return 0L
        var sum = 0L
        for (child in children) {
            sum += if (child.isDirectory) directorySizeBytes(child) else child.length()
        }
        return sum
    }

    private fun deleteDirectoryContents(dir: File?) {
        if (dir == null || !dir.exists() || !dir.isDirectory) return
        val children = dir.listFiles() ?: return
        for (child in children) {
            if (child.isDirectory) {
                deleteDirectoryContents(child)
            }
            runCatching { child.delete() }
        }
    }

    companion object {
        fun formatCacheSize(bytes: Long): String {
            val safe = bytes.coerceAtLeast(0L)
            return when {
                safe < 1024L -> "$safe B"
                safe < 1024L * 1024L -> String.format(Locale.ITALIAN, "%.0f KB", safe / 1024.0)
                else -> String.format(Locale.ITALIAN, "%.1f MB", safe / (1024.0 * 1024.0))
            }
        }
    }
}
