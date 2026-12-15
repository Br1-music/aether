package com.example.domain.model

enum class MediaContentType {
    LIVE,
    VOD,
    EPISODE
}

data class WatchHistoryItem(
    val id: Long = 0,
    val profileId: Long,
    val viewerProfileId: String = ViewerProfile.DEFAULT_PROFILE_ID,
    val contentType: MediaContentType,
    val contentId: String,
    val parentSeriesId: String = "",
    val title: String,
    val subtitle: String = "",
    val streamUrl: String,
    val posterUrl: String = "",
    val customUserAgent: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}
