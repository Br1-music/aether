package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.ChannelDao
import com.example.data.local.dao.EpgDao
import com.example.data.local.dao.ProfileDao
import com.example.data.local.dao.RecordingDao
import com.example.data.local.dao.SeriesDao
import com.example.data.local.dao.TmdbCacheDao
import com.example.data.local.dao.VodDao
import com.example.data.local.dao.WatchHistoryDao
import com.example.data.local.dao.WatchlistDao
import com.example.data.local.entity.ChannelEntity
import com.example.data.local.entity.EpgProgramEntity
import com.example.data.local.entity.EpisodeEntity
import com.example.data.local.entity.ProfileEntity
import com.example.data.local.entity.RecordedProgramEntity
import com.example.data.local.entity.SeriesEntity
import com.example.data.local.entity.TmdbCacheEntity
import com.example.data.local.entity.VodEntity
import com.example.data.local.entity.WatchHistoryEntity
import com.example.data.local.entity.WatchlistEntity

@Database(
    entities = [
        ProfileEntity::class,
        ChannelEntity::class,
        VodEntity::class,
        SeriesEntity::class,
        EpisodeEntity::class,
        EpgProgramEntity::class,
        WatchHistoryEntity::class,
        TmdbCacheEntity::class,
        WatchlistEntity::class,
        RecordedProgramEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class AetherDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun channelDao(): ChannelDao
    abstract fun vodDao(): VodDao
    abstract fun seriesDao(): SeriesDao
    abstract fun epgDao(): EpgDao
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun tmdbCacheDao(): TmdbCacheDao
    abstract fun watchlistDao(): WatchlistDao
    abstract fun recordingDao(): RecordingDao

    companion object {
        @Volatile
        private var INSTANCE: AetherDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vod_movies ADD COLUMN tmdbId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tv_series ADD COLUMN tmdbId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE series_episodes ADD COLUMN airDate TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tmdb_cache` (
                        `cacheKey` TEXT NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `tmdbId` INTEGER NOT NULL,
                        `payloadJson` TEXT NOT NULL,
                        `cachedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`cacheKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tmdb_cache_cachedAtMs` ON `tmdb_cache` (`cachedAtMs`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tmdb_cache_mediaType_tmdbId` ON `tmdb_cache` (`mediaType`, `tmdbId`)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vod_movies ADD COLUMN addedAtSec INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tv_series ADD COLUMN addedAtSec INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tmdb_watchlist` (
                        `uniqueKey` TEXT NOT NULL,
                        `tmdbId` INTEGER NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `originalTitle` TEXT NOT NULL,
                        `overview` TEXT NOT NULL,
                        `posterUrl` TEXT NOT NULL,
                        `backdropUrl` TEXT NOT NULL,
                        `releaseYear` TEXT NOT NULL,
                        `voteAverage` REAL NOT NULL,
                        `addedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`uniqueKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tmdb_watchlist_addedAtMs` ON `tmdb_watchlist` (`addedAtMs`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tmdb_watchlist_mediaType` ON `tmdb_watchlist` (`mediaType`)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `watch_history_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `profileId` INTEGER NOT NULL,
                        `viewerProfileId` TEXT NOT NULL DEFAULT 'default',
                        `contentType` TEXT NOT NULL,
                        `contentId` TEXT NOT NULL,
                        `parentSeriesId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subtitle` TEXT NOT NULL,
                        `streamUrl` TEXT NOT NULL,
                        `posterUrl` TEXT NOT NULL,
                        `customUserAgent` TEXT NOT NULL,
                        `positionMs` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        FOREIGN KEY(`profileId`) REFERENCES `profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `watch_history_new` (
                        `id`, `profileId`, `viewerProfileId`, `contentType`, `contentId`,
                        `parentSeriesId`, `title`, `subtitle`, `streamUrl`, `posterUrl`,
                        `customUserAgent`, `positionMs`, `durationMs`, `updatedAtMs`
                    )
                    SELECT
                        `id`, `profileId`, 'default', `contentType`, `contentId`,
                        `parentSeriesId`, `title`, `subtitle`, `streamUrl`, `posterUrl`,
                        `customUserAgent`, `positionMs`, `durationMs`, `updatedAtMs`
                    FROM `watch_history`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `watch_history`")
                db.execSQL("ALTER TABLE `watch_history_new` RENAME TO `watch_history`")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_watch_history_profileId_viewerProfileId_contentType_contentId` ON `watch_history` (`profileId`, `viewerProfileId`, `contentType`, `contentId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_watch_history_profileId_viewerProfileId_updatedAtMs` ON `watch_history` (`profileId`, `viewerProfileId`, `updatedAtMs`)"
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_channels_profileId_isFavorite` ON `channels` (`profileId`, `isFavorite`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_vod_movies_profileId_isFavorite` ON `vod_movies` (`profileId`, `isFavorite`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_vod_movies_profileId_rating` ON `vod_movies` (`profileId`, `rating`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_vod_movies_profileId_addedAtSec` ON `vod_movies` (`profileId`, `addedAtSec`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tv_series_profileId_categoryName` ON `tv_series` (`profileId`, `categoryName`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tv_series_profileId_isFavorite` ON `tv_series` (`profileId`, `isFavorite`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tv_series_profileId_rating` ON `tv_series` (`profileId`, `rating`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tv_series_profileId_addedAtSec` ON `tv_series` (`profileId`, `addedAtSec`)")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recorded_programs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `profileId` INTEGER NOT NULL,
                        `viewerProfileId` TEXT NOT NULL,
                        `channelStreamId` TEXT NOT NULL,
                        `channelName` TEXT NOT NULL,
                        `channelLogoUrl` TEXT NOT NULL,
                        `programTitle` TEXT NOT NULL,
                        `programDescription` TEXT NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `filePath` TEXT NOT NULL,
                        `startedAtMs` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `fileSizeBytes` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_recorded_programs_profileId_viewerProfileId_startedAtMs` ON `recorded_programs` (`profileId`, `viewerProfileId`, `startedAtMs`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_recorded_programs_startedAtMs` ON `recorded_programs` (`startedAtMs`)"
                )
            }
        }

        fun getInstance(context: Context): AetherDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AetherDatabase::class.java,
                    "aether_iptv.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7
                    )
                    .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                    .fallbackToDestructiveMigration(true)
                    .fallbackToDestructiveMigrationOnDowngrade(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
