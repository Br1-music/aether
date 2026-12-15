package com.example

import com.example.domain.model.Channel
import com.example.domain.model.ChannelEpgNowNext
import com.example.domain.model.EpgProgram
import com.example.domain.model.MediaContentType
import com.example.domain.model.TvSeries
import com.example.domain.model.VodMovie
import com.example.domain.model.WatchHistoryItem
import com.example.ui.home.HomeDashboardAggregator
import com.example.ui.home.HomeRecommendationTarget
import com.example.ui.home.HomeTipCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class HomeDashboardAggregatorTest {

    private fun todayAt(hour: Int, minute: Int = 0): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun detectSportDiscipline_identifiesDisciplinesAndIgnoresNonSports() {
        val skyCalcio = Channel(
            id = 1,
            profileId = 1,
            streamId = "s1",
            name = "Sky Sport Calcio HD",
            streamUrl = "http://test/1",
            categoryName = "Sport Italia"
        )
        val matchProgram = EpgProgram(
            profileId = 1,
            channelEpgId = "skycalcio",
            title = "Serie A: Inter - Milan",
            description = "Derby di Milano in diretta",
            startTimeMs = todayAt(20, 45),
            endTimeMs = todayAt(22, 45),
            category = "Sport"
        )
        assertEquals("Calcio", HomeDashboardAggregator.detectSportDiscipline(skyCalcio, matchProgram))

        val motoriChannel = Channel(
            id = 2,
            profileId = 1,
            streamId = "s2",
            name = "Sky Sport F1",
            streamUrl = "http://test/2",
            categoryName = "Motori"
        )
        assertEquals("Motori", HomeDashboardAggregator.detectSportDiscipline(motoriChannel, null))

        val cinemaChannel = Channel(
            id = 3,
            profileId = 1,
            streamId = "c1",
            name = "Sky Cinema Uno",
            streamUrl = "http://test/3",
            categoryName = "Cinema"
        )
        val movieProg = EpgProgram(
            profileId = 1,
            channelEpgId = "cinema1",
            title = "Il Padrino",
            description = "Drammatico classico",
            startTimeMs = todayAt(21, 0),
            endTimeMs = todayAt(23, 30),
            category = "Film"
        )
        assertNull(HomeDashboardAggregator.detectSportDiscipline(cinemaChannel, movieProg))
    }

    @Test
    fun build_populatesTvTodaySportsFavoritesSuggestionsAndTips() {
        val nowMs = todayAt(16, 30)

        val rai1 = Channel(
            id = 1,
            profileId = 1,
            streamId = "rai1",
            name = "Rai 1 HD",
            streamUrl = "http://stream/rai1",
            categoryName = "Intrattenimento",
            epgChannelId = "rai1.it",
            isFavorite = true
        )
        val dazn1 = Channel(
            id = 2,
            profileId = 1,
            streamId = "dazn1",
            name = "DAZN 1",
            streamUrl = "http://stream/dazn1",
            categoryName = "Sport Italia",
            epgChannelId = "dazn1.it",
            isFavorite = false
        )

        val raiNow = EpgProgram(
            profileId = 1,
            channelEpgId = "rai1.it",
            title = "La Vita in Diretta",
            description = "Attualità e cronaca",
            startTimeMs = todayAt(16, 0),
            endTimeMs = todayAt(18, 45)
        )
        val raiPrime = EpgProgram(
            profileId = 1,
            channelEpgId = "rai1.it",
            title = "Film in Prima Serata",
            description = "Speciale cinema",
            startTimeMs = todayAt(21, 30),
            endTimeMs = todayAt(23, 20)
        )
        val sportNow = EpgProgram(
            profileId = 1,
            channelEpgId = "dazn1.it",
            title = "Diretta Gol Serie A",
            description = "Partite in diretta",
            startTimeMs = todayAt(16, 0),
            endTimeMs = todayAt(18, 0),
            category = "Sport"
        )
        val sportLater = EpgProgram(
            profileId = 1,
            channelEpgId = "dazn1.it",
            title = "Champions League: Post Partita",
            description = "Analisi e highlights",
            startTimeMs = todayAt(20, 45),
            endTimeMs = todayAt(22, 45),
            category = "Sport"
        )

        val favMovie = VodMovie(
            id = 10,
            profileId = 1,
            streamId = "m_fav",
            title = "Blade Runner 2049",
            streamUrl = "http://vod/10",
            categoryName = "Fantascienza",
            genre = "Fantascienza, Thriller",
            rating = 8.1,
            isFavorite = true
        )
        val matchingSciFiMovie = VodMovie(
            id = 11,
            profileId = 1,
            streamId = "m_rec",
            title = "Dune: Parte Due",
            streamUrl = "http://vod/11",
            posterUrl = "http://img/dune2.jpg",
            categoryName = "Fantascienza",
            genre = "Fantascienza, Avventura",
            rating = 8.6,
            isFavorite = false
        )
        val topComedySeries = TvSeries(
            id = 20,
            profileId = 1,
            seriesId = "s_top",
            title = "The Bear",
            coverUrl = "http://img/bear.jpg",
            categoryName = "Drammatico",
            genre = "Drammatico",
            rating = 8.5,
            isFavorite = false
        )
        val resumeItem = WatchHistoryItem(
            id = 1,
            profileId = 1,
            contentType = MediaContentType.VOD,
            contentId = "m_resume",
            title = "Interstellar",
            subtitle = "Fantascienza",
            streamUrl = "http://vod/interstellar",
            positionMs = 45 * 60_000L,
            durationMs = 169 * 60_000L,
            updatedAtMs = nowMs - 60_000L
        )

        val state = HomeDashboardAggregator.build(
            channels = listOf(rai1, dazn1),
            epgProgramsByChannel = mapOf(
                "rai1.it" to listOf(raiNow, raiPrime),
                "dazn1.it" to listOf(sportNow, sportLater)
            ),
            nowNextEpg = mapOf(
                "rai1.it" to ChannelEpgNowNext(now = raiNow, next = raiPrime),
                "dazn1.it" to ChannelEpgNowNext(now = sportNow, next = sportLater)
            ),
            favoriteChannels = listOf(rai1),
            favoriteMovies = listOf(favMovie),
            favoriteSeries = emptyList(),
            watchHistory = listOf(resumeItem),
            candidateMovies = listOf(matchingSciFiMovie),
            candidateSeries = listOf(topComedySeries),
            watchlistItems = emptyList(),
            heroTmdbCache = emptyMap(),
            totalChannelsCount = 2,
            totalMoviesCount = 2,
            totalSeriesCount = 1,
            nowMs = nowMs
        )

        assertTrue(state.hasEpgData)
        assertEquals(2, state.tvNowItems.size)
        assertTrue(state.tvPrimeTimeItems.any { it.program?.title == "Film in Prima Serata" })
        assertEquals(1, state.sportsLiveNow.size)
        assertEquals("Calcio", state.sportsLiveNow.first().sportDiscipline)
        assertEquals(1, state.sportsTodayLater.size)
        assertEquals("Sport Italia", state.primarySportCategoryName)
        assertEquals(2, state.totalFavoritesCount)
        assertEquals(1, state.continueWatching.size)

        // Personalized recommendation should match user's Fantascienza taste
        assertTrue(state.personalizedPicks.isNotEmpty())
        val firstPersonal = state.personalizedPicks.first()
        assertTrue(firstPersonal.target is HomeRecommendationTarget.Movie)
        assertEquals("Dune: Parte Due", firstPersonal.title)
        assertTrue(firstPersonal.reasonBadge.contains("Fantascienza", ignoreCase = true))

        // Curated highlights should surface high-rated non-matching series
        assertTrue(state.curatedHighlights.any { it.title == "The Bear" })

        // Hero spotlight prioritizes live sports event
        assertNotNull(state.heroSpotlight)
        assertTrue(state.heroSpotlight!!.isLive)
        assertEquals("Diretta Gol Serie A", state.heroSpotlight!!.title)

        // Smart tips include Resume, Sport, Prime Time, and For You
        assertTrue(state.smartTips.any { it.category == HomeTipCategory.RESUME })
        assertTrue(state.smartTips.any { it.category == HomeTipCategory.SPORT })
        assertFalse(state.smartTips.isEmpty())
    }

    @Test
    fun build_gracefullyHandlesNoEpgAndSuggestsEpgSync() {
        val ch1 = Channel(
            id = 1,
            profileId = 1,
            streamId = "s1",
            name = "Eurosport 1",
            streamUrl = "http://stream/es1",
            categoryName = "Sport"
        )
        val state = HomeDashboardAggregator.build(
            channels = listOf(ch1),
            epgProgramsByChannel = emptyMap(),
            nowNextEpg = emptyMap(),
            favoriteChannels = emptyList(),
            favoriteMovies = emptyList(),
            favoriteSeries = emptyList(),
            watchHistory = emptyList(),
            candidateMovies = emptyList(),
            candidateSeries = emptyList(),
            watchlistItems = emptyList(),
            heroTmdbCache = emptyMap(),
            totalChannelsCount = 1,
            totalMoviesCount = 0,
            totalSeriesCount = 0,
            nowMs = todayAt(14, 0)
        )

        assertFalse(state.hasEpgData)
        assertEquals(1, state.tvFallbackChannels.size)
        assertEquals(1, state.sportsFallbackChannels.size)
        assertEquals(1, state.liveOnAirCarouselItems.size)
        assertTrue(state.smartTips.any { it.category == HomeTipCategory.SETUP })
    }

    @Test
    fun build_liveOnAirCarouselInterleavesNonSportAndSportChannels() {
        val nowMs = todayAt(15, 30)
        val sport1 = Channel(1, 1, "sp1", "Sky Sport 24", "http://s/1", categoryName = "Sport", epgChannelId = "sp1", isFavorite = true)
        val sport2 = Channel(2, 1, "sp2", "Sky Sport Uno", "http://s/2", categoryName = "Sport", epgChannelId = "sp2", isFavorite = true)
        val sport3 = Channel(3, 1, "sp3", "DAZN 1", "http://s/3", categoryName = "Sport", epgChannelId = "sp3", isFavorite = true)
        val rai1 = Channel(4, 1, "r1", "Rai 1", "http://s/4", categoryName = "Intrattenimento", epgChannelId = "r1")
        val cinema1 = Channel(5, 1, "c1", "Sky Cinema Uno", "http://s/5", categoryName = "Cinema", epgChannelId = "c1")
        val news1 = Channel(6, 1, "n1", "Sky TG24", "http://s/6", categoryName = "News", epgChannelId = "n1")

        fun prog(epgId: String, title: String, cat: String = "") = EpgProgram(
            profileId = 1,
            channelEpgId = epgId,
            title = title,
            startTimeMs = todayAt(15, 0),
            endTimeMs = todayAt(16, 30),
            category = cat
        )

        val nowMap = mapOf(
            "sp1" to ChannelEpgNowNext(now = prog("sp1", "Sport 24 Today", "Sport"), next = null),
            "sp2" to ChannelEpgNowNext(now = prog("sp2", "Speciale Calcio", "Sport"), next = null),
            "sp3" to ChannelEpgNowNext(now = prog("sp3", "Diretta Serie A", "Sport"), next = null),
            "r1" to ChannelEpgNowNext(now = prog("r1", "La Vita in Diretta", "Attualità"), next = null),
            "c1" to ChannelEpgNowNext(now = prog("c1", "Interstellar", "Film"), next = null),
            "n1" to ChannelEpgNowNext(now = prog("n1", "Edizione Pomeriggio", "News"), next = null)
        )

        val sampleMovies = listOf(
            VodMovie(101, 1, "m1", "Dune", "http://v/1", posterUrl = "http://img/m1.jpg", categoryName = "Sci-Fi", rating = 8.4),
            VodMovie(102, 1, "m2", "Oppenheimer", "http://v/2", posterUrl = "http://img/m2.jpg", categoryName = "Drammatico", rating = 8.6)
        )
        val sampleSeries = listOf(
            TvSeries(201, 1, "ser1", "Severance", coverUrl = "http://img/s1.jpg", categoryName = "Thriller", rating = 8.7),
            TvSeries(202, 1, "ser2", "The Last of Us", coverUrl = "http://img/s2.jpg", categoryName = "Azione", rating = 8.8)
        )

        val state = HomeDashboardAggregator.build(
            channels = listOf(sport1, sport2, sport3, rai1, cinema1, news1),
            epgProgramsByChannel = nowMap.mapValues { listOfNotNull(it.value.now) },
            nowNextEpg = nowMap,
            favoriteChannels = listOf(sport1, sport2, sport3),
            favoriteMovies = emptyList(),
            favoriteSeries = emptyList(),
            watchHistory = emptyList(),
            candidateMovies = sampleMovies,
            candidateSeries = sampleSeries,
            watchlistItems = emptyList(),
            heroTmdbCache = emptyMap(),
            totalChannelsCount = 6,
            totalMoviesCount = 2,
            totalSeriesCount = 2,
            nowMs = nowMs,
            randomSeed = 42L
        )

        val carousel = state.liveOnAirCarouselItems
        assertEquals(6, carousel.size)
        // First two cards must be non-sport channels from different categories, not dominated by sport
        assertFalse(carousel[0].isSport)
        assertFalse(carousel[1].isSport)
        assertTrue(carousel.any { it.channel.categoryName == "Intrattenimento" })
        assertTrue(carousel.any { it.channel.categoryName == "Cinema" })
        assertTrue(carousel.any { it.channel.categoryName == "News" })
        assertTrue(carousel.any { it.isSport })

        // Featured carousel must mix live channels with random movies and TV series
        val featured = state.featuredCarouselItems
        assertEquals(10, featured.size)
        assertTrue(featured.any { it is com.example.ui.home.HomeFeaturedCarouselItem.LiveChannel })
        assertTrue(featured.any { it is com.example.ui.home.HomeFeaturedCarouselItem.Movie })
        assertTrue(featured.any { it is com.example.ui.home.HomeFeaturedCarouselItem.Series })
    }
}
