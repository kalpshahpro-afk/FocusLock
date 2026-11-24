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
        AppBlockRuleEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class FocusDatabase : RoomDatabase() {

    abstract fun subjectTagDao(): SubjectTagDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun scheduleBlockDao(): ScheduleBlockDao
    abstract fun userSettingsDao(): UserSettingsDao
    abstract fun appBlockRuleDao(): AppBlockRuleDao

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

        @Volatile
        private var INSTANCE: FocusDatabase? = null

        fun getInstance(context: Context): FocusDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FocusDatabase::class.java,
                    "focuslock_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
