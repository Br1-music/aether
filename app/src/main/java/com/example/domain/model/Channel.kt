package com.example.domain.model

data class Channel(
    val id: Long = 0,
    val profileId: Long,
    val streamId: String,
    val name: String,
    val streamUrl: String,
    val logoUrl: String = "",
    val categoryId: String = "",
    val categoryName: String = "Generale",
    val epgChannelId: String = "",
    val customUserAgent: String = "",
    val customReferer: String = "",
    val catchupDays: Int = 0,
    val channelNumber: Int = 0,
    val isFavorite: Boolean = false,
    val isLocked: Boolean = false
)
