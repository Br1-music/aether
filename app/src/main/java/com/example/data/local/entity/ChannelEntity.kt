package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.Channel

@Entity(
    tableName = "channels",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("profileId"),
        Index(value = ["profileId", "streamId"], unique = true),
        Index(value = ["profileId", "categoryName"]),
        Index(value = ["profileId", "isFavorite"])
    ]
)
data class ChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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
) {
    fun toDomain(): Channel = Channel(
        id = id,
        profileId = profileId,
        streamId = streamId,
        name = name,
        streamUrl = streamUrl,
        logoUrl = logoUrl,
        categoryId = categoryId,
        categoryName = categoryName,
        epgChannelId = epgChannelId,
        customUserAgent = customUserAgent,
        customReferer = customReferer,
        catchupDays = catchupDays,
        channelNumber = channelNumber,
        isFavorite = isFavorite,
        isLocked = isLocked
    )

    companion object {
        fun fromDomain(channel: Channel): ChannelEntity = ChannelEntity(
            id = channel.id,
            profileId = channel.profileId,
            streamId = channel.streamId,
            name = channel.name,
            streamUrl = channel.streamUrl,
            logoUrl = channel.logoUrl,
            categoryId = channel.categoryId,
            categoryName = channel.categoryName,
            epgChannelId = channel.epgChannelId,
            customUserAgent = channel.customUserAgent,
            customReferer = channel.customReferer,
            catchupDays = channel.catchupDays,
            channelNumber = channel.channelNumber,
            isFavorite = channel.isFavorite,
            isLocked = channel.isLocked
        )
    }
}
