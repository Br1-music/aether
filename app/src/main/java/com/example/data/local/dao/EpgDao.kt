package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.local.entity.EpgProgramEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EpgDao {
    @Query(
        """
        SELECT * FROM epg_programs
        WHERE profileId = :profileId
          AND endTimeMs >= :fromTimeMs
          AND startTimeMs <= :toTimeMs
        ORDER BY startTimeMs ASC
        LIMIT 3500
        """
    )
    fun observeUpcomingPrograms(
        profileId: Long,
        fromTimeMs: Long,
        toTimeMs: Long
    ): Flow<List<EpgProgramEntity>>

    @Query("SELECT * FROM epg_programs WHERE profileId = :profileId AND channelEpgId = :epgChannelId AND endTimeMs >= :fromTimeMs ORDER BY startTimeMs ASC LIMIT 20")
    fun observeProgramsForChannel(profileId: Long, epgChannelId: String, fromTimeMs: Long): Flow<List<EpgProgramEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrograms(programs: List<EpgProgramEntity>)

    @Query("DELETE FROM epg_programs WHERE profileId = :profileId")
    suspend fun deleteByProfile(profileId: Long)

    @Query("DELETE FROM epg_programs WHERE profileId = :profileId AND endTimeMs < :olderThanMs")
    suspend fun pruneExpired(profileId: Long, olderThanMs: Long)

    @Transaction
    suspend fun replaceEpgForProfile(profileId: Long, programs: List<EpgProgramEntity>) {
        deleteByProfile(profileId)
        programs.chunked(500).forEach { insertPrograms(it) }
    }
}
