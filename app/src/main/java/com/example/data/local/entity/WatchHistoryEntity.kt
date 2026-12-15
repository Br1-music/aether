package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.MediaContentType
import com.example.domain.model.ViewerProfile
import com.example.domain.model.WatchHistoryItem

@Entity(
    tableName = "watch_history",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["profileId", "viewerProfileId", "contentType", "contentId"], unique = true),
        Index(value = ["profileId", "viewerProfileId", "updatedAtMs"])
    ]
)
data class WatchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val viewerProfileId: String = ViewerProfile.DEFAULT_PROFILE_ID,
    val contentType: String,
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
    fun toDomain(): WatchHistoryItem = WatchHistoryItem(
        id = id,
        profileId = profileId,
        viewerProfileId = viewerProfileId,
        contentType = runCatching { MediaContentType.valueOf(contentType) }.getOrDefault(MediaContentType.VOD),
        contentId = contentId,
        parentSeriesId = parentSeriesId,
        title = title,
        subtitle = subtitle,
        streamUrl = streamUrl,
        posterUrl = posterUrl,
        customUserAgent = customUserAgent,
        positionMs = positionMs,
        durationMs = durationMs,
        updatedAtMs = updatedAtMs
    )

    companion object {
        fun fromDomain(item: WatchHistoryItem): WatchHistoryEntity = WatchHistoryEntity(
            id = item.id,
            profileId = item.profileId,
            viewerProfileId = item.viewerProfileId,
            contentType = item.contentType.name,
            contentId = item.contentId,
            parentSeriesId = item.parentSeriesId,
            title = item.title,
            subtitle = item.subtitle,
            streamUrl = item.streamUrl,
            posterUrl = item.posterUrl,
            customUserAgent = item.customUserAgent,
            positionMs = item.positionMs,
            durationMs = item.durationMs,
            updatedAtMs = item.updatedAtMs
        )
    }
}
