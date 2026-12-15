package com.example.domain.model

data class VodMovie(
    val id: Long = 0,
    val profileId: Long,
    val streamId: String,
    val title: String,
    val streamUrl: String,
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val categoryId: String = "",
    val categoryName: String = "Film",
    val plot: String = "",
    val cast: String = "",
    val director: String = "",
    val genre: String = "",
    val releaseYear: String = "",
    val durationMinutes: Int = 0,
    val rating: Double = 0.0,
    val trailerYoutubeId: String = "",
    val tmdbId: String = "",
    val containerExtension: String = "mp4",
    val customUserAgent: String = "",
    val isFavorite: Boolean = false,
    val isLocked: Boolean = false,
    val detailsLoaded: Boolean = false,
    val addedAtSec: Long = 0L
)
