package com.example.domain.model

data class RecordedProgram(
    val id: Long = 0L,
    val profileId: Long,
    val viewerProfileId: String = ViewerProfile.DEFAULT_PROFILE_ID,
    val channelStreamId: String,
    val channelName: String,
    val channelLogoUrl: String = "",
    val programTitle: String,
    val programDescription: String = "",
    val categoryName: String = "",
    val filePath: String,
    val startedAtMs: Long,
    val durationMs: Long,
    val fileSizeBytes: Long
)
