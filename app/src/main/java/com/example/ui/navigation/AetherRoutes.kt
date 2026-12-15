package com.example.ui.navigation

import android.net.Uri

object AetherRoutes {
    const val ROUTE_INTRO = "intro"
    const val ROUTE_WHO_IS_WATCHING = "who_is_watching"
    const val ROUTE_PROFILES = "profiles"
    const val ROUTE_HOME = "home"
    const val ROUTE_VOD_DETAIL = "vod_detail/{streamId}"
    const val ROUTE_SERIES_DETAIL = "series_detail/{seriesId}"
    const val ROUTE_PLAYER = "player"
    const val ROUTE_SETTINGS = "settings"

    fun vodDetail(streamId: String): String = "vod_detail/${Uri.encode(streamId)}"
    fun seriesDetail(seriesId: String): String = "series_detail/${Uri.encode(seriesId)}"
}

