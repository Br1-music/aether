package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.local.entity.ChannelEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ChannelDao {
    @Query("SELECT * FROM channels WHERE profileId = :profileId ORDER BY channelNumber ASC, name ASC")
    fun observeChannels(profileId: Long): Flow<List<ChannelEntity>>

    @Query(
        """
        SELECT * FROM channels
        WHERE profileId = :profileId
          AND (:category = 'Tutti' OR categoryName = :category)
          AND (:favoritesOnly = 0 OR isFavorite = 1)
          AND (:query = '' OR name LIKE '%' || :query || '%' OR categoryName LIKE '%' || :query || '%')
        ORDER BY channelNumber ASC, name ASC
        LIMIT :limit
        """
    )
    fun observeChannelsPaged(
        profileId: Long,
        category: String,
        favoritesOnly: Boolean,
        query: String,
        limit: Int
    ): Flow<List<ChannelEntity>>

    @Query(
        """
        SELECT COUNT(*) FROM channels
        WHERE profileId = :profileId
          AND (:category = 'Tutti' OR categoryName = :category)
          AND (:favoritesOnly = 0 OR isFavorite = 1)
          AND (:query = '' OR name LIKE '%' || :query || '%' OR categoryName LIKE '%' || :query || '%')
        """
    )
    fun observeChannelsCount(
        profileId: Long,
        category: String,
        favoritesOnly: Boolean,
        query: String
    ): Flow<Int>

    @Query(
        """
        SELECT categoryName
        FROM channels
        WHERE profileId = :profileId
        GROUP BY categoryName
        ORDER BY MIN(id) ASC
        """
    )
    fun observeCategories(profileId: Long): Flow<List<String>>

    @Query(
        """
        SELECT categoryName, COUNT(*) AS itemCount
        FROM channels
        WHERE profileId = :profileId
        GROUP BY categoryName
        ORDER BY MIN(id) ASC
        """
    )
    fun observeCategoryCounts(profileId: Long): Flow<List<CategoryCount>>

    @Query("SELECT * FROM channels WHERE profileId = :profileId AND isFavorite = 1 ORDER BY channelNumber ASC, name ASC")
    fun observeFavoriteChannels(profileId: Long): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE profileId = :profileId AND streamId IN (:streamIds) ORDER BY channelNumber ASC, name ASC LIMIT :limit")
    fun observeChannelsByStreamIds(profileId: Long, streamIds: List<String>, limit: Int = 500): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE profileId = :profileId AND streamId = :streamId LIMIT 1")
    suspend fun getChannel(profileId: Long, streamId: String): ChannelEntity?

    @Query("SELECT streamId FROM channels WHERE profileId = :profileId AND isFavorite = 1")
    suspend fun getFavoriteStreamIds(profileId: Long): List<String>

    @Query("SELECT streamId FROM channels WHERE profileId = :profileId AND isLocked = 1")
    suspend fun getLockedStreamIds(profileId: Long): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannels(channels: List<ChannelEntity>)

    @Query("DELETE FROM channels WHERE profileId = :profileId")
    suspend fun deleteByProfile(profileId: Long)

    @Query("UPDATE channels SET isFavorite = :isFavorite WHERE id = :channelId")
    suspend fun setFavorite(channelId: Long, isFavorite: Boolean)

    @Query("UPDATE channels SET isLocked = :isLocked WHERE id = :channelId")
    suspend fun setLocked(channelId: Long, isLocked: Boolean)

    @Transaction
    suspend fun replaceChannelsForProfile(profileId: Long, channels: List<ChannelEntity>) {
        val favs = getFavoriteStreamIds(profileId).toHashSet()
        val locked = getLockedStreamIds(profileId).toHashSet()
        deleteByProfile(profileId)
        val merged = channels.map { ch ->
            ch.copy(
                isFavorite = ch.streamId in favs || ch.isFavorite,
                isLocked = ch.streamId in locked || ch.isLocked
            )
        }
        merged.chunked(500).forEach { insertChannels(it) }
    }
}
