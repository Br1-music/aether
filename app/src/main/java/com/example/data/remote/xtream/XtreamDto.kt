package com.example.data.remote.xtream

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class XtreamAuthResponse(
    @Json(name = "user_info") val userInfo: XtreamUserInfo? = null,
    @Json(name = "server_info") val serverInfo: XtreamServerInfo? = null
)

@JsonClass(generateAdapter = true)
data class XtreamUserInfo(
    @Json(name = "username") val username: String = "",
    @Json(name = "status") val status: String = "",
    @Json(name = "exp_date") val expDate: String? = null,
    @Json(name = "is_trial") val isTrial: String? = null,
    @Json(name = "active_cons") val activeCons: String? = null,
    @Json(name = "max_connections") val maxConnections: String? = null,
    @Json(name = "allowed_output_formats") val allowedOutputFormats: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class XtreamServerInfo(
    @Json(name = "url") val url: String = "",
    @Json(name = "port") val port: String = "",
    @Json(name = "https_port") val httpsPort: String = "",
    @Json(name = "server_protocol") val serverProtocol: String = "http",
    @Json(name = "timezone") val timezone: String = ""
)

@JsonClass(generateAdapter = true)
data class XtreamCategoryDto(
    @Json(name = "category_id") val categoryId: String = "",
    @Json(name = "category_name") val categoryName: String = "",
    @Json(name = "parent_id") val parentId: Int? = null
)

@JsonClass(generateAdapter = true)
data class XtreamLiveStreamDto(
    @Json(name = "num") val num: Int? = null,
    @Json(name = "name") val name: String = "",
    @Json(name = "stream_type") val streamType: String = "live",
    @Json(name = "stream_id") val streamId: Long = 0L,
    @Json(name = "stream_icon") val streamIcon: String = "",
    @Json(name = "epg_channel_id") val epgChannelId: String = "",
    @Json(name = "category_id") val categoryId: String = "",
    @Json(name = "tv_archive") val tvArchive: Int? = 0,
    @Json(name = "tv_archive_duration") val tvArchiveDuration: Int? = 0
)

@JsonClass(generateAdapter = true)
data class XtreamVodStreamDto(
    @Json(name = "num") val num: Int? = null,
    @Json(name = "name") val name: String = "",
    @Json(name = "stream_id") val streamId: Long = 0L,
    @Json(name = "stream_icon") val streamIcon: String = "",
    @Json(name = "rating") val rating: String = "",
    @Json(name = "rating_5based") val rating5Based: Double? = null,
    @Json(name = "category_id") val categoryId: String = "",
    @Json(name = "container_extension") val containerExtension: String = "mp4",
    @Json(name = "tmdb") val tmdb: String = "",
    @Json(name = "tmdb_id") val tmdbId: String = "",
    @Json(name = "added") val added: String = ""
)

@JsonClass(generateAdapter = true)
data class XtreamVodInfoResponse(
    @Json(name = "info") val info: XtreamVodInfoDetail? = null,
    @Json(name = "movie_data") val movieData: XtreamVodMovieData? = null
)

@JsonClass(generateAdapter = true)
data class XtreamVodInfoDetail(
    @Json(name = "movie_image") val movieImage: String = "",
    @Json(name = "backdrop_path") val backdropPath: List<String> = emptyList(),
    @Json(name = "plot") val plot: String = "",
    @Json(name = "cast") val cast: String = "",
    @Json(name = "director") val director: String = "",
    @Json(name = "genre") val genre: String = "",
    @Json(name = "releasedate") val releaseDate: String = "",
    @Json(name = "duration_secs") val durationSecs: Int? = null,
    @Json(name = "rating") val rating: String = "",
    @Json(name = "youtube_trailer") val youtubeTrailer: String = "",
    @Json(name = "tmdb_id") val tmdbId: String = "",
    @Json(name = "tmdb") val tmdb: String = ""
)

@JsonClass(generateAdapter = true)
data class XtreamVodMovieData(
    @Json(name = "stream_id") val streamId: Long = 0L,
    @Json(name = "name") val name: String = "",
    @Json(name = "container_extension") val containerExtension: String = "mp4"
)

@JsonClass(generateAdapter = true)
data class XtreamSeriesDto(
    @Json(name = "num") val num: Int? = null,
    @Json(name = "name") val name: String = "",
    @Json(name = "series_id") val seriesId: Long = 0L,
    @Json(name = "cover") val cover: String = "",
    @Json(name = "plot") val plot: String = "",
    @Json(name = "cast") val cast: String = "",
    @Json(name = "director") val director: String = "",
    @Json(name = "genre") val genre: String = "",
    @Json(name = "releaseDate") val releaseDate: String = "",
    @Json(name = "rating") val rating: String = "",
    @Json(name = "backdrop_path") val backdropPath: List<String> = emptyList(),
    @Json(name = "youtube_trailer") val youtubeTrailer: String = "",
    @Json(name = "category_id") val categoryId: String = "",
    @Json(name = "tmdb") val tmdb: String = "",
    @Json(name = "tmdb_id") val tmdbId: String = "",
    @Json(name = "last_modified") val lastModified: String = ""
)

@JsonClass(generateAdapter = true)
data class XtreamSeriesInfoResponse(
    @Json(name = "info") val info: XtreamSeriesDto? = null,
    @Json(name = "episodes") val episodes: Map<String, List<XtreamEpisodeDto>>? = null
)

@JsonClass(generateAdapter = true)
data class XtreamEpisodeDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "episode_num") val episodeNum: Int = 0,
    @Json(name = "title") val title: String = "",
    @Json(name = "container_extension") val containerExtension: String = "mp4",
    @Json(name = "season") val season: Int = 1,
    @Json(name = "info") val info: XtreamEpisodeInfo? = null
)

@JsonClass(generateAdapter = true)
data class XtreamEpisodeInfo(
    @Json(name = "movie_image") val movieImage: String = "",
    @Json(name = "plot") val plot: String = "",
    @Json(name = "duration_secs") val durationSecs: Int? = null,
    @Json(name = "air_date") val airDate: String = "",
    @Json(name = "releasedate") val releaseDate: String = ""
)
