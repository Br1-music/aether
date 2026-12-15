package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.requestFocus
import com.example.domain.model.TmdbEnrichedDetails
import com.example.domain.model.VodMovie
import com.example.ui.home.TabScrollAnchor
import com.example.ui.home.VodTab
import com.example.ui.theme.AetherTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VodTabScrollStabilityTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `vod tab survives scrolling across duplicate ids, overlapping favorites, and dynamic pagination while updating title preview`() {
        val initialMovies = (1..24).map { idx ->
            val category = when (idx % 4) {
                0 -> "Azione"
                1 -> "Sci-Fi"
                2 -> "Thriller"
                else -> "Dramma"
            }
            VodMovie(
                id = idx.toLong(),
                profileId = 1L,
                streamId = "vod_$idx",
                title = "Film Titolo $idx",
                categoryName = category,
                streamUrl = "https://example.com/movie_$idx.mp4",
                rating = 7.2 + (idx % 3) * 0.5,
                releaseYear = "${2018 + (idx % 7)}",
                plot = "Sinossi dettagliata del film numero $idx per verificare l'anteprima."
            )
        }
        // Include an intentional duplicate streamId to confirm deduplication prevents Lazy key crashes
        val duplicateOfFirst = initialMovies.first().copy(id = 999L)
        val extraPageMovies = (25..36).map { idx ->
            VodMovie(
                id = idx.toLong(),
                profileId = 1L,
                streamId = "vod_$idx",
                title = "Film Extra $idx",
                categoryName = "Avventura ${idx % 3}",
                streamUrl = "https://example.com/movie_$idx.mp4",
                rating = 8.1,
                releaseYear = "2025",
                plot = "Nuova pagina caricata dinamicamente durante lo scorrimento."
            )
        }
        val favorites = listOf(initialMovies[0], initialMovies[3], initialMovies[7])
        val tmdbCache = mapOf(
            "vod_1" to TmdbEnrichedDetails(
                tmdbId = 101,
                mediaType = "movie",
                title = "Film Titolo 1",
                overview = "Sinossi TMDB ad alta qualità per Film Titolo 1.",
                voteAverage = 8.4,
                releaseYear = "2024",
                runtimeMinutes = 128,
                genres = listOf("Sci-Fi", "Avventura"),
                director = "Denis Villeneuve"
            )
        )

        var openedStreamId: String? = null
        var loadMoreCalls = 0

        composeRule.setContent {
            AetherTheme {
                var movies by remember { mutableStateOf(initialMovies + duplicateOfFirst) }
                var total by remember { mutableIntStateOf(initialMovies.size + extraPageMovies.size) }

                VodTab(
                    movies = movies,
                    favoriteMovies = favorites,
                    totalCount = total,
                    selectedCategory = "Tutti",
                    favoritesOnly = false,
                    searchQuery = "",
                    profileName = "Demo",
                    scrollAnchor = TabScrollAnchor(
                        firstVisibleIndex = 0,
                        firstVisibleOffset = 0,
                        lastFocusedItemId = "vod_1"
                    ),
                    filterResetToken = 0,
                    heroTmdbCache = tmdbCache,
                    onSaveScrollAnchor = { _, _, _ -> },
                    onSelectAll = {},
                    onSelectFavorites = {},
                    onOpenCategories = {},
                    onSwitchProfile = {},
                    onOpenSearch = {},
                    onClearSearch = {},
                    onSelectSortOrder = {},
                    onSelectYearFilter = {},
                    onSelectRatingFilter = {},
                    onToggleFavorite = {},
                    onOpenMovie = { openedStreamId = it.streamId },
                    onLoadMore = {
                        loadMoreCalls++
                        if (movies.size <= initialMovies.size + 1) {
                            movies = movies + extraPageMovies
                        }
                    },
                    onSyncRequest = {}
                )
            }
        }

        composeRule.waitForIdle()

        // Hero title preview stage is rendered cleanly
        composeRule.onNodeWithTag("hero_preview_stage").assertIsDisplayed()

        // Scroll vertically through shelves (triggers dynamic pagination adding new shelf keys)
        composeRule.onNodeWithTag("vod_movies_grid").performScrollToIndex(2)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vod_movies_grid").performScrollToIndex(4)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vod_movies_grid").performScrollToIndex(0)
        composeRule.waitForIdle()

        // Focus card across shelves and click preview stage
        composeRule.onAllNodesWithTag("vod_card_vod_1")[0].requestFocus()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hero_preview_stage").performClick()
        composeRule.waitForIdle()

        assertEquals("vod_1", openedStreamId)
    }
}
