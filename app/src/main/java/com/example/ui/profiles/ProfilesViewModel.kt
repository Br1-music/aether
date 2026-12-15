package com.example.ui.profiles

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AetherApplication
import com.example.data.repository.SyncResult
import com.example.domain.model.Profile
import com.example.domain.model.ProfileType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SyncBannerState {
    data object Idle : SyncBannerState
    data class Syncing(val profileName: String) : SyncBannerState
    data class Success(val result: SyncResult) : SyncBannerState
    data class Error(val message: String) : SyncBannerState
}

class ProfilesViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AetherApplication
    private val profileRepo = app.profileRepository
    private val playlistRepo = app.playlistRepository
    private val epgRepo = app.epgRepository
    private val prefs = app.preferences

    val profiles: StateFlow<List<Profile>> = profileRepo.allProfiles
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeProfile: StateFlow<Profile?> = profileRepo.activeProfile
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _syncState = MutableStateFlow<SyncBannerState>(SyncBannerState.Idle)
    val syncState: StateFlow<SyncBannerState> = _syncState.asStateFlow()

    fun saveAndSyncProfile(
        existingId: Long,
        name: String,
        type: ProfileType,
        serverUrl: String,
        username: String,
        password: String,
        m3uSource: String,
        epgUrl: String,
        customUserAgent: String,
        autoSyncOnStartup: Boolean,
        onActivated: () -> Unit
    ) {
        viewModelScope.launch {
            val profile = Profile(
                id = existingId,
                name = name.trim().ifBlank { "Profilo IPTV" },
                type = type,
                serverUrl = serverUrl.trim(),
                username = username.trim(),
                password = password.trim(),
                m3uSource = m3uSource.trim(),
                epgUrl = epgUrl.trim(),
                customUserAgent = customUserAgent.trim(),
                autoSyncOnStartup = autoSyncOnStartup,
                isActive = true
            )
            val id = profileRepo.saveProfile(profile, makeActive = true)
            val saved = profileRepo.getProfileById(id) ?: profile.copy(id = id)
            launchProfileSyncInAppScope(saved)
            onActivated()
        }
    }

    fun selectProfile(profile: Profile, onReady: () -> Unit) {
        viewModelScope.launch {
            profileRepo.setActiveProfile(profile.id)
            val settings = prefs.settingsFlow.first()
            if (profile.lastSyncedAt == 0L || (profile.autoSyncOnStartup && settings.autoSyncOnStartup)) {
                launchProfileSyncInAppScope(profile)
            }
            onReady()
        }
    }

    private fun launchProfileSyncInAppScope(profile: Profile) {
        app.applicationScope.launch {
            _syncState.value = SyncBannerState.Syncing(profile.name)
            val outcome = com.example.sync.AutoSyncCoordinator.syncProfileNow(
                app = app,
                profile = profile,
                retryOnTransientError = true
            )
            when {
                outcome.synced -> {
                    _syncState.value = SyncBannerState.Success(
                        SyncResult(
                            channelsCount = outcome.channelsCount,
                            vodCount = outcome.vodCount,
                            seriesCount = outcome.seriesCount
                        )
                    )
                    app.postAutoSyncNotice(
                        "Sincronizzati ${outcome.channelsCount} canali, ${outcome.vodCount} film, ${outcome.seriesCount} serie"
                    )
                }
                outcome.errorMessage != null -> {
                    _syncState.value = SyncBannerState.Error(outcome.errorMessage)
                    app.postAutoSyncNotice("Errore sync: ${outcome.errorMessage}")
                }
                else -> _syncState.value = SyncBannerState.Idle
            }
        }
    }

    fun syncProfile(profile: Profile) {
        launchProfileSyncInAppScope(profile)
    }

    fun deleteProfile(profileId: Long) {
        viewModelScope.launch {
            profileRepo.deleteProfile(profileId)
        }
    }

    fun clearSyncBanner() {
        _syncState.value = SyncBannerState.Idle
    }
}
