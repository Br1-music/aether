package com.example.domain.model

data class TvSeries(
    val id: Long = 0,
    val profileId: Long,
    val seriesId: String,
    val title: String,
    val coverUrl: String = "",
    val backdropUrl: String = "",
    val categoryId: String = "",
    val categoryName: String = "Serie TV",
    val plot: String = "",
    val cast: String = "",
    val director: String = "",
    val genre: String = "",
    val releaseYear: String = "",
    val rating: Double = 0.0,
    val trailerYoutubeId: String = "",
    val tmdbId: String = "",
    val isFavorite: Boolean = false,
    val isLocked: Boolean = false,
    val detailsLoaded: Boolean = false,
    val addedAtSec: Long = 0L
)

data class SeriesEpisode(
    val id: Long = 0,
    val profileId: Long,
    val seriesId: String,
    val episodeId: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val streamUrl: String,
    val plot: String = "",
    val thumbnailUrl: String = "",
    val airDate: String = "",
    val durationMinutes: Int = 0,
    val containerExtension: String = "mp4",
    val isWatched: Boolean = false,
    val watchedPositionMs: Long = 0L
)
