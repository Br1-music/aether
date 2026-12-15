package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.VodMovie

@Entity(
    tableName = "vod_movies",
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
        Index(value = ["profileId", "streamId"], unique = true),
        Index(value = ["profileId", "categoryName"]),
        Index(value = ["profileId", "isFavorite"]),
        Index(value = ["profileId", "rating"]),
        Index(value = ["profileId", "addedAtSec"])
    ]
)
data class VodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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
) {
    fun toDomain(): VodMovie = VodMovie(
        id = id,
        profileId = profileId,
        streamId = streamId,
        title = title,
        streamUrl = streamUrl,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        categoryId = categoryId,
        categoryName = categoryName,
        plot = plot,
        cast = cast,
        director = director,
        genre = genre,
        releaseYear = releaseYear,
        durationMinutes = durationMinutes,
        rating = rating,
        trailerYoutubeId = trailerYoutubeId,
        tmdbId = tmdbId,
        containerExtension = containerExtension,
        customUserAgent = customUserAgent,
        isFavorite = isFavorite,
        isLocked = isLocked,
        detailsLoaded = detailsLoaded,
        addedAtSec = addedAtSec
    )

    companion object {
        fun fromDomain(movie: VodMovie): VodEntity = VodEntity(
            id = movie.id,
            profileId = movie.profileId,
            streamId = movie.streamId,
            title = movie.title,
            streamUrl = movie.streamUrl,
            posterUrl = movie.posterUrl,
            backdropUrl = movie.backdropUrl,
            categoryId = movie.categoryId,
            categoryName = movie.categoryName,
            plot = movie.plot,
            cast = movie.cast,
            director = movie.director,
            genre = movie.genre,
            releaseYear = movie.releaseYear,
            durationMinutes = movie.durationMinutes,
            rating = movie.rating,
            trailerYoutubeId = movie.trailerYoutubeId,
            tmdbId = movie.tmdbId,
            containerExtension = movie.containerExtension,
            customUserAgent = movie.customUserAgent,
            isFavorite = movie.isFavorite,
            isLocked = movie.isLocked,
            detailsLoaded = movie.detailsLoaded,
            addedAtSec = movie.addedAtSec
        )
    }
}
