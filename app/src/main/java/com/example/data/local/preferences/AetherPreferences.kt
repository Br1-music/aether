package com.example.data.local.preferences

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.remote.NetworkModule
import com.example.domain.model.BufferPreset
import com.example.domain.model.ExternalPlayerOption
import com.example.domain.model.PersonalMediaServerConfig
import com.example.domain.model.PlayerSettings
import com.example.domain.model.VideoAspectMode
import com.example.domain.model.ViewerAvatarPreset
import com.example.domain.model.ViewerProfile
import com.squareup.moshi.Types
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.util.UUID

private val Context.aetherDataStore by preferencesDataStore(name = "aether_settings")
private const val KEY_CACHED_ACTIVE_AVATAR_PRESET = "active_avatar_preset_id"
private const val KEY_CACHED_APP_LANGUAGE_TAG = "app_language_tag"

/**
 * All user-facing browsing preferences that MUST persist across app restarts
 * and stay isolated per Netflix-style ViewerProfile:
 * - Live TV channel view mode (GRID / LIST / COMPACT / TILES), category, favorites
 * - Movies (VOD) sort order, year filter, rating filter, category, favorites
 * - TV Series sort order, year filter, rating filter, category, favorites
 * - Online Discover filter & EPG Guide category filter
 */
data class PersistedUiPreferences(
    val channelViewModeName: String = "GRID",
    val liveCategory: String = "Tutti",
    val liveFavoritesOnly: Boolean = false,
    val vodCategory: String = "Tutti",
    val vodFavoritesOnly: Boolean = false,
    val vodSortOrderName: String = "TITLE_ASC",
    val vodYearFilterName: String = "ALL",
    val vodRatingFilterName: String = "ALL",
    val seriesCategory: String = "Tutti",
    val seriesFavoritesOnly: Boolean = false,
    val seriesSortOrderName: String = "TITLE_ASC",
    val seriesYearFilterName: String = "ALL",
    val seriesRatingFilterName: String = "ALL",
    val onlineMediaFilterName: String = "ALL",
    val epgCategory: String = "Tutti"
)

class AetherPreferences(private val context: Context) {

    private val introThemeCache by lazy {
        context.getSharedPreferences("aether_intro_theme_cache", Context.MODE_PRIVATE)
    }

    /**
     * Synchronous frame-0 lookup of the active viewer profile's color preset so
     * [com.example.ui.intro.IntroScreen] renders immediately in the active profile's colors
     * without waiting for asynchronous DataStore I/O.
     */
    fun getCachedActiveAvatarPreset(): ViewerAvatarPreset {
        val id = runCatching {
            introThemeCache.getString(KEY_CACHED_ACTIVE_AVATAR_PRESET, null)
        }.getOrNull().orEmpty()
        return ViewerAvatarPreset.fromId(id)
    }

    fun syncCachedActiveAvatarPreset(presetId: String) {
        val resolved = ViewerAvatarPreset.fromId(presetId).id
        runCatching {
            introThemeCache.edit().putString(KEY_CACHED_ACTIVE_AVATAR_PRESET, resolved).apply()
        }
    }

