package com.example.data.remote.tmdb

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class TmdbSearchResponseDto(
    @Json(name = "page") val page: Int = 1,
    @Json(name = "results") val results: List<TmdbSearchResultDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbSearchResultDto(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "media_type") val mediaType: String = "",
    @Json(name = "title") val title: String = "",
    @Json(name = "original_title") val originalTitle: String = "",
    @Json(name = "name") val name: String = "",
    @Json(name = "original_name") val originalName: String = "",
    @Json(name = "overview") val overview: String = "",
    @Json(name = "release_date") val releaseDate: String = "",
    @Json(name = "first_air_date") val firstAirDate: String = "",
    @Json(name = "poster_path") val posterPath: String = "",
    @Json(name = "backdrop_path") val backdropPath: String = "",
    @Json(name = "vote_average") val voteAverage: Double = 0.0,
    @Json(name = "popularity") val popularity: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class TmdbMovieDetailsDto(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "title") val title: String = "",
    @Json(name = "original_title") val originalTitle: String = "",
    @Json(name = "tagline") val tagline: String = "",
    @Json(name = "overview") val overview: String = "",
    @Json(name = "backdrop_path") val backdropPath: String = "",
    @Json(name = "poster_path") val posterPath: String = "",
    @Json(name = "vote_average") val voteAverage: Double = 0.0,
    @Json(name = "vote_count") val voteCount: Int = 0,
    @Json(name = "release_date") val releaseDate: String = "",
    @Json(name = "runtime") val runtime: Int? = null,
    @Json(name = "genres") val genres: List<TmdbGenreDto> = emptyList(),
    @Json(name = "spoken_languages") val spokenLanguages: List<TmdbSpokenLanguageDto> = emptyList(),
    @Json(name = "credits") val credits: TmdbCreditsDto? = null,
    @Json(name = "images") val images: TmdbImagesDto? = null,
    @Json(name = "videos") val videos: TmdbVideosResponseDto? = null,
    @Json(name = "similar") val similar: TmdbSearchResponseDto? = null,
    @Json(name = "release_dates") val releaseDates: TmdbReleaseDatesResponseDto? = null,
    @Json(name = "watch/providers") val watchProviders: TmdbWatchProvidersResponseDto? = null
)

@JsonClass(generateAdapter = true)
data class TmdbTvDetailsDto(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "name") val name: String = "",
    @Json(name = "original_name") val originalName: String = "",
    @Json(name = "tagline") val tagline: String = "",
    @Json(name = "overview") val overview: String = "",
    @Json(name = "backdrop_path") val backdropPath: String = "",
    @Json(name = "poster_path") val posterPath: String = "",
    @Json(name = "vote_average") val voteAverage: Double = 0.0,
    @Json(name = "vote_count") val voteCount: Int = 0,
    @Json(name = "first_air_date") val firstAirDate: String = "",
    @Json(name = "episode_run_time") val episodeRunTime: List<Int> = emptyList(),
    @Json(name = "number_of_seasons") val numberOfSeasons: Int = 0,
    @Json(name = "genres") val genres: List<TmdbGenreDto> = emptyList(),
    @Json(name = "spoken_languages") val spokenLanguages: List<TmdbSpokenLanguageDto> = emptyList(),
    @Json(name = "created_by") val createdBy: List<TmdbCreatorDto> = emptyList(),
    @Json(name = "credits") val credits: TmdbCreditsDto? = null,
    @Json(name = "images") val images: TmdbImagesDto? = null,
    @Json(name = "videos") val videos: TmdbVideosResponseDto? = null,
    @Json(name = "similar") val similar: TmdbSearchResponseDto? = null,
    @Json(name = "content_ratings") val contentRatings: TmdbContentRatingsResponseDto? = null,
    @Json(name = "watch/providers") val watchProviders: TmdbWatchProvidersResponseDto? = null
)

@JsonClass(generateAdapter = true)
data class TmdbGenreDto(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "name") val name: String = ""
)

@JsonClass(generateAdapter = true)
data class TmdbSpokenLanguageDto(
    @Json(name = "iso_639_1") val iso6391: String = "",
    @Json(name = "english_name") val englishName: String = "",
    @Json(name = "name") val name: String = ""
)

@JsonClass(generateAdapter = true)
data class TmdbCreatorDto(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "name") val name: String = ""
)

@JsonClass(generateAdapter = true)
data class TmdbCreditsDto(
    @Json(name = "cast") val cast: List<TmdbCastDto> = emptyList(),
    @Json(name = "crew") val crew: List<TmdbCrewDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbCastDto(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "name") val name: String = "",
    @Json(name = "character") val character: String = "",
    @Json(name = "profile_path") val profilePath: String = "",
    @Json(name = "known_for_department") val knownForDepartment: String = "Acting",
    @Json(name = "order") val order: Int = 999
)

@JsonClass(generateAdapter = true)
data class TmdbCrewDto(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "name") val name: String = "",
    @Json(name = "job") val job: String = "",
    @Json(name = "department") val department: String = "",
    @Json(name = "profile_path") val profilePath: String = ""
)

