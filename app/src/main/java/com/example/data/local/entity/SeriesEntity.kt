package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.SeriesEpisode
import com.example.domain.model.TvSeries

@Entity(
    tableName = "tv_series",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("profileId"),
        Index(value = ["profileId", "seriesId"], unique = true),
        Index(value = ["profileId", "categoryName"]),
        Index(value = ["profileId", "isFavorite"]),
        Index(value = ["profileId", "rating"]),
        Index(value = ["profileId", "addedAtSec"])
    ]
)
data class SeriesEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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
) {
    fun toDomain(): TvSeries = TvSeries(
        id = id,
        profileId = profileId,
        seriesId = seriesId,
        title = title,
        coverUrl = coverUrl,
        backdropUrl = backdropUrl,
        categoryId = categoryId,
        categoryName = categoryName,
        plot = plot,
        cast = cast,
        director = director,
        genre = genre,
        releaseYear = releaseYear,
        rating = rating,
        trailerYoutubeId = trailerYoutubeId,
        tmdbId = tmdbId,
        isFavorite = isFavorite,
        isLocked = isLocked,
        detailsLoaded = detailsLoaded,
        addedAtSec = addedAtSec
    )

    companion object {
        fun fromDomain(series: TvSeries): SeriesEntity = SeriesEntity(
            id = series.id,
            profileId = series.profileId,
            seriesId = series.seriesId,
            title = series.title,
            coverUrl = series.coverUrl,
            backdropUrl = series.backdropUrl,
            categoryId = series.categoryId,
            categoryName = series.categoryName,
            plot = series.plot,
            cast = series.cast,
            director = series.director,
            genre = series.genre,
            releaseYear = series.releaseYear,
            rating = series.rating,
            trailerYoutubeId = series.trailerYoutubeId,
            tmdbId = series.tmdbId,
            isFavorite = series.isFavorite,
            isLocked = series.isLocked,
            detailsLoaded = series.detailsLoaded,
            addedAtSec = series.addedAtSec
        )
    }
}

@Entity(
    tableName = "series_episodes",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["profileId", "seriesId"]),
        Index(value = ["profileId", "episodeId"], unique = true)
    ]
)
data class EpisodeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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
) {
    fun toDomain(): SeriesEpisode = SeriesEpisode(
        id = id,
        profileId = profileId,
        seriesId = seriesId,
        episodeId = episodeId,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        title = title,
        streamUrl = streamUrl,
        plot = plot,
        thumbnailUrl = thumbnailUrl,
        airDate = airDate,
        durationMinutes = durationMinutes,
        containerExtension = containerExtension,
        isWatched = isWatched,
        watchedPositionMs = watchedPositionMs
    )

    companion object {
        fun fromDomain(ep: SeriesEpisode): EpisodeEntity = EpisodeEntity(
            id = ep.id,
            profileId = ep.profileId,
            seriesId = ep.seriesId,
            episodeId = ep.episodeId,
            seasonNumber = ep.seasonNumber,
            episodeNumber = ep.episodeNumber,
            title = ep.title,
            streamUrl = ep.streamUrl,
            plot = ep.plot,
            thumbnailUrl = ep.thumbnailUrl,
            airDate = ep.airDate,
            durationMinutes = ep.durationMinutes,
            containerExtension = ep.containerExtension,
            isWatched = ep.isWatched,
            watchedPositionMs = ep.watchedPositionMs
        )
    }
}
