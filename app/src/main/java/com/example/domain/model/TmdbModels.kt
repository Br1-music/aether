package com.example.domain.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class TmdbEnrichedDetails(
    val tmdbId: Int,
    val mediaType: String, // "movie" or "tv"
    val title: String = "",
    val tagline: String = "",
    val overview: String = "",
    val officialLogoUrl: String = "",
    val backdropUrl: String = "",
    val posterUrl: String = "",
    val voteAverage: Double = 0.0,
    val voteCount: Int = 0,
    val releaseYear: String = "",
    val runtimeMinutes: Int = 0,
    val numberOfSeasons: Int = 0,
    val certification: String = "",
    val genres: List<String> = emptyList(),
    val cast: List<TmdbCastMember> = emptyList(),
    val director: String = "",
    val trailerYoutubeKey: String = "",
    val audioSubtitleInfo: String = "",
    val similarTitles: List<TmdbSimilarItem> = emptyList(),
    val watchProviders: List<TmdbWatchProvider> = emptyList(),
    val watchProvidersLink: String = "",
    val fetchedAtMs: Long = 0L
)

@JsonClass(generateAdapter = true)
data class TmdbWatchProvider(
    val providerId: Int,
    val providerName: String,
    val logoUrl: String = "",
    val availabilityType: String = "" // "Abbonamento", "Gratis", "Noleggio", "Acquisto"
)

@JsonClass(generateAdapter = true)
data class TmdbCastMember(
    val personId: Int,
    val name: String,
    val character: String = "",
    val profileUrl: String = "",
    val department: String = "Acting"
)

@JsonClass(generateAdapter = true)
data class TmdbSimilarItem(
    val tmdbId: Int,
    val title: String,
    val posterUrl: String = "",
    val releaseYear: String = "",
    val voteAverage: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class TmdbPersonDetails(
    val personId: Int,
    val name: String,
    val biography: String = "",
    val birthday: String = "",
    val placeOfBirth: String = "",
    val profileUrl: String = "",
    val knownForDepartment: String = "",
    val creditMovieTmdbIds: List<String> = emptyList(),
    val creditTvTmdbIds: List<String> = emptyList(),
    val creditTitles: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbEpisodeMetadata(
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String = "",
    val overview: String = "",
    val stillUrl: String = "",
    val airDate: String = "",
    val runtimeMinutes: Int = 0,
    val voteAverage: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class TmdbSeasonCachePayload(
    val tmdbId: Int,
    val seasonNumber: Int,
    val episodes: List<TmdbEpisodeMetadata> = emptyList()
)

data class ActorLibraryMatches(
    val member: TmdbCastMember,
    val personDetails: TmdbPersonDetails? = null,
    val matchingMovies: List<VodMovie> = emptyList(),
    val matchingSeries: List<TvSeries> = emptyList(),
    val isLoading: Boolean = false
)

enum class OnlineMediaFilter(val label: String) {
    ALL("Tutti"),
    MOVIES("Film"),
    SERIES("Serie TV"),
    ACTORS("Attori"),
    PUBLIC_DOMAIN("Free / Archive"),
    PERSONAL_SERVERS("Server Personali"),
    WATCHLIST("Da vedere")
}

data class TmdbOnlineItem(
    val tmdbId: Int,
    val mediaType: String, // "movie" or "tv"
    val title: String,
    val originalTitle: String = "",
    val overview: String = "",
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val releaseYear: String = "",
    val voteAverage: Double = 0.0,
    val popularity: Double = 0.0
) {
    val uniqueKey: String get() = "${mediaType}_$tmdbId"
    val isMovie: Boolean get() = mediaType == "movie"
}

data class TmdbOnlineMatchResult(
    val item: TmdbOnlineItem,
    val details: TmdbEnrichedDetails? = null,
    val matchedMovie: VodMovie? = null,
    val matchedSeries: TvSeries? = null,
    val personalServerMatches: List<PersonalMediaItem> = emptyList(),
    val isLoading: Boolean = false
)