@JsonClass(generateAdapter = true)
data class TmdbImagesDto(
    @Json(name = "logos") val logos: List<TmdbImageAssetDto> = emptyList(),
    @Json(name = "backdrops") val backdrops: List<TmdbImageAssetDto> = emptyList(),
    @Json(name = "posters") val posters: List<TmdbImageAssetDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbImageAssetDto(
    @Json(name = "file_path") val filePath: String = "",
    @Json(name = "iso_639_1") val iso6391: String = "",
    @Json(name = "vote_average") val voteAverage: Double = 0.0,
    @Json(name = "width") val width: Int = 0,
    @Json(name = "height") val height: Int = 0
)

@JsonClass(generateAdapter = true)
data class TmdbVideosResponseDto(
    @Json(name = "results") val results: List<TmdbVideoDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbVideoDto(
    @Json(name = "key") val key: String = "",
    @Json(name = "site") val site: String = "",
    @Json(name = "type") val type: String = "",
    @Json(name = "official") val official: Boolean = false,
    @Json(name = "iso_639_1") val iso6391: String = ""
)

@JsonClass(generateAdapter = true)
data class TmdbReleaseDatesResponseDto(
    @Json(name = "results") val results: List<TmdbCountryReleaseDatesDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbCountryReleaseDatesDto(
    @Json(name = "iso_3166_1") val iso31661: String = "",
    @Json(name = "release_dates") val releaseDates: List<TmdbReleaseDateEntryDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbReleaseDateEntryDto(
    @Json(name = "certification") val certification: String = ""
)

@JsonClass(generateAdapter = true)
data class TmdbContentRatingsResponseDto(
    @Json(name = "results") val results: List<TmdbContentRatingEntryDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbContentRatingEntryDto(
    @Json(name = "iso_3166_1") val iso31661: String = "",
    @Json(name = "rating") val rating: String = ""
)

@JsonClass(generateAdapter = true)
data class TmdbSeasonDetailsDto(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "season_number") val seasonNumber: Int = 1,
    @Json(name = "episodes") val episodes: List<TmdbEpisodeDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbEpisodeDto(
    @Json(name = "episode_number") val episodeNumber: Int = 0,
    @Json(name = "season_number") val seasonNumber: Int = 1,
    @Json(name = "name") val name: String = "",
    @Json(name = "overview") val overview: String = "",
    @Json(name = "still_path") val stillPath: String = "",
    @Json(name = "air_date") val airDate: String = "",
    @Json(name = "runtime") val runtime: Int? = null,
    @Json(name = "vote_average") val voteAverage: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class TmdbPersonDetailsDto(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "name") val name: String = "",
    @Json(name = "biography") val biography: String = "",
    @Json(name = "birthday") val birthday: String = "",
    @Json(name = "place_of_birth") val placeOfBirth: String = "",
    @Json(name = "profile_path") val profilePath: String = "",
    @Json(name = "known_for_department") val knownForDepartment: String = "",
    @Json(name = "combined_credits") val combinedCredits: TmdbPersonCombinedCreditsDto? = null
)

@JsonClass(generateAdapter = true)
data class TmdbPersonCombinedCreditsDto(
    @Json(name = "cast") val cast: List<TmdbPersonCreditEntryDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbPersonCreditEntryDto(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "media_type") val mediaType: String = "",
    @Json(name = "title") val title: String = "",
    @Json(name = "name") val name: String = "",
    @Json(name = "original_title") val originalTitle: String = "",
    @Json(name = "original_name") val originalName: String = "",
    @Json(name = "overview") val overview: String = "",
    @Json(name = "poster_path") val posterPath: String = "",
    @Json(name = "backdrop_path") val backdropPath: String = "",
    @Json(name = "release_date") val releaseDate: String = "",
    @Json(name = "first_air_date") val firstAirDate: String = "",
    @Json(name = "vote_average") val voteAverage: Double = 0.0,
    @Json(name = "popularity") val popularity: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class TmdbPersonSearchResponseDto(
    @Json(name = "page") val page: Int = 1,
    @Json(name = "results") val results: List<TmdbPersonSearchItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbPersonSearchItemDto(
    @Json(name = "id") val id: Int = 0,
    @Json(name = "name") val name: String = "",
    @Json(name = "profile_path") val profilePath: String = "",
    @Json(name = "known_for_department") val knownForDepartment: String = "",
    @Json(name = "popularity") val popularity: Double = 0.0,
    @Json(name = "known_for") val knownFor: List<TmdbSearchResultDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbGenresResponseDto(
    @Json(name = "genres") val genres: List<TmdbGenreDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbWatchProvidersResponseDto(
    @Json(name = "results") val results: Map<String, TmdbCountryWatchProvidersDto> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class TmdbCountryWatchProvidersDto(
    @Json(name = "link") val link: String = "",
    @Json(name = "flatrate") val flatrate: List<TmdbWatchProviderDto> = emptyList(),
    @Json(name = "free") val free: List<TmdbWatchProviderDto> = emptyList(),
    @Json(name = "ads") val ads: List<TmdbWatchProviderDto> = emptyList(),
    @Json(name = "rent") val rent: List<TmdbWatchProviderDto> = emptyList(),
    @Json(name = "buy") val buy: List<TmdbWatchProviderDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbWatchProviderDto(
    @Json(name = "provider_id") val providerId: Int = 0,
    @Json(name = "provider_name") val providerName: String = "",
    @Json(name = "logo_path") val logoPath: String = "",
    @Json(name = "display_priority") val displayPriority: Int = 999
)
