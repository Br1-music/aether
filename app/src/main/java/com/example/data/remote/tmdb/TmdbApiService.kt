package com.example.data.remote.tmdb

import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

interface TmdbApiService {

    @GET("movie/{movie_id}")
    suspend fun getMovieDetails(
        @Path("movie_id") movieId: Int,
        @Query("language") language: String = "it-IT",
        @Query("append_to_response") appendToResponse: String = MOVIE_APPEND_FIELDS,
        @Query("include_image_language") includeImageLanguage: String = "it,en,null",
        @Query("include_video_language") includeVideoLanguage: String = "it,en",
        @Query("api_key") apiKey: String? = null,
        @Header("Authorization") authHeader: String? = null
    ): TmdbMovieDetailsDto

    @GET("tv/{tv_id}")
    suspend fun getTvDetails(
        @Path("tv_id") tvId: Int,
        @Query("language") language: String = "it-IT",
        @Query("append_to_response") appendToResponse: String = TV_APPEND_FIELDS,
        @Query("include_image_language") includeImageLanguage: String = "it,en,null",
        @Query("include_video_language") includeVideoLanguage: String = "it,en",
        @Query("api_key") apiKey: String? = null,
        @Header("Authorization") authHeader: String? = null
    ): TmdbTvDetailsDto

    @GET("search/movie")
    suspend fun searchMovie(
        @Query("query") query: String,
        @Query("year") year: Int? = null,
        @Query("language") language: String = "it-IT",
        @Query("include_adult") includeAdult: Boolean = false,
        @Query("api_key") apiKey: String? = null,
        @Header("Authorization") authHeader: String? = null
    ): TmdbSearchResponseDto

    @GET("search/tv")
    suspend fun searchTv(
        @Query("query") query: String,
        @Query("first_air_date_year") firstAirDateYear: Int? = null,
        @Query("language") language: String = "it-IT",
        @Query("include_adult") includeAdult: Boolean = false,
        @Query("api_key") apiKey: String? = null,
        @Header("Authorization") authHeader: String? = null
    ): TmdbSearchResponseDto

    @GET("tv/{tv_id}/season/{season_number}")
    suspend fun getTvSeasonDetails(
        @Path("tv_id") tvId: Int,
        @Path("season_number") seasonNumber: Int,
        @Query("language") language: String = "it-IT",
        @Query("api_key") apiKey: String? = null,
        @Header("Authorization") authHeader: String? = null
    ): TmdbSeasonDetailsDto

    @GET("search/multi")
    suspend fun searchMulti(
        @Query("query") query: String,
        @Query("language") language: String = "it-IT",
        @Query("include_adult") includeAdult: Boolean = false,
        @Query("page") page: Int = 1,
        @Query("api_key") apiKey: String? = null,
        @Header("Authorization") authHeader: String? = null
    ): TmdbSearchResponseDto

    @GET("trending/{media_type}/week")
    suspend fun getTrending(
        @Path("media_type") mediaType: String = "all",
        @Query("language") language: String = "it-IT",
        @Query("page") page: Int = 1,
        @Query("api_key") apiKey: String? = null,
        @Header("Authorization") authHeader: String? = null
    ): TmdbSearchResponseDto

    @GET("person/{person_id}")
    suspend fun getPersonDetails(
        @Path("person_id") personId: Int,
        @Query("language") language: String = "it-IT",
        @Query("append_to_response") appendToResponse: String = "combined_credits",
        @Query("api_key") apiKey: String? = null,
        @Header("Authorization") authHeader: String? = null
    ): TmdbPersonDetailsDto

    @GET("discover/movie")
    suspend fun discoverMovie(
        @Query("language") language: String = "it-IT",
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("with_genres") withGenres: String? = null,
        @Query("primary_release_year") primaryReleaseYear: Int? = null,
        @Query("primary_release_date.gte") releaseDateGte: String? = null,
        @Query("primary_release_date.lte") releaseDateLte: String? = null,
        @Query("vote_count.gte") voteCountGte: Int? = null,
        @Query("with_people") withPeople: String? = null,
        @Query("include_adult") includeAdult: Boolean = false,
        @Query("page") page: Int = 1,
        @Query("api_key") apiKey: String? = null,
        @Header("Authorization") authHeader: String? = null
    ): TmdbSearchResponseDto

    @GET("discover/tv")
    suspend fun discoverTv(
        @Query("language") language: String = "it-IT",
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("with_genres") withGenres: String? = null,
        @Query("first_air_date_year") firstAirDateYear: Int? = null,
        @Query("first_air_date.gte") airDateGte: String? = null,
        @Query("first_air_date.lte") airDateLte: String? = null,
        @Query("vote_count.gte") voteCountGte: Int? = null,
        @Query("include_adult") includeAdult: Boolean = false,
        @Query("page") page: Int = 1,
        @Query("api_key") apiKey: String? = null,
        @Header("Authorization") authHeader: String? = null
    ): TmdbSearchResponseDto

    @GET("search/person")
    suspend fun searchPerson(
        @Query("query") query: String,
        @Query("language") language: String = "it-IT",
        @Query("include_adult") includeAdult: Boolean = false,
        @Query("page") page: Int = 1,
        @Query("api_key") apiKey: String? = null,
        @Header("Authorization") authHeader: String? = null
    ): TmdbPersonSearchResponseDto

    @GET("person/popular")
    suspend fun getPopularPeople(
        @Query("language") language: String = "it-IT",
        @Query("page") page: Int = 1,
        @Query("api_key") apiKey: String? = null,
        @Header("Authorization") authHeader: String? = null
    ): TmdbPersonSearchResponseDto

    @GET("genre/movie/list")
    suspend fun getMovieGenres(
        @Query("language") language: String = "it-IT",
        @Query("api_key") apiKey: String? = null,
        @Header("Authorization") authHeader: String? = null
    ): TmdbGenresResponseDto

    @GET("genre/tv/list")
    suspend fun getTvGenres(
        @Query("language") language: String = "it-IT",
        @Query("api_key") apiKey: String? = null,
        @Header("Authorization") authHeader: String? = null
    ): TmdbGenresResponseDto

    companion object {
        const val BASE_URL = "https://api.themoviedb.org/3/"
        const val IMAGE_BASE_URL = "https://image.tmdb.org/t/p/"
        const val MOVIE_APPEND_FIELDS = "credits,images,videos,similar,release_dates,watch/providers"
        const val TV_APPEND_FIELDS = "credits,images,videos,similar,content_ratings,watch/providers"
    }
}
