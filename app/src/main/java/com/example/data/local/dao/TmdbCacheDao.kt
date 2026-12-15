package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.TmdbCacheEntity

@Dao
interface TmdbCacheDao {

    @Query("SELECT * FROM tmdb_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getByKey(cacheKey: String): TmdbCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: TmdbCacheEntity)

    @Query("DELETE FROM tmdb_cache WHERE cachedAtMs < :cutoffMs")
    suspend fun deleteExpired(cutoffMs: Long)

    @Query("DELETE FROM tmdb_cache")
    suspend fun clearAll()

    @Query("SELECT * FROM tmdb_cache WHERE mediaType IN ('movie', 'tv') ORDER BY cachedAtMs DESC LIMIT :limit")
    suspend fun getRecentMediaDetails(limit: Int = 60): List<TmdbCacheEntity>

    @Query("SELECT COUNT(*) FROM tmdb_cache")
    suspend fun countEntries(): Int
}
