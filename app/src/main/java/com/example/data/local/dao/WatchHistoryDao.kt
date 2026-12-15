package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.WatchHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchHistoryDao {
    @Query("SELECT * FROM watch_history WHERE profileId = :profileId AND viewerProfileId = :viewerProfileId ORDER BY updatedAtMs DESC LIMIT 60")
    fun observeHistory(profileId: Long, viewerProfileId: String = "default"): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE profileId = :profileId AND viewerProfileId = :viewerProfileId AND contentType = :contentType AND contentId = :contentId LIMIT 1")
    suspend fun getHistoryItem(
        profileId: Long,
        contentType: String,
        contentId: String,
        viewerProfileId: String = "default"
    ): WatchHistoryEntity?

    @Query("SELECT * FROM watch_history WHERE profileId = :profileId AND viewerProfileId = :viewerProfileId AND contentType = :contentType AND contentId = :contentId LIMIT 1")
    fun observeHistoryItem(
        profileId: Long,
        contentType: String,
        contentId: String,
        viewerProfileId: String = "default"
    ): Flow<WatchHistoryEntity?>

    @Query("SELECT * FROM watch_history WHERE profileId = :profileId AND viewerProfileId = :viewerProfileId AND contentType = 'EPISODE' AND parentSeriesId = :parentSeriesId ORDER BY updatedAtMs DESC LIMIT 1")
    fun observeLatestEpisodeForSeries(
        profileId: Long,
        parentSeriesId: String,
        viewerProfileId: String = "default"
    ): Flow<WatchHistoryEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(item: WatchHistoryEntity)

    @Query("DELETE FROM watch_history WHERE id = :id")
    suspend fun deleteHistoryItem(id: Long)

    @Query("DELETE FROM watch_history WHERE profileId = :profileId AND viewerProfileId = :viewerProfileId AND contentType = :contentType AND contentId = :contentId")
    suspend fun deleteHistoryByContent(
        profileId: Long,
        contentType: String,
        contentId: String,
        viewerProfileId: String = "default"
    )

    @Query("DELETE FROM watch_history WHERE profileId = :profileId AND viewerProfileId = :viewerProfileId AND contentType = 'EPISODE' AND parentSeriesId = :parentSeriesId")
    suspend fun deleteHistoryForSeries(
        profileId: Long,
        parentSeriesId: String,
        viewerProfileId: String = "default"
    )

    @Query("DELETE FROM watch_history WHERE profileId = :profileId")
    suspend fun clearProfileHistory(profileId: Long)

    @Query("DELETE FROM watch_history WHERE viewerProfileId = :viewerProfileId")
    suspend fun clearViewerHistory(viewerProfileId: String)
}
