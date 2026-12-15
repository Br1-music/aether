package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tmdb_cache",
    indices = [
        Index(value = ["cachedAtMs"]),
        Index(value = ["mediaType", "tmdbId"])
    ]
)
data class TmdbCacheEntity(
    @PrimaryKey val cacheKey: String,
    val mediaType: String,
    val tmdbId: Int,
    val payloadJson: String,
    val cachedAtMs: Long
)
