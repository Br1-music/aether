package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.EpgProgram

@Entity(
    tableName = "epg_programs",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["profileId", "channelEpgId", "startTimeMs"]),
        Index(value = ["profileId", "endTimeMs"])
    ]
)
data class EpgProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val channelEpgId: String,
    val title: String,
    val description: String = "",
    val category: String = "",
    val startTimeMs: Long,
    val endTimeMs: Long
) {
    fun toDomain(): EpgProgram = EpgProgram(
        id = id,
        profileId = profileId,
        channelEpgId = channelEpgId,
        title = title,
        description = description,
        category = category,
        startTimeMs = startTimeMs,
        endTimeMs = endTimeMs
    )

    companion object {
        fun fromDomain(program: EpgProgram): EpgProgramEntity = EpgProgramEntity(
            id = program.id,
            profileId = program.profileId,
            channelEpgId = program.channelEpgId,
            title = program.title,
            description = program.description,
            category = program.category,
            startTimeMs = program.startTimeMs,
            endTimeMs = program.endTimeMs
        )
    }
}
