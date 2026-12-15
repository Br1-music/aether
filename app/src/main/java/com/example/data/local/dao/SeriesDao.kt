package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.EpisodeEntity
import com.example.data.local.entity.SeriesEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SeriesDao {
    @Query("SELECT * FROM tv_series WHERE profileId = :profileId ORDER BY title ASC")
    fun observeSeries(profileId: Long): Flow<List<SeriesEntity>>

    @Query(
        """
        SELECT * FROM tv_series
        WHERE profileId = :profileId
          AND (:category = 'Tutti' OR categoryName = :category)
          AND (:favoritesOnly = 0 OR isFavorite = 1)
          AND (:query = '' OR title LIKE '%' || :query || '%' OR genre LIKE '%' || :query || '%' OR releaseYear LIKE '%' || :query || '%' OR director LIKE '%' || :query || '%' OR `cast` LIKE '%' || :query || '%')
          AND (:minYear = 0 OR CAST(NULLIF(releaseYear, '') AS INTEGER) >= :minYear)
          AND (:maxYear = 9999 OR (CAST(NULLIF(releaseYear, '') AS INTEGER) > 0 AND CAST(NULLIF(releaseYear, '') AS INTEGER) <= :maxYear))
          AND (:minRating <= 0.0 OR rating >= :minRating)
        ORDER BY
          CASE WHEN :sortOrder = 'RECENTLY_ADDED' THEN addedAtSec END DESC,
          CASE WHEN :sortOrder = 'RECENTLY_ADDED' THEN id END DESC,
          CASE WHEN :sortOrder = 'RELEASE_YEAR_DESC' THEN CAST(NULLIF(releaseYear, '') AS INTEGER) END DESC,
          CASE WHEN :sortOrder = 'RELEASE_YEAR_ASC' THEN CASE WHEN CAST(NULLIF(releaseYear, '') AS INTEGER) > 0 THEN 0 ELSE 1 END END ASC,
          CASE WHEN :sortOrder = 'RELEASE_YEAR_ASC' THEN CAST(NULLIF(releaseYear, '') AS INTEGER) END ASC,
          CASE WHEN :sortOrder = 'RATING_DESC' THEN rating END DESC,
          CASE WHEN :sortOrder = 'TITLE_DESC' THEN LOWER(title) END DESC,
          LOWER(title) ASC
        LIMIT :limit
        """
    )
    fun observeSeriesPaged(
        profileId: Long,
        category: String,
        favoritesOnly: Boolean,
        query: String,
        sortOrder: String,
        minYear: Int,
        maxYear: Int,
        minRating: Double,
        limit: Int
    ): Flow<List<SeriesEntity>>

    @Query(
        """
        SELECT COUNT(*) FROM tv_series
        WHERE profileId = :profileId
          AND (:category = 'Tutti' OR categoryName = :category)
          AND (:favoritesOnly = 0 OR isFavorite = 1)
          AND (:query = '' OR title LIKE '%' || :query || '%' OR genre LIKE '%' || :query || '%' OR releaseYear LIKE '%' || :query || '%' OR director LIKE '%' || :query || '%' OR `cast` LIKE '%' || :query || '%')
          AND (:minYear = 0 OR CAST(NULLIF(releaseYear, '') AS INTEGER) >= :minYear)
          AND (:maxYear = 9999 OR (CAST(NULLIF(releaseYear, '') AS INTEGER) > 0 AND CAST(NULLIF(releaseYear, '') AS INTEGER) <= :maxYear))
          AND (:minRating <= 0.0 OR rating >= :minRating)
        """
    )
    fun observeSeriesCount(
        profileId: Long,
        category: String,
        favoritesOnly: Boolean,
        query: String,
        minYear: Int,
        maxYear: Int,
        minRating: Double
    ): Flow<Int>

    @Query("SELECT DISTINCT categoryName FROM tv_series WHERE profileId = :profileId ORDER BY categoryName ASC")
    fun observeCategories(profileId: Long): Flow<List<String>>

    @Query(
        """
        SELECT categoryName, COUNT(*) AS itemCount
        FROM tv_series
        WHERE profileId = :profileId
        GROUP BY categoryName
        ORDER BY categoryName ASC
        """
    )
    fun observeCategoryCounts(profileId: Long): Flow<List<CategoryCount>>

    @Query("SELECT * FROM tv_series WHERE profileId = :profileId AND isFavorite = 1 ORDER BY LOWER(title) ASC")
    fun observeFavoriteSeries(profileId: Long): Flow<List<SeriesEntity>>

    @Query("SELECT * FROM tv_series WHERE profileId = :profileId AND seriesId IN (:seriesIds) ORDER BY LOWER(title) ASC LIMIT :limit")
    fun observeSeriesByStreamIds(profileId: Long, seriesIds: List<String>, limit: Int = 500): Flow<List<SeriesEntity>>

    @Query("SELECT * FROM tv_series WHERE profileId = :profileId AND seriesId = :seriesId LIMIT 1")
    fun observeSeriesById(profileId: Long, seriesId: String): Flow<SeriesEntity?>

    @Query("SELECT * FROM tv_series WHERE profileId = :profileId AND seriesId = :seriesId LIMIT 1")
    suspend fun getSeriesById(profileId: Long, seriesId: String): SeriesEntity?

    @Query("SELECT * FROM series_episodes WHERE profileId = :profileId AND seriesId = :seriesId ORDER BY seasonNumber ASC, episodeNumber ASC")
    fun observeEpisodes(profileId: Long, seriesId: String): Flow<List<EpisodeEntity>>

    @Query("SELECT seriesId FROM series_episodes WHERE profileId = :profileId AND episodeId = :episodeId LIMIT 1")
    suspend fun findSeriesIdByEpisodeId(profileId: Long, episodeId: String): String?

    @Query("SELECT episodeId FROM series_episodes WHERE profileId = :profileId AND seriesId = :seriesId AND isWatched = 1")
    suspend fun getWatchedEpisodeIds(profileId: Long, seriesId: String): List<String>

    @Query("SELECT seriesId FROM tv_series WHERE profileId = :profileId AND isFavorite = 1")
    suspend fun getFavoriteSeriesIds(profileId: Long): List<String>

    @Query(
        """
        SELECT * FROM tv_series
        WHERE profileId = :profileId
          AND (`cast` LIKE '%' || :actorName || '%' OR title LIKE '%' || :actorName || '%')
        ORDER BY title ASC
        LIMIT :limit
        """
    )
    suspend fun findByCastOrTitle(profileId: Long, actorName: String, limit: Int = 20): List<SeriesEntity>

    @Query("SELECT * FROM tv_series WHERE profileId = :profileId AND tmdbId IN (:tmdbIds) LIMIT :limit")
    suspend fun findByTmdbIds(profileId: Long, tmdbIds: List<String>, limit: Int = 20): List<SeriesEntity>

    @Query("SELECT * FROM tv_series WHERE profileId = :profileId AND title LIKE '%' || :titleFragment || '%' LIMIT :limit")
    suspend fun findByTitleFragment(profileId: Long, titleFragment: String, limit: Int = 10): List<SeriesEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSeries(series: List<SeriesEntity>)

    @Update
    suspend fun updateSeries(series: SeriesEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpisodes(episodes: List<EpisodeEntity>)

    @Query("UPDATE tv_series SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: Long, isFavorite: Boolean)

    @Query("UPDATE series_episodes SET isWatched = :isWatched WHERE profileId = :profileId AND episodeId = :episodeId")
    suspend fun setEpisodeWatched(profileId: Long, episodeId: String, isWatched: Boolean)

    @Query("UPDATE series_episodes SET watchedPositionMs = :positionMs, isWatched = CASE WHEN :markWatched THEN 1 ELSE isWatched END WHERE profileId = :profileId AND episodeId = :episodeId")
    suspend fun updateEpisodeProgress(profileId: Long, episodeId: String, positionMs: Long, markWatched: Boolean)

    @Query("UPDATE series_episodes SET watchedPositionMs = 0, isWatched = 0 WHERE profileId = :profileId AND seriesId = :seriesId")
    suspend fun resetSeriesProgress(profileId: Long, seriesId: String)

    @Query("DELETE FROM tv_series WHERE profileId = :profileId")
    suspend fun deleteSeriesByProfile(profileId: Long)

    @Query("DELETE FROM series_episodes WHERE profileId = :profileId AND seriesId = :seriesId")
    suspend fun deleteEpisodesForSeries(profileId: Long, seriesId: String)

    @Transaction
    suspend fun replaceSeriesForProfile(profileId: Long, seriesList: List<SeriesEntity>) {
        val favs = getFavoriteSeriesIds(profileId).toHashSet()
        deleteSeriesByProfile(profileId)
        val merged = seriesList.map { s ->
            s.copy(isFavorite = s.seriesId in favs || s.isFavorite)
        }
        merged.chunked(500).forEach { insertSeries(it) }
    }

    @Transaction
    suspend fun replaceEpisodesForSeries(profileId: Long, seriesId: String, episodes: List<EpisodeEntity>) {
        val watched = getWatchedEpisodeIds(profileId, seriesId).toHashSet()
        deleteEpisodesForSeries(profileId, seriesId)
        val merged = episodes.map { ep ->
            ep.copy(isWatched = ep.episodeId in watched || ep.isWatched)
        }
        merged.chunked(500).forEach { insertEpisodes(it) }
    }
}
