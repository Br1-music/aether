package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.RecordedProgramEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordingDao {
    @Query(
        """
        SELECT * FROM recorded_programs
        WHERE viewerProfileId = :viewerProfileId
        ORDER BY startedAtMs DESC
        """
    )
    fun observeRecordingsForViewer(viewerProfileId: String): Flow<List<RecordedProgramEntity>>

    @Query("SELECT * FROM recorded_programs ORDER BY startedAtMs DESC")
    fun observeAllRecordings(): Flow<List<RecordedProgramEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: RecordedProgramEntity): Long

    @Query("DELETE FROM recorded_programs WHERE id = :recordingId")
    suspend fun deleteById(recordingId: Long)

    @Query("SELECT * FROM recorded_programs WHERE id = :recordingId LIMIT 1")
    suspend fun getById(recordingId: Long): RecordedProgramEntity?
}
