package com.example.domain.model

/**
 * Single TMDB widescreen wallpaper slide shown in the extended long-pause
 * ambient screensaver gallery for movies and TV series in the user's library.
 */
data class AmbientWallpaperSlide(
    val id: String,
    val title: String,
    val backdropUrl: String,
    val logoUrl: String = "",
    val mediaTypeLabel: String = "", // "FILM" or "SERIE TV"
    val releaseYear: String = "",
    val ratingText: String = "",
    val tagline: String = ""
)
