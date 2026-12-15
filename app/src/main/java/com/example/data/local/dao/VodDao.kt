package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.VodEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VodDao {
    @Query("SELECT * FROM vod_movies WHERE profileId = :profileId ORDER BY title ASC")
    fun observeMovies(profileId: Long): Flow<List<VodEntity>>

    @Query(
        """
        SELECT * FROM vod_movies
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
    fun observeMoviesPaged(
        profileId: Long,
        category: String,
        favoritesOnly: Boolean,
        query: String,
        sortOrder: String,
        minYear: Int,
        maxYear: Int,
        minRating: Double,
        limit: Int
    ): Flow<List<VodEntity>>

    @Query(
        """
        SELECT COUNT(*) FROM vod_movies
        WHERE profileId = :profileId
          AND (:category = 'Tutti' OR categoryName = :category)
          AND (:favoritesOnly = 0 OR isFavorite = 1)
          AND (:query = '' OR title LIKE '%' || :query || '%' OR genre LIKE '%' || :query || '%' OR releaseYear LIKE '%' || :query || '%' OR director LIKE '%' || :query || '%' OR `cast` LIKE '%' || :query || '%')
          AND (:minYear = 0 OR CAST(NULLIF(releaseYear, '') AS INTEGER) >= :minYear)
          AND (:maxYear = 9999 OR (CAST(NULLIF(releaseYear, '') AS INTEGER) > 0 AND CAST(NULLIF(releaseYear, '') AS INTEGER) <= :maxYear))
          AND (:minRating <= 0.0 OR rating >= :minRating)
        """
    )
    fun observeMoviesCount(
        profileId: Long,
        category: String,
        favoritesOnly: Boolean,
        query: String,
        minYear: Int,
        maxYear: Int,
        minRating: Double
    ): Flow<Int>

    @Query("SELECT * FROM vod_movies WHERE profileId = :profileId AND streamId = :streamId LIMIT 1")
    fun observeMovie(profileId: Long, streamId: String): Flow<VodEntity?>

    @Query("SELECT * FROM vod_movies WHERE profileId = :profileId AND streamId = :streamId LIMIT 1")
    suspend fun getMovie(profileId: Long, streamId: String): VodEntity?

    @Query("SELECT DISTINCT categoryName FROM vod_movies WHERE profileId = :profileId ORDER BY categoryName ASC")
    fun observeCategories(profileId: Long): Flow<List<String>>

    @Query(
        """
        SELECT categoryName, COUNT(*) AS itemCount
        FROM vod_movies
        WHERE profileId = :profileId
        GROUP BY categoryName
        ORDER BY categoryName ASC
        """
    )
    fun observeCategoryCounts(profileId: Long): Flow<List<CategoryCount>>

    @Query("SELECT * FROM vod_movies WHERE profileId = :profileId AND isFavorite = 1 ORDER BY LOWER(title) ASC")
    fun observeFavoriteMovies(profileId: Long): Flow<List<VodEntity>>

    @Query("SELECT * FROM vod_movies WHERE profileId = :profileId AND streamId IN (:streamIds) ORDER BY LOWER(title) ASC LIMIT :limit")
    fun observeMoviesByStreamIds(profileId: Long, streamIds: List<String>, limit: Int = 500): Flow<List<VodEntity>>

    @Query("SELECT streamId FROM vod_movies WHERE profileId = :profileId AND isFavorite = 1")
    suspend fun getFavoriteStreamIds(profileId: Long): List<String>

    @Query(
        """
        SELECT * FROM vod_movies
        WHERE profileId = :profileId
          AND (`cast` LIKE '%' || :actorName || '%' OR title LIKE '%' || :actorName || '%')
        ORDER BY title ASC
        LIMIT :limit
        """
    )
    suspend fun findByCastOrTitle(profileId: Long, actorName: String, limit: Int = 20): List<VodEntity>

    @Query("SELECT * FROM vod_movies WHERE profileId = :profileId AND tmdbId IN (:tmdbIds) LIMIT :limit")
    suspend fun findByTmdbIds(profileId: Long, tmdbIds: List<String>, limit: Int = 20): List<VodEntity>

    @Query("SELECT * FROM vod_movies WHERE profileId = :profileId AND title LIKE '%' || :titleFragment || '%' LIMIT :limit")
    suspend fun findByTitleFragment(profileId: Long, titleFragment: String, limit: Int = 10): List<VodEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovies(movies: List<VodEntity>)

    @Update
    suspend fun updateMovie(movie: VodEntity)

    @Query("UPDATE vod_movies SET isFavorite = :isFavorite WHERE id = :movieId")
    suspend fun setFavorite(movieId: Long, isFavorite: Boolean)

    @Query("DELETE FROM vod_movies WHERE profileId = :profileId")
    suspend fun deleteByProfile(profileId: Long)

    @Transaction
    suspend fun replaceMoviesForProfile(profileId: Long, movies: List<VodEntity>) {
        val favs = getFavoriteStreamIds(profileId).toHashSet()
        deleteByProfile(profileId)
        val merged = movies.map { m ->
            m.copy(isFavorite = m.streamId in favs || m.isFavorite)
        }
        merged.chunked(500).forEach { insertMovies(it) }
    }
}
