package com.example.data.remote.xtream

import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query
import retrofit2.http.Streaming
import retrofit2.http.Url

interface XtreamApiService {

    @GET
    suspend fun authenticate(
        @Url url: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Header("User-Agent") userAgent: String
    ): XtreamAuthResponse

    @GET
    suspend fun getLiveCategories(
        @Url url: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_live_categories",
        @Header("User-Agent") userAgent: String
    ): List<XtreamCategoryDto>

    @Streaming
    @GET
    suspend fun getLiveStreamsRaw(
        @Url url: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_live_streams",
        @Header("User-Agent") userAgent: String
    ): ResponseBody

    @GET
    suspend fun getVodCategories(
        @Url url: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_vod_categories",
        @Header("User-Agent") userAgent: String
    ): List<XtreamCategoryDto>

    @Streaming
    @GET
    suspend fun getVodStreamsRaw(
        @Url url: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_vod_streams",
        @Header("User-Agent") userAgent: String
    ): ResponseBody

    @GET
    suspend fun getVodInfo(
        @Url url: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_vod_info",
        @Query("vod_id") vodId: String,
        @Header("User-Agent") userAgent: String
    ): XtreamVodInfoResponse

    @GET
    suspend fun getSeriesCategories(
        @Url url: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_series_categories",
        @Header("User-Agent") userAgent: String
    ): List<XtreamCategoryDto>

    @Streaming
    @GET
    suspend fun getSeriesRaw(
        @Url url: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_series",
        @Header("User-Agent") userAgent: String
    ): ResponseBody

    @GET
    suspend fun getSeriesInfo(
        @Url url: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_series_info",
        @Query("series_id") seriesId: String,
        @Header("User-Agent") userAgent: String
    ): XtreamSeriesInfoResponse
}
