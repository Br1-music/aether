package com.example

import android.content.Context
import android.view.KeyEvent
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AetherDatabase
import com.example.data.local.entity.ProfileEntity
import com.example.data.local.entity.WatchHistoryEntity
import com.example.data.local.preferences.AetherPreferences
import com.example.domain.model.AmbientWallpaperSlide
import com.example.domain.model.BufferPreset
import com.example.domain.model.MediaContentType
import com.example.domain.model.ProfileType
import com.example.domain.model.ViewerProfile
import com.example.domain.model.WatchHistoryItem
import com.example.ui.home.formatWatchProgressSummary
import com.example.ui.home.formatWatchTimestamp
import com.example.ui.player.ActiveMediaDescriptor
import com.example.ui.player.AmbientWakeAction
import com.example.ui.player.AmbientWallpaperHelper
import com.example.ui.player.resolveAmbientGalleryKeyAction
import com.example.ui.player.resolveVodDockMetadata
import com.example.ui.player.resolveVodOsdHeader
import com.example.ui.player.shouldShowControlsOnMediaOpen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class V190FeaturesTest {

    @Test
    fun `viewer profiles CRUD, PIN protection, delete-last guard and per-viewer isolation`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = AetherPreferences(context)

        // Default profile exists out of the box and cannot be deleted when it's the only one
        val initialProfiles = prefs.viewerProfilesFlow.first()
        assertTrue(initialProfiles.isNotEmpty())
        assertFalse(prefs.deleteViewerProfile(initialProfiles.first().id))

        // Create a second profile protected by a 4-digit PIN
        val kids = prefs.createViewerProfile(
            name = "Bambini",
            avatarPresetId = "sunset",
            customPhotoUri = "",
            pin = "4829"
        )
        assertEquals("Bambini", kids.name)
        assertTrue(kids.hasPin)
        assertTrue(prefs.verifyViewerProfilePin(kids, "4829"))
        assertFalse(prefs.verifyViewerProfilePin(kids, "1234"))

        // Update name and clear PIN
        prefs.updateViewerProfile(
            profileId = kids.id,
            name = "Sofia",
            avatarPresetId = "emerald",
            customPhotoUri = "",
            clearPin = true
        )
        val updatedKids = prefs.viewerProfilesFlow.first().first { it.id == kids.id }
        assertEquals("Sofia", updatedKids.name)
        assertFalse(updatedKids.hasPin)

        // Switch to default profile and set preferences
        val defaultId = ViewerProfile.DEFAULT_PROFILE_ID
        prefs.selectViewerProfile(defaultId)
        prefs.setBufferPreset(BufferPreset.LOW_LATENCY)
        prefs.setLiveFilters(category = "Sport", favoritesOnly = true)

        // Switch to Sofia and set DIFFERENT preferences & favorites
        prefs.selectViewerProfile(kids.id)
        prefs.setBufferPreset(BufferPreset.HIGH_STABILITY)
        prefs.setLiveFilters(category = "Cartoni", favoritesOnly = false)
        assertTrue(prefs.toggleViewerFavoriteId(kids.id, 1L, AetherPreferences.FAVORITE_KIND_VOD, "movie_77"))

        // Verify Sofia sees her own isolated settings & favorites
        assertEquals(BufferPreset.HIGH_STABILITY, prefs.settingsFlow.first().bufferPreset)
        assertEquals("Cartoni", prefs.uiPreferencesFlow.first().liveCategory)
        assertTrue("movie_77" in prefs.observeViewerFavoriteIds(kids.id, 1L, AetherPreferences.FAVORITE_KIND_VOD).first())

        // Switch back to default profile and confirm its settings were untouched
        prefs.selectViewerProfile(defaultId)
        assertEquals(BufferPreset.LOW_LATENCY, prefs.settingsFlow.first().bufferPreset)
        assertEquals("Sport", prefs.uiPreferencesFlow.first().liveCategory)
        assertTrue(prefs.uiPreferencesFlow.first().liveFavoritesOnly)

        // Deleting Sofia succeeds because default profile remains
        assertTrue(prefs.deleteViewerProfile(kids.id))
        assertTrue(prefs.viewerProfilesFlow.first().none { it.id == kids.id })
    }

    @Test
    fun `watch history isolates records per viewer profile and preserves immediate 0ms start`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AetherDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            db.profileDao().insertProfile(
                ProfileEntity(
                    id = 1L,
                    name = "Test Playlist",
                    type = ProfileType.XTREAM.name,
                    isActive = true
                )
            )
            val dao = db.watchHistoryDao()

            // Viewer A immediately starts a movie at 0ms
            dao.upsertHistory(
                WatchHistoryEntity(
                    profileId = 1L,
                    viewerProfileId = "viewer_a",
                    contentType = MediaContentType.VOD.name,
                    contentId = "vod_101",
                    title = "Interstellar",
                    subtitle = "2014",
                    streamUrl = "http://example.test/vod_101.mp4",
                    positionMs = 0L,
                    durationMs = 0L,
                    updatedAtMs = 1000L
                )
            )

            // Viewer B watches an episode at 18 minutes
            dao.upsertHistory(
                WatchHistoryEntity(
                    profileId = 1L,
                    viewerProfileId = "viewer_b",
                    contentType = MediaContentType.EPISODE.name,
                    contentId = "ep_202",
                    parentSeriesId = "series_9",
                    title = "Severance • S1E2",
                    subtitle = "Half Loop",
                    streamUrl = "http://example.test/ep_202.mp4",
                    positionMs = 18 * 60_000L,
                    durationMs = 52 * 60_000L,
                    updatedAtMs = 2000L
                )
            )

            val historyA = dao.observeHistory(1L, "viewer_a").first()
            val historyB = dao.observeHistory(1L, "viewer_b").first()

            assertEquals(1, historyA.size)
            assertEquals("Interstellar", historyA.first().title)
            assertEquals(0L, historyA.first().positionMs)

            assertEquals(1, historyB.size)
            assertEquals("Severance • S1E2", historyB.first().title)
            assertEquals(18 * 60_000L, historyB.first().positionMs)

            // Clearing viewer_a leaves viewer_b intact
            dao.clearViewerHistory("viewer_a")
            assertTrue(dao.observeHistory(1L, "viewer_a").first().isEmpty())
            assertEquals(1, dao.observeHistory(1L, "viewer_b").first().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun `resolveVodOsdHeader removes duplicated series and episode code`() {
        val dupEpisode = ActiveMediaDescriptor(
            profileId = 1L,
            contentType = MediaContentType.EPISODE,
            contentId = "ep3",
            parentSeriesId = "vq",
            title = "VisionQuest • S1E3",
            subtitle = "VisionQuest • S1E3",
            streamUrl = "http://example.test/s1e3.mp4",
            seriesTitle = "VisionQuest",
            episodeBadge = "S1E3"
        )
        val (eyebrow1, headline1) = resolveVodOsdHeader(dupEpisode, isSeriesEpisode = true)
        assertEquals("VisionQuest  ·  S1E3", eyebrow1)
        assertEquals("Episodio S1E3", headline1)
        assertNotEquals(eyebrow1, headline1)

        val namedEpisode = dupEpisode.copy(subtitle = "S1E3 - Il Risveglio")
        val (eyebrow2, headline2) = resolveVodOsdHeader(namedEpisode, isSeriesEpisode = true)
        assertEquals("VisionQuest  ·  S1E3", eyebrow2)
        assertEquals("Il Risveglio", headline2)

        val movie = ActiveMediaDescriptor(
            profileId = 1L,
            contentType = MediaContentType.VOD,
            contentId = "m1",
            title = "Dune: Parte Due",
            streamUrl = "http://example.test/dune2.mp4",
            releaseYear = "2024",
            categoryName = "Fantascienza"
        )
        val (movieEyebrow, movieHeadline) = resolveVodOsdHeader(movie, isSeriesEpisode = false)
        assertEquals("2024  ·  Fantascienza", movieEyebrow)
        assertEquals("Dune: Parte Due", movieHeadline)
    }

    @Test
    fun `ambient wallpaper helper deduplicates slides and wraps slide index cleanly`() {
        val slide1 = AmbientWallpaperSlide(id = "m1", title = "Film A", backdropUrl = "https://img/a.jpg")
        val slide2 = AmbientWallpaperSlide(id = "m2", title = "Film A dup", backdropUrl = "https://img/a.jpg")
        val slide3 = AmbientWallpaperSlide(id = "s1", title = "Serie B", backdropUrl = "https://img/b.jpg")
        val blank = AmbientWallpaperSlide(id = "b1", title = "Empty", backdropUrl = "   ")

        val merged = AmbientWallpaperHelper.mergeUniqueSlides(
            existing = listOf(slide1),
            incoming = listOf(slide2, slide3, blank)
        )
        assertEquals(2, merged.size)
        assertEquals("https://img/a.jpg", merged[0].backdropUrl)
        assertEquals("https://img/b.jpg", merged[1].backdropUrl)

        assertEquals(1, AmbientWallpaperHelper.nextSlideIndex(0, 3, 1))
        assertEquals(0, AmbientWallpaperHelper.nextSlideIndex(2, 3, 1))
        assertEquals(2, AmbientWallpaperHelper.nextSlideIndex(0, 3, -1))
    }

    @Test
    fun `watch progress formatting handles newly started, in-progress and hours cleanly`() {
        assertEquals("05:12", formatWatchTimestamp(312_000L))
        assertEquals("1:05:00", formatWatchTimestamp(3_900_000L))

        val started = WatchHistoryItem(
            id = 1L,
            profileId = 1L,
            contentType = MediaContentType.VOD,
            contentId = "v1",
            title = "Film",
            streamUrl = "http://x",
            positionMs = 0L,
            durationMs = 0L
        )
        assertEquals("Iniziato · Riprendi", formatWatchProgressSummary(started))

        val mid = started.copy(positionMs = 25 * 60_000L, durationMs = 100 * 60_000L)
        assertEquals("25:00 · -1h 15m", formatWatchProgressSummary(mid))
    }

    @Test
    fun `resolveAmbientGalleryKeyAction wakes on any remote key while preserving volume and direct play`() {
        assertEquals(AmbientWakeAction.IGNORE, resolveAmbientGalleryKeyAction(KeyEvent.KEYCODE_VOLUME_UP))
        assertEquals(AmbientWakeAction.IGNORE, resolveAmbientGalleryKeyAction(KeyEvent.KEYCODE_VOLUME_DOWN))
        assertEquals(AmbientWakeAction.IGNORE, resolveAmbientGalleryKeyAction(KeyEvent.KEYCODE_VOLUME_MUTE))
        assertEquals(AmbientWakeAction.IGNORE, resolveAmbientGalleryKeyAction(KeyEvent.KEYCODE_POWER))

        assertEquals(AmbientWakeAction.RESUME_IMMEDIATELY, resolveAmbientGalleryKeyAction(KeyEvent.KEYCODE_MEDIA_PLAY))
        assertEquals(AmbientWakeAction.RESUME_IMMEDIATELY, resolveAmbientGalleryKeyAction(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
        assertEquals(AmbientWakeAction.RESUME_IMMEDIATELY, resolveAmbientGalleryKeyAction(KeyEvent.KEYCODE_SPACE))

        assertEquals(AmbientWakeAction.WAKE_TO_PLAYER, resolveAmbientGalleryKeyAction(KeyEvent.KEYCODE_DPAD_CENTER))
        assertEquals(AmbientWakeAction.WAKE_TO_PLAYER, resolveAmbientGalleryKeyAction(KeyEvent.KEYCODE_DPAD_RIGHT))
        assertEquals(AmbientWakeAction.WAKE_TO_PLAYER, resolveAmbientGalleryKeyAction(KeyEvent.KEYCODE_DPAD_LEFT))
        assertEquals(AmbientWakeAction.WAKE_TO_PLAYER, resolveAmbientGalleryKeyAction(KeyEvent.KEYCODE_DPAD_UP))
        assertEquals(AmbientWakeAction.WAKE_TO_PLAYER, resolveAmbientGalleryKeyAction(KeyEvent.KEYCODE_DPAD_DOWN))
        assertEquals(AmbientWakeAction.WAKE_TO_PLAYER, resolveAmbientGalleryKeyAction(KeyEvent.KEYCODE_BACK))
        assertEquals(AmbientWakeAction.WAKE_TO_PLAYER, resolveAmbientGalleryKeyAction(KeyEvent.KEYCODE_MENU))
    }

    @Test
    fun `resolveVodDockMetadata extracts series name, episode code badge and clean title`() {
        val episodeFromRawTitle = ActiveMediaDescriptor(
            profileId = 1L,
            contentType = MediaContentType.EPISODE,
            contentId = "ep_205",
            parentSeriesId = "sev",
            title = "Severance - s02e05 - Trojan's Horse",
            subtitle = "",
            streamUrl = "http://example.test/s02e05.mp4",
            releaseYear = "2025",
            categoryName = "Thriller"
        )
        val parsed = resolveVodDockMetadata(episodeFromRawTitle, isSeriesEpisode = true)
        assertEquals("Severance", parsed.seriesName)
        assertEquals("S02E05", parsed.episodeCode)
        assertEquals("Trojan's Horse", parsed.displayTitle)
        assertEquals("2025 · Thriller", parsed.metaLine)

        val movie = ActiveMediaDescriptor(
            profileId = 1L,
            contentType = MediaContentType.VOD,
            contentId = "vod_9",
            title = "Interstellar",
            streamUrl = "http://example.test/interstellar.mp4",
            releaseYear = "2014",
            categoryName = "Sci-Fi"
        )
        val parsedMovie = resolveVodDockMetadata(movie, isSeriesEpisode = false)
        assertEquals("", parsedMovie.seriesName)
        assertEquals("", parsedMovie.episodeCode)
        assertEquals("Interstellar", parsedMovie.displayTitle)
        assertEquals("2014 · Sci-Fi", parsedMovie.metaLine)
    }

    @Test
    fun `live tv player stays hidden on channel open while movies and episodes open with dock`() {
        assertFalse(shouldShowControlsOnMediaOpen(MediaContentType.LIVE))
        assertFalse(shouldShowControlsOnMediaOpen(null))
        assertTrue(shouldShowControlsOnMediaOpen(MediaContentType.VOD))
        assertTrue(shouldShowControlsOnMediaOpen(MediaContentType.EPISODE))
    }
}
