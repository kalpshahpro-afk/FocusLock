package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SubjectTagEntity::class,
        FocusSessionEntity::class,
        ScheduleBlockEntity::class,
        UserSettingsEntity::class,
        AppBlockRuleEntity::class,
        BlockedWebsiteEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class FocusDatabase : RoomDatabase() {

    abstract fun subjectTagDao(): SubjectTagDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun scheduleBlockDao(): ScheduleBlockDao
    abstract fun userSettingsDao(): UserSettingsDao
    abstract fun appBlockRuleDao(): AppBlockRuleDao
    abstract fun blockedWebsiteDao(): BlockedWebsiteDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `app_block_rules` (
                        `packageName` TEXT NOT NULL,
                        `appName` TEXT NOT NULL,
                        `blockDuringFocus` INTEGER NOT NULL DEFAULT 0,
                        `dailyLimitMinutes` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`packageName`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `user_settings` ADD COLUMN `blockInstagramReels` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `user_settings` ADD COLUMN `instagramReelsAlwaysActive` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `user_settings` ADD COLUMN `blockYoutubeShorts` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `user_settings` ADD COLUMN `youtubeShortsAlwaysActive` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `user_settings` ADD COLUMN `youtubeStudyMode` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `blocked_websites` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`domain` TEXT NOT NULL, " +
                        "`alwaysActive` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_blocked_websites_domain` " +
                        "ON `blocked_websites` (`domain`)"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `app_block_rules` ADD COLUMN `mindfulPause` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `user_settings` ADD COLUMN `whitelistModeEnabled` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `user_settings` ADD COLUMN `whitelistedPackages` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `user_settings` ADD COLUMN `windDownEnabled` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `user_settings` ADD COLUMN `windDownStartMinutes` INTEGER NOT NULL DEFAULT 1380")
                db.execSQL("ALTER TABLE `user_settings` ADD COLUMN `windDownEndMinutes` INTEGER NOT NULL DEFAULT 420")
            }
        }

        @Volatile
        private var INSTANCE: FocusDatabase? = null

        @Suppress("DEPRECATION") // no-arg downgrade fallback is deprecated in Room 2.7 but still supported
        fun getInstance(context: Context): FocusDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FocusDatabase::class.java,
                    "focuslock_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
