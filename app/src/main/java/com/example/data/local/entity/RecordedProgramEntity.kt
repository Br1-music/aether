package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.RecordedProgram
import com.example.domain.model.ViewerProfile

@Entity(
    tableName = "recorded_programs",
    indices = [
        Index(value = ["profileId", "viewerProfileId", "startedAtMs"]),
        Index(value = ["startedAtMs"])
    ]
)
data class RecordedProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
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
) {
    fun toDomain(): RecordedProgram = RecordedProgram(
        id = id,
        profileId = profileId,
        viewerProfileId = viewerProfileId,
        channelStreamId = channelStreamId,
        channelName = channelName,
        channelLogoUrl = channelLogoUrl,
        programTitle = programTitle,
        programDescription = programDescription,
        categoryName = categoryName,
        filePath = filePath,
        startedAtMs = startedAtMs,
        durationMs = durationMs,
        fileSizeBytes = fileSizeBytes
    )

    companion object {
        fun fromDomain(item: RecordedProgram): RecordedProgramEntity = RecordedProgramEntity(
            id = item.id,
            profileId = item.profileId,
            viewerProfileId = item.viewerProfileId,
            channelStreamId = item.channelStreamId,
            channelName = item.channelName,
            channelLogoUrl = item.channelLogoUrl,
            programTitle = item.programTitle,
            programDescription = item.programDescription,
            categoryName = item.categoryName,
            filePath = item.filePath,
            startedAtMs = item.startedAtMs,
            durationMs = item.durationMs,
            fileSizeBytes = item.fileSizeBytes
        )
    }
}
