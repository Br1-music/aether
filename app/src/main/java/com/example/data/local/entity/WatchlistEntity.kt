package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.TmdbOnlineItem

@Entity(
    tableName = "tmdb_watchlist",
    indices = [
        Index("addedAtMs"),
        Index("mediaType")
    ]
)
data class WatchlistEntity(
    @PrimaryKey val uniqueKey: String,
    val tmdbId: Int,
    val mediaType: String, // "movie" or "tv"
    val title: String,
    val originalTitle: String = "",
    val overview: String = "",
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val releaseYear: String = "",
    val voteAverage: Double = 0.0,
    val addedAtMs: Long = System.currentTimeMillis()
) {
    fun toDomain(): TmdbOnlineItem = TmdbOnlineItem(
        tmdbId = tmdbId,
        mediaType = mediaType,
        title = title,
        originalTitle = originalTitle,
        overview = overview,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        releaseYear = releaseYear,
        voteAverage = voteAverage
    )

    companion object {
        fun fromDomain(item: TmdbOnlineItem, addedAtMs: Long = System.currentTimeMillis()): WatchlistEntity =
            WatchlistEntity(
                uniqueKey = item.uniqueKey,
                tmdbId = item.tmdbId,
                mediaType = item.mediaType,
                title = item.title,
                originalTitle = item.originalTitle,
                overview = item.overview,
                posterUrl = item.posterUrl,
                backdropUrl = item.backdropUrl,
                releaseYear = item.releaseYear,
                voteAverage = item.voteAverage,
                addedAtMs = addedAtMs
            )
    }
}
