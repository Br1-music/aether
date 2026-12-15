package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AetherDatabase
import com.example.data.local.entity.ChannelEntity
import com.example.data.local.entity.ProfileEntity
import com.example.data.remote.archive.InternetArchiveClient
import com.example.data.remote.mediaserver.PersonalMediaServerClient
import com.example.data.repository.PlaylistRepository
import com.example.domain.model.ArchiveCategoryFilter
import com.example.domain.model.OnlineDiscoverFilters
import com.example.domain.model.OnlineSortOption
import com.example.domain.model.OnlineYearOption
import com.example.domain.model.ProfileType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OnlineSourcesTest {

    @Test
    fun internetArchive_parsesSearchResultsAndBestMp4Stream() {
        val client = InternetArchiveClient()
        val query = client.buildLuceneQuery("Night of the Living Dead", ArchiveCategoryFilter.SCI_FI)
        assertTrue(query.contains("mediatype:(movies)"))
        assertTrue(query.contains("sci_fi_horror"))
        assertTrue(query.contains("Night"))

        val searchJson = """
            {
              "response": {
                "docs": [
                  {
                    "identifier": "night_of_the_living_dead",
                    "title": "Night of the Living Dead",
                    "creator": "George A. Romero",
                    "year": "1968",
                    "description": "<p>Classic <b>public domain</b> film.</p>",
                    "downloads": 512000,
                    "runtime": "96 min",
                    "collection": ["sci_fi_horror", "feature_films"]
                  }
                ]
              }
            }
        """.trimIndent()
        val items = client.parseSearchResponse(searchJson)
        assertEquals(1, items.size)
        val first = items.first()
        assertEquals("night_of_the_living_dead", first.identifier)
        assertEquals("1968", first.year)
        assertEquals("Classic public domain film.", first.description)
        assertEquals("Sci-Fi & Horror", first.collectionLabel)
        assertTrue(first.posterUrl.contains("archive.org/services/img/night_of_the_living_dead"))

        val metadataJson = """
            {
              "d1": "ia800101.us.archive.org",
              "dir": "/1/items/night_of_the_living_dead",
              "files": [
                { "name": "preview.ia.mp4", "format": "h.264 IA", "size": "12000000", "length": "5760" },
                { "name": "night_1968_hd.mp4", "format": "MPEG4", "size": "650000000", "length": "5760" },
                { "name": "thumb.jpg", "format": "JPEG", "size": "45000" }
              ]
            }
        """.trimIndent()
        val stream = client.parseBestPlayableFile(first.identifier, first.title, metadataJson)
        assertNotNull(stream)
        assertEquals(
            "https://ia800101.us.archive.org/1/items/night_of_the_living_dead/night_1968_hd.mp4",
            stream!!.streamUrl
        )
        assertEquals("1h 36m", stream.durationLabel)
    }

    @Test
    fun personalMediaServerClient_normalizesUrls() {
        val client = PersonalMediaServerClient()
        assertEquals("http://192.168.1.5:8096", client.normalizeBaseUrl("192.168.1.5:8096/"))
        assertEquals("https://media.example.org", client.normalizeBaseUrl(" https://media.example.org/// "))
        assertEquals("", client.normalizeBaseUrl("   "))
    }

    @Test
    fun onlineDiscoverFilters_tracksActiveState() {
        assertFalse(OnlineDiscoverFilters().hasActiveDiscoverCriteria)
        assertTrue(OnlineDiscoverFilters(genreId = 28).hasActiveDiscoverCriteria)
        assertTrue(OnlineDiscoverFilters(yearOption = OnlineYearOption.Y_2025).hasActiveDiscoverCriteria)
        assertTrue(OnlineDiscoverFilters(sortOption = OnlineSortOption.TOP_RATED).hasActiveDiscoverCriteria)
        assertTrue(OnlineDiscoverFilters(selectedPersonId = 500, selectedPersonName = "Tom Cruise").hasActiveDiscoverCriteria)
    }

    @Test
    fun liveChannelCategories_preservePlaylistDistributorOrderInsteadOfAlphabetical() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AetherDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val profileId = db.profileDao().insertProfile(
                ProfileEntity(
                    name = "Test Provider",
                    type = ProfileType.M3U_URL.name,
                    m3uSource = "https://example.com/playlist.m3u",
                    isActive = true
                )
            )
            // Intentionally non-alphabetical distributor order: Sport -> Cinema -> Intrattenimento -> Bambini
            db.channelDao().insertChannels(
                listOf(
                    ChannelEntity(
                        profileId = profileId,
                        streamId = "1",
                        name = "Sport Uno",
                        categoryName = "Sport",
                        streamUrl = "https://example.com/1.m3u8",
                        channelNumber = 1
                    ),
                    ChannelEntity(
                        profileId = profileId,
                        streamId = "2",
                        name = "Cinema Uno",
                        categoryName = "Cinema",
                        streamUrl = "https://example.com/2.m3u8",
                        channelNumber = 2
                    ),
                    ChannelEntity(
                        profileId = profileId,
                        streamId = "3",
                        name = "Sport Due",
                        categoryName = "Sport",
                        streamUrl = "https://example.com/3.m3u8",
                        channelNumber = 3
                    ),
                    ChannelEntity(
                        profileId = profileId,
                        streamId = "4",
                        name = "Intrattenimento Uno",
                        categoryName = "Intrattenimento",
                        streamUrl = "https://example.com/4.m3u8",
                        channelNumber = 4
                    ),
                    ChannelEntity(
                        profileId = profileId,
                        streamId = "5",
                        name = "Bambini Uno",
                        categoryName = "Bambini",
                        streamUrl = "https://example.com/5.m3u8",
                        channelNumber = 5
                    )
                )
            )

            val repo = PlaylistRepository(
                context = context,
                profileDao = db.profileDao(),
                channelDao = db.channelDao(),
                vodDao = db.vodDao(),
                seriesDao = db.seriesDao(),
                watchHistoryDao = db.watchHistoryDao()
            )

            val categories = repo.observeChannelCategories(profileId).first()
            assertEquals(
                listOf("Tutti", "Sport", "Cinema", "Intrattenimento", "Bambini"),
                categories
            )

            val counts = repo.observeChannelCategoryCounts(profileId).first()
            assertEquals(
                listOf("Sport" to 2, "Cinema" to 1, "Intrattenimento" to 1, "Bambini" to 1),
                counts.map { it.categoryName to it.itemCount }
            )
        } finally {
            db.close()
        }
    }
}