    fun getCachedAppLanguageTag(): String {
        return runCatching {
            introThemeCache.getString(KEY_CACHED_APP_LANGUAGE_TAG, "system")
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "system"
    }

    fun syncCachedAppLanguageTag(tag: String) {
        val cleaned = tag.trim().ifBlank { "system" }
        runCatching {
            introThemeCache.edit().putString(KEY_CACHED_APP_LANGUAGE_TAG, cleaned).apply()
        }
    }

    private object GlobalKeys {
        val LAST_AUTO_SYNC_MS = longPreferencesKey("last_auto_sync_ms")
        val UPDATE_CHECK_URL = stringPreferencesKey("update_check_url")
        val TMDB_API_KEY = stringPreferencesKey("tmdb_api_key")
        val ACKNOWLEDGED_UPDATE_KEY = stringPreferencesKey("acknowledged_update_key")
        val PERSONAL_MEDIA_SERVERS = stringPreferencesKey("personal_media_servers_json")
        val VIEWER_PROFILES = stringPreferencesKey("viewer_profiles_json")
        val ACTIVE_VIEWER_PROFILE_ID = stringPreferencesKey("active_viewer_profile_id")
        val APP_LANGUAGE_TAG = stringPreferencesKey("app_language_tag")
    }

    private object ScopedBaseKeys {
        const val BUFFER_PRESET = "buffer_preset"
        const val EXTERNAL_PLAYER = "external_player"
        const val DEFAULT_ASPECT = "default_aspect"
        const val DEFAULT_USER_AGENT = "default_user_agent"
        const val AUTO_SYNC = "auto_sync_startup"
        const val AUTO_SYNC_6H = "auto_sync_every_6h"
        const val BACKGROUND_PLAYBACK = "background_playback"
        const val PARENTAL_PIN_HASH = "parental_pin_hash"
        const val LOCKED_CATEGORIES = "locked_categories"
        const val SEARCH_HISTORY = "search_history_entries"

        const val UI_CHANNEL_VIEW_MODE = "ui_channel_view_mode"
        const val UI_LIVE_CATEGORY = "ui_live_category"
        const val UI_LIVE_FAVORITES_ONLY = "ui_live_favorites_only"
        const val UI_VOD_CATEGORY = "ui_vod_category"
        const val UI_VOD_FAVORITES_ONLY = "ui_vod_favorites_only"
        const val UI_VOD_SORT_ORDER = "ui_vod_sort_order"
        const val UI_VOD_YEAR_FILTER = "ui_vod_year_filter"
        const val UI_VOD_RATING_FILTER = "ui_vod_rating_filter"
        const val UI_SERIES_CATEGORY = "ui_series_category"
        const val UI_SERIES_FAVORITES_ONLY = "ui_series_favorites_only"
        const val UI_SERIES_SORT_ORDER = "ui_series_sort_order"
        const val UI_SERIES_YEAR_FILTER = "ui_series_year_filter"
        const val UI_SERIES_RATING_FILTER = "ui_series_rating_filter"
        const val UI_ONLINE_MEDIA_FILTER = "ui_online_media_filter"
        const val UI_EPG_CATEGORY = "ui_epg_category"
    }

    companion object {
        private const val SEARCH_HISTORY_SEPARATOR = "\u001F"
        const val MAX_SEARCH_HISTORY = 8
        const val FAVORITE_KIND_LIVE = "live"
        const val FAVORITE_KIND_VOD = "vod"
        const val FAVORITE_KIND_SERIES = "series"
    }

    private val personalServerListAdapter by lazy {
        val listType = Types.newParameterizedType(List::class.java, PersonalMediaServerConfig::class.java)
        NetworkModule.moshi.adapter<List<PersonalMediaServerConfig>>(listType)
    }

    private val viewerProfileListAdapter by lazy {
        val listType = Types.newParameterizedType(List::class.java, ViewerProfile::class.java)
        NetworkModule.moshi.adapter<List<ViewerProfile>>(listType)
    }

    private fun scopedStringKey(viewerId: String, base: String): Preferences.Key<String> =
        stringPreferencesKey(if (viewerId == ViewerProfile.DEFAULT_PROFILE_ID) base else "vp_${viewerId}_$base")

    private fun scopedBooleanKey(viewerId: String, base: String): Preferences.Key<Boolean> =
        booleanPreferencesKey(if (viewerId == ViewerProfile.DEFAULT_PROFILE_ID) base else "vp_${viewerId}_$base")

    private fun scopedStringSetKey(viewerId: String, base: String): Preferences.Key<Set<String>> =
        stringSetPreferencesKey(if (viewerId == ViewerProfile.DEFAULT_PROFILE_ID) base else "vp_${viewerId}_$base")

    private fun viewerFavoriteIdsKey(viewerId: String, profileId: Long, kind: String): Preferences.Key<Set<String>> =
        stringSetPreferencesKey("vp_${viewerId}_fav_${kind}_$profileId")

    private fun decodeViewerProfiles(raw: String): List<ViewerProfile> {
        val decoded = if (raw.isBlank()) {
            emptyList()
        } else {
            runCatching { viewerProfileListAdapter.fromJson(raw).orEmpty() }.getOrDefault(emptyList())
        }.filter { it.id.isNotBlank() && it.name.isNotBlank() }
        return decoded.ifEmpty { listOf(ViewerProfile.createDefault()) }
    }

    private fun resolveActiveViewerId(prefs: Preferences): String {
        val profiles = decodeViewerProfiles(prefs[GlobalKeys.VIEWER_PROFILES].orEmpty())
        val storedId = prefs[GlobalKeys.ACTIVE_VIEWER_PROFILE_ID].orEmpty()
        return profiles.firstOrNull { it.id == storedId }?.id ?: profiles.first().id
    }

    val viewerProfilesFlow: Flow<List<ViewerProfile>> = context.aetherDataStore.data
        .map { prefs -> decodeViewerProfiles(prefs[GlobalKeys.VIEWER_PROFILES].orEmpty()) }
        .catch { emit(listOf(ViewerProfile.createDefault())) }

    val activeViewerProfileIdFlow: Flow<String> = context.aetherDataStore.data
        .map { prefs -> resolveActiveViewerId(prefs) }
        .catch { emit(ViewerProfile.DEFAULT_PROFILE_ID) }

    val activeViewerProfileFlow: Flow<ViewerProfile> = context.aetherDataStore.data
        .map { prefs ->
            val profiles = decodeViewerProfiles(prefs[GlobalKeys.VIEWER_PROFILES].orEmpty())
            val activeId = resolveActiveViewerId(prefs)
            profiles.firstOrNull { it.id == activeId } ?: profiles.first()
        }
        .catch { emit(ViewerProfile.createDefault()) }

    val personalMediaServersFlow: Flow<List<PersonalMediaServerConfig>> = context.aetherDataStore.data
        .map { prefs -> decodePersonalServers(prefs[GlobalKeys.PERSONAL_MEDIA_SERVERS].orEmpty()) }
        .catch { emit(emptyList()) }

    val searchHistoryFlow: Flow<List<String>> = context.aetherDataStore.data
        .map { prefs ->
            val vid = resolveActiveViewerId(prefs)
            decodeSearchHistory(prefs[scopedStringKey(vid, ScopedBaseKeys.SEARCH_HISTORY)].orEmpty())
        }
        .catch { emit(emptyList()) }

    val uiPreferencesFlow: Flow<PersistedUiPreferences> = context.aetherDataStore.data
        .map { prefs ->
            val vid = resolveActiveViewerId(prefs)
            PersistedUiPreferences(
                channelViewModeName = prefs[scopedStringKey(vid, ScopedBaseKeys.UI_CHANNEL_VIEW_MODE)] ?: "GRID",
                liveCategory = prefs[scopedStringKey(vid, ScopedBaseKeys.UI_LIVE_CATEGORY)] ?: "Tutti",
                liveFavoritesOnly = prefs[scopedBooleanKey(vid, ScopedBaseKeys.UI_LIVE_FAVORITES_ONLY)] ?: false,
                vodCategory = prefs[scopedStringKey(vid, ScopedBaseKeys.UI_VOD_CATEGORY)] ?: "Tutti",
                vodFavoritesOnly = prefs[scopedBooleanKey(vid, ScopedBaseKeys.UI_VOD_FAVORITES_ONLY)] ?: false,
                vodSortOrderName = prefs[scopedStringKey(vid, ScopedBaseKeys.UI_VOD_SORT_ORDER)] ?: "TITLE_ASC",
                vodYearFilterName = prefs[scopedStringKey(vid, ScopedBaseKeys.UI_VOD_YEAR_FILTER)] ?: "ALL",
                vodRatingFilterName = prefs[scopedStringKey(vid, ScopedBaseKeys.UI_VOD_RATING_FILTER)] ?: "ALL",
                seriesCategory = prefs[scopedStringKey(vid, ScopedBaseKeys.UI_SERIES_CATEGORY)] ?: "Tutti",
                seriesFavoritesOnly = prefs[scopedBooleanKey(vid, ScopedBaseKeys.UI_SERIES_FAVORITES_ONLY)] ?: false,
                seriesSortOrderName = prefs[scopedStringKey(vid, ScopedBaseKeys.UI_SERIES_SORT_ORDER)] ?: "TITLE_ASC",
                seriesYearFilterName = prefs[scopedStringKey(vid, ScopedBaseKeys.UI_SERIES_YEAR_FILTER)] ?: "ALL",
                seriesRatingFilterName = prefs[scopedStringKey(vid, ScopedBaseKeys.UI_SERIES_RATING_FILTER)] ?: "ALL",
                onlineMediaFilterName = prefs[scopedStringKey(vid, ScopedBaseKeys.UI_ONLINE_MEDIA_FILTER)] ?: "ALL",
                epgCategory = prefs[scopedStringKey(vid, ScopedBaseKeys.UI_EPG_CATEGORY)] ?: "Tutti"
            )
        }
        .catch { emit(PersistedUiPreferences()) }

    val settingsFlow: Flow<PlayerSettings> = context.aetherDataStore.data
        .map { prefs ->
            val vid = resolveActiveViewerId(prefs)
            PlayerSettings(
                bufferPreset = prefs[scopedStringKey(vid, ScopedBaseKeys.BUFFER_PRESET)]?.let {
                    runCatching { BufferPreset.valueOf(it) }.getOrNull()
                } ?: BufferPreset.BALANCED,
                externalPlayer = ExternalPlayerOption.fromPersistedName(
                    prefs[scopedStringKey(vid, ScopedBaseKeys.EXTERNAL_PLAYER)]
                ),
                defaultAspectMode = prefs[scopedStringKey(vid, ScopedBaseKeys.DEFAULT_ASPECT)]?.let {
                    runCatching { VideoAspectMode.valueOf(it) }.getOrNull()
                } ?: VideoAspectMode.FIT,
                defaultUserAgent = prefs[scopedStringKey(vid, ScopedBaseKeys.DEFAULT_USER_AGENT)]
                    ?: "AetherIPTV/1.0 (Android; Media3)",
                autoSyncOnStartup = prefs[scopedBooleanKey(vid, ScopedBaseKeys.AUTO_SYNC)] ?: false,
                autoSyncEvery6Hours = prefs[scopedBooleanKey(vid, ScopedBaseKeys.AUTO_SYNC_6H)] ?: true,
                lastAutoSyncAtMs = prefs[GlobalKeys.LAST_AUTO_SYNC_MS] ?: 0L,
                updateCheckUrl = com.example.update.AppUpdateChecker.defaultConfiguredFeedUrl()
                    .ifBlank { prefs[GlobalKeys.UPDATE_CHECK_URL].orEmpty() },
                tmdbApiKey = prefs[GlobalKeys.TMDB_API_KEY] ?: "",
                backgroundPlaybackEnabled = prefs[scopedBooleanKey(vid, ScopedBaseKeys.BACKGROUND_PLAYBACK)] ?: false,
                hasParentalPin = !prefs[scopedStringKey(vid, ScopedBaseKeys.PARENTAL_PIN_HASH)].isNullOrEmpty(),
                lockedCategories = prefs[scopedStringSetKey(vid, ScopedBaseKeys.LOCKED_CATEGORIES)] ?: emptySet(),
                appLanguageTag = prefs[GlobalKeys.APP_LANGUAGE_TAG]?.takeIf { it.isNotBlank() } ?: "system"
            )
        }
        .catch { emit(PlayerSettings()) }

    // ── Viewer Profile CRUD & PIN ────────────────────────────────────────────────────────────

    suspend fun createViewerProfile(
        name: String,
        avatarPresetId: String,
        customPhotoUri: String = "",
        pin: String = ""
    ): ViewerProfile {
        val cleanedName = name.trim().ifBlank { "Profilo" }.take(24)
        val cleanedPin = pin.filter { it.isDigit() }
        val created = ViewerProfile(
            id = "vp_${UUID.randomUUID().toString().take(8)}",
            name = cleanedName,
            avatarPresetId = avatarPresetId.ifBlank { "aurora" },
            customPhotoUri = customPhotoUri.trim(),
            pinHash = if (cleanedPin.length >= 4) sha256(cleanedPin) else "",
            createdAtMs = System.currentTimeMillis()
        )
        context.aetherDataStore.edit { prefs ->
            val current = decodeViewerProfiles(prefs[GlobalKeys.VIEWER_PROFILES].orEmpty()).toMutableList()
            current.add(created)
            prefs[GlobalKeys.VIEWER_PROFILES] = viewerProfileListAdapter.toJson(current)
        }
        return created
    }

    suspend fun updateViewerProfile(
        profileId: String,
        name: String,
        avatarPresetId: String,
        customPhotoUri: String,
        newPin: String? = null,
        clearPin: Boolean = false
    ) {
        val cleanedName = name.trim().ifBlank { "Profilo" }.take(24)
        context.aetherDataStore.edit { prefs ->
            val current = decodeViewerProfiles(prefs[GlobalKeys.VIEWER_PROFILES].orEmpty()).toMutableList()
            val index = current.indexOfFirst { it.id == profileId }
            if (index >= 0) {
                val existing = current[index]
                val updatedPinHash = when {
                    clearPin -> ""
                    !newPin.isNullOrBlank() -> {
                        val digits = newPin.filter { it.isDigit() }
                        if (digits.length >= 4) sha256(digits) else existing.pinHash
                    }
                    else -> existing.pinHash
                }
                val updated = existing.copy(
                    name = cleanedName,
                    avatarPresetId = avatarPresetId.ifBlank { existing.avatarPresetId },
                    customPhotoUri = customPhotoUri.trim(),
                    pinHash = updatedPinHash
                )
                current[index] = updated
                prefs[GlobalKeys.VIEWER_PROFILES] = viewerProfileListAdapter.toJson(current)
                val activeId = resolveActiveViewerId(prefs)
                if (activeId == profileId) {
                    syncCachedActiveAvatarPreset(updated.avatarPresetId)
                }
            }
        }
    }

    suspend fun deleteViewerProfile(profileId: String): Boolean {
        var deleted = false
        context.aetherDataStore.edit { prefs ->
            val current = decodeViewerProfiles(prefs[GlobalKeys.VIEWER_PROFILES].orEmpty())
            if (current.size <= 1) return@edit
            val remaining = current.filterNot { it.id == profileId }
            if (remaining.size == current.size) return@edit
            deleted = true
            prefs[GlobalKeys.VIEWER_PROFILES] = viewerProfileListAdapter.toJson(remaining)
            val activeId = prefs[GlobalKeys.ACTIVE_VIEWER_PROFILE_ID].orEmpty()
            if (activeId == profileId || remaining.none { it.id == activeId }) {
                val fallback = remaining.first()
                prefs[GlobalKeys.ACTIVE_VIEWER_PROFILE_ID] = fallback.id
                syncCachedActiveAvatarPreset(fallback.avatarPresetId)
            }
        }
        return deleted
    }

    suspend fun selectViewerProfile(profileId: String) {
        context.aetherDataStore.edit { prefs ->
            val current = decodeViewerProfiles(prefs[GlobalKeys.VIEWER_PROFILES].orEmpty())
            val selected = current.firstOrNull { it.id == profileId }
            if (selected != null) {
                prefs[GlobalKeys.ACTIVE_VIEWER_PROFILE_ID] = profileId
                syncCachedActiveAvatarPreset(selected.avatarPresetId)
            }
        }
    }

    fun verifyViewerProfilePin(profile: ViewerProfile, pin: String): Boolean {
        if (!profile.hasPin) return true
        return profile.pinHash == sha256(pin.filter { it.isDigit() })
    }

    // ── Per-Viewer Favorites (for non-default viewer profiles) ───────────────────────────────

    fun observeViewerFavoriteIds(
        viewerId: String,
        profileId: Long,
        kind: String
    ): Flow<Set<String>> {
        val key = viewerFavoriteIdsKey(viewerId, profileId, kind)
        return context.aetherDataStore.data
            .map { prefs -> prefs[key] ?: emptySet() }
            .catch { emit(emptySet()) }
    }

    suspend fun toggleViewerFavoriteId(
        viewerId: String,
        profileId: Long,
        kind: String,
        itemId: String
    ): Boolean {
        if (itemId.isBlank()) return false
        val key = viewerFavoriteIdsKey(viewerId, profileId, kind)
        var nowFavorite = false
        context.aetherDataStore.edit { prefs ->
            val current = prefs[key]?.toMutableSet() ?: mutableSetOf()
            if (itemId in current) {
                current.remove(itemId)
                nowFavorite = false
            } else {
                current.add(itemId)
                nowFavorite = true
            }
            prefs[key] = current
        }
        return nowFavorite
    }

    // ── Scoped UI & Player Settings ──────────────────────────────────────────────────────────

    suspend fun setChannelViewModeName(modeName: String) {
        context.aetherDataStore.edit { prefs ->
            val vid = resolveActiveViewerId(prefs)
            prefs[scopedStringKey(vid, ScopedBaseKeys.UI_CHANNEL_VIEW_MODE)] = modeName
        }
    }

    suspend fun setLiveFilters(category: String, favoritesOnly: Boolean) {
        context.aetherDataStore.edit { prefs ->
            val vid = resolveActiveViewerId(prefs)
            prefs[scopedStringKey(vid, ScopedBaseKeys.UI_LIVE_CATEGORY)] = category
            prefs[scopedBooleanKey(vid, ScopedBaseKeys.UI_LIVE_FAVORITES_ONLY)] = favoritesOnly
        }
    }

    suspend fun setVodFilters(
        category: String,
        favoritesOnly: Boolean,
        sortOrderName: String,
        yearFilterName: String,
        ratingFilterName: String
    ) {
        context.aetherDataStore.edit { prefs ->
            val vid = resolveActiveViewerId(prefs)
            prefs[scopedStringKey(vid, ScopedBaseKeys.UI_VOD_CATEGORY)] = category
            prefs[scopedBooleanKey(vid, ScopedBaseKeys.UI_VOD_FAVORITES_ONLY)] = favoritesOnly
            prefs[scopedStringKey(vid, ScopedBaseKeys.UI_VOD_SORT_ORDER)] = sortOrderName
            prefs[scopedStringKey(vid, ScopedBaseKeys.UI_VOD_YEAR_FILTER)] = yearFilterName
            prefs[scopedStringKey(vid, ScopedBaseKeys.UI_VOD_RATING_FILTER)] = ratingFilterName
        }
    }

    suspend fun setSeriesFilters(
        category: String,
        favoritesOnly: Boolean,
        sortOrderName: String,
        yearFilterName: String,
        ratingFilterName: String
    ) {
        context.aetherDataStore.edit { prefs ->
            val vid = resolveActiveViewerId(prefs)
            prefs[scopedStringKey(vid, ScopedBaseKeys.UI_SERIES_CATEGORY)] = category
            prefs[scopedBooleanKey(vid, ScopedBaseKeys.UI_SERIES_FAVORITES_ONLY)] = favoritesOnly
            prefs[scopedStringKey(vid, ScopedBaseKeys.UI_SERIES_SORT_ORDER)] = sortOrderName
            prefs[scopedStringKey(vid, ScopedBaseKeys.UI_SERIES_YEAR_FILTER)] = yearFilterName
            prefs[scopedStringKey(vid, ScopedBaseKeys.UI_SERIES_RATING_FILTER)] = ratingFilterName
        }
    }

    suspend fun setOnlineMediaFilterName(filterName: String) {
        context.aetherDataStore.edit { prefs ->
            val vid = resolveActiveViewerId(prefs)
            prefs[scopedStringKey(vid, ScopedBaseKeys.UI_ONLINE_MEDIA_FILTER)] = filterName
        }
    }

    suspend fun setEpgCategory(category: String) {
        context.aetherDataStore.edit { prefs ->
            val vid = resolveActiveViewerId(prefs)
            prefs[scopedStringKey(vid, ScopedBaseKeys.UI_EPG_CATEGORY)] = category
        }
    }

    suspend fun addSearchHistory(query: String) {
        val cleaned = query.trim().replace(SEARCH_HISTORY_SEPARATOR, " ")
        if (cleaned.isEmpty()) return
        context.aetherDataStore.edit { prefs ->
            val vid = resolveActiveViewerId(prefs)
            val key = scopedStringKey(vid, ScopedBaseKeys.SEARCH_HISTORY)
            val existing = decodeSearchHistory(prefs[key].orEmpty())
            val updated = (listOf(cleaned) + existing.filterNot { it.equals(cleaned, ignoreCase = true) })
                .take(MAX_SEARCH_HISTORY)
            prefs[key] = encodeSearchHistory(updated)
        }
    }

    suspend fun removeSearchHistoryItem(query: String) {
        context.aetherDataStore.edit { prefs ->
            val vid = resolveActiveViewerId(prefs)
            val key = scopedStringKey(vid, ScopedBaseKeys.SEARCH_HISTORY)
            val existing = decodeSearchHistory(prefs[key].orEmpty())
            val updated = existing.filterNot { it.equals(query, ignoreCase = true) }
            if (updated.isEmpty()) {
                prefs.remove(key)
            } else {
                prefs[key] = encodeSearchHistory(updated)
            }
        }
    }

    suspend fun clearSearchHistory() {
        context.aetherDataStore.edit { prefs ->
            val vid = resolveActiveViewerId(prefs)
            prefs.remove(scopedStringKey(vid, ScopedBaseKeys.SEARCH_HISTORY))
        }
    }

    private fun decodeSearchHistory(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return raw.split(SEARCH_HISTORY_SEPARATOR)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(MAX_SEARCH_HISTORY)
    }

    private fun encodeSearchHistory(items: List<String>): String {
        return items.joinToString(SEARCH_HISTORY_SEPARATOR)
    }

    suspend fun setBufferPreset(preset: BufferPreset) {
        context.aetherDataStore.edit { prefs ->
            val vid = resolveActiveViewerId(prefs)
            prefs[scopedStringKey(vid, ScopedBaseKeys.BUFFER_PRESET)] = preset.name
        }
    }

    suspend fun setExternalPlayer(option: ExternalPlayerOption) {
        context.aetherDataStore.edit { prefs ->
            val vid = resolveActiveViewerId(prefs)
            prefs[scopedStringKey(vid, ScopedBaseKeys.EXTERNAL_PLAYER)] = option.name
        }
    }

    suspend fun setDefaultAspectMode(mode: VideoAspectMode) {
        context.aetherDataStore.edit { prefs ->
            val vid = resolveActiveViewerId(prefs)
            prefs[scopedStringKey(vid, ScopedBaseKeys.DEFAULT_ASPECT)] = mode.name
        }
    }

    suspend fun setDefaultUserAgent(userAgent: String) {
        context.aetherDataStore.edit { prefs ->
            val vid = resolveActiveViewerId(prefs)
            prefs[scopedStringKey(vid, ScopedBaseKeys.DEFAULT_USER_AGENT)] =
                userAgent.ifBlank { "AetherIPTV/1.0 (Android; Media3)" }
        }
    }

    suspend fun setAutoSyncOnStartup(enabled: Boolean) {
        context.aetherDataStore.edit { prefs ->
            val vid = resolveActiveViewerId(prefs)
            prefs[scopedBooleanKey(vid, ScopedBaseKeys.AUTO_SYNC)] = enabled
        }
    }

    suspend fun setAutoSyncEvery6Hours(enabled: Boolean) {
        context.aetherDataStore.edit { prefs ->
            val vid = resolveActiveViewerId(prefs)
            prefs[scopedBooleanKey(vid, ScopedBaseKeys.AUTO_SYNC_6H)] = enabled
        }
    }

    suspend fun setLastAutoSyncAtMs(timestampMs: Long) {
        context.aetherDataStore.edit { it[GlobalKeys.LAST_AUTO_SYNC_MS] = timestampMs }
    }

    suspend fun setUpdateCheckUrl(url: String) {
        context.aetherDataStore.edit { it[GlobalKeys.UPDATE_CHECK_URL] = url.trim() }
    }

    suspend fun getAcknowledgedUpdateKey(): String {
        return context.aetherDataStore.data.first()[GlobalKeys.ACKNOWLEDGED_UPDATE_KEY].orEmpty()
    }

    suspend fun setAcknowledgedUpdateKey(versionKey: String) {
        context.aetherDataStore.edit { prefs ->
            val trimmed = versionKey.trim()
            if (trimmed.isEmpty()) {
                prefs.remove(GlobalKeys.ACKNOWLEDGED_UPDATE_KEY)
            } else {
                prefs[GlobalKeys.ACKNOWLEDGED_UPDATE_KEY] = trimmed
            }
        }
    }

    suspend fun setTmdbApiKey(apiKey: String) {
        context.aetherDataStore.edit { it[GlobalKeys.TMDB_API_KEY] = apiKey.trim() }
    }

    suspend fun setBackgroundPlayback(enabled: Boolean) {
        context.aetherDataStore.edit { prefs ->
            val vid = resolveActiveViewerId(prefs)
            prefs[scopedBooleanKey(vid, ScopedBaseKeys.BACKGROUND_PLAYBACK)] = enabled
        }
    }

    suspend fun setParentalPin(pin: String) {
        val hash = sha256(pin)
        context.aetherDataStore.edit { prefs ->
            val vid = resolveActiveViewerId(prefs)
            prefs[scopedStringKey(vid, ScopedBaseKeys.PARENTAL_PIN_HASH)] = hash
        }
    }

    suspend fun clearParentalPin() {
        context.aetherDataStore.edit { prefs ->
            val vid = resolveActiveViewerId(prefs)
            prefs.remove(scopedStringKey(vid, ScopedBaseKeys.PARENTAL_PIN_HASH))
            prefs.remove(scopedStringSetKey(vid, ScopedBaseKeys.LOCKED_CATEGORIES))
        }
    }

    suspend fun verifyParentalPin(pin: String): Boolean {
        val prefs = context.aetherDataStore.data.first()
        val vid = resolveActiveViewerId(prefs)
        val stored = prefs[scopedStringKey(vid, ScopedBaseKeys.PARENTAL_PIN_HASH)] ?: return true
        return stored == sha256(pin)
    }

    suspend fun toggleCategoryLock(categoryName: String) {
        context.aetherDataStore.edit { prefs ->
            val vid = resolveActiveViewerId(prefs)
            val key = scopedStringSetKey(vid, ScopedBaseKeys.LOCKED_CATEGORIES)
            val current = prefs[key]?.toMutableSet() ?: mutableSetOf()
            if (categoryName in current) current.remove(categoryName) else current.add(categoryName)
            prefs[key] = current
        }
    }

    suspend fun savePersonalMediaServer(config: PersonalMediaServerConfig) {
        context.aetherDataStore.edit { prefs ->
            val current = decodePersonalServers(prefs[GlobalKeys.PERSONAL_MEDIA_SERVERS].orEmpty()).toMutableList()
            val idx = current.indexOfFirst { it.id == config.id }
            if (idx >= 0) {
                current[idx] = config
            } else {
                current.add(config)
            }
            prefs[GlobalKeys.PERSONAL_MEDIA_SERVERS] = personalServerListAdapter.toJson(current)
        }
    }

    suspend fun deletePersonalMediaServer(serverId: String) {
        context.aetherDataStore.edit { prefs ->
            val current = decodePersonalServers(prefs[GlobalKeys.PERSONAL_MEDIA_SERVERS].orEmpty())
                .filterNot { it.id == serverId }
            if (current.isEmpty()) {
                prefs.remove(GlobalKeys.PERSONAL_MEDIA_SERVERS)
            } else {
                prefs[GlobalKeys.PERSONAL_MEDIA_SERVERS] = personalServerListAdapter.toJson(current)
            }
        }
    }

    suspend fun togglePersonalMediaServer(serverId: String) {
        context.aetherDataStore.edit { prefs ->
            val updated = decodePersonalServers(prefs[GlobalKeys.PERSONAL_MEDIA_SERVERS].orEmpty())
                .map { if (it.id == serverId) it.copy(enabled = !it.enabled) else it }
            prefs[GlobalKeys.PERSONAL_MEDIA_SERVERS] = personalServerListAdapter.toJson(updated)
        }
    }

    fun observeLiveCategoryOrder(profileId: Long): Flow<List<String>> {
        val key = stringPreferencesKey("live_category_order_$profileId")
        return context.aetherDataStore.data
            .map { prefs ->
                val raw = prefs[key].orEmpty()
                if (raw.isBlank()) emptyList()
                else raw.split(SEARCH_HISTORY_SEPARATOR).map { it.trim() }.filter { it.isNotEmpty() }
            }
            .catch { emit(emptyList()) }
    }

    suspend fun setLiveCategoryOrder(profileId: Long, orderedCategories: List<String>) {
        val key = stringPreferencesKey("live_category_order_$profileId")
        val cleaned = orderedCategories
            .map { it.trim().replace(SEARCH_HISTORY_SEPARATOR, " ") }
            .filter { it.isNotEmpty() }
            .distinct()
        context.aetherDataStore.edit { prefs ->
            if (cleaned.isEmpty()) {
                prefs.remove(key)
            } else {
                prefs[key] = cleaned.joinToString(SEARCH_HISTORY_SEPARATOR)
            }
        }
    }

    private fun decodePersonalServers(raw: String): List<PersonalMediaServerConfig> {
        if (raw.isBlank()) return emptyList()
        return runCatching { personalServerListAdapter.fromJson(raw).orEmpty() }
            .getOrDefault(emptyList())
    }

    suspend fun setAppLanguageTag(tag: String) {
        val cleaned = tag.trim().ifBlank { "system" }
        syncCachedAppLanguageTag(cleaned)
        context.aetherDataStore.edit { prefs ->
            prefs[GlobalKeys.APP_LANGUAGE_TAG] = cleaned
        }
    }

    fun hashPin(input: String): String = sha256(input)

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
