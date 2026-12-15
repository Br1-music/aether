package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.WatchlistEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchlistDao {
    @Query("SELECT * FROM tmdb_watchlist ORDER BY addedAtMs DESC")
    fun observeAll(): Flow<List<WatchlistEntity>>

    @Query("SELECT uniqueKey FROM tmdb_watchlist")
    fun observeKeys(): Flow<List<String>>

    @Query("SELECT * FROM tmdb_watchlist WHERE uniqueKey = :uniqueKey LIMIT 1")
    suspend fun getByKey(uniqueKey: String): WatchlistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WatchlistEntity)

    @Query("DELETE FROM tmdb_watchlist WHERE uniqueKey = :uniqueKey")
    suspend fun deleteByKey(uniqueKey: String)
}
