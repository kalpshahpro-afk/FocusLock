package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SubjectTagDao {
    @Query("SELECT * FROM subject_tags ORDER BY isDefault DESC, createdAt ASC")
    fun observeAllTags(): Flow<List<SubjectTagEntity>>

    @Query("SELECT COUNT(*) FROM subject_tags")
    suspend fun getTagCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: SubjectTagEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTags(tags: List<SubjectTagEntity>)

    @Query("DELETE FROM subject_tags WHERE id = :tagId AND isDefault = 0")
    suspend fun deleteCustomTag(tagId: Long)
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY timestamp DESC")
    fun observeAllSessions(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE timestamp >= :sinceMillis ORDER BY timestamp DESC")
    fun observeSessionsSince(sinceMillis: Long): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions ORDER BY timestamp DESC")
    suspend fun getAllSessionsOnce(): List<FocusSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: FocusSessionEntity): Long
}

@Dao
interface ScheduleBlockDao {
    @Query("SELECT * FROM schedule_blocks ORDER BY hour ASC, minute ASC")
    fun observeAllBlocks(): Flow<List<ScheduleBlockEntity>>

    @Query("SELECT * FROM schedule_blocks WHERE isEnabled = 1")
    suspend fun getEnabledBlocks(): List<ScheduleBlockEntity>

    @Query("SELECT * FROM schedule_blocks WHERE id = :id LIMIT 1")
    suspend fun getBlockById(id: Long): ScheduleBlockEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlock(block: ScheduleBlockEntity): Long

    @Update
    suspend fun updateBlock(block: ScheduleBlockEntity)

    @Query("UPDATE schedule_blocks SET isEnabled = :enabled WHERE id = :id")
    suspend fun setBlockEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM schedule_blocks WHERE id = :id")
    suspend fun deleteBlockById(id: Long)
}

@Dao
interface UserSettingsDao {
    @Query("SELECT * FROM user_settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettings(): UserSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDefaultSettings(settings: UserSettingsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: UserSettingsEntity)
}

@Dao
interface AppBlockRuleDao {
    @Query("SELECT * FROM app_block_rules ORDER BY appName ASC")
    fun observeAllRules(): Flow<List<AppBlockRuleEntity>>

    @Query("SELECT * FROM app_block_rules")
    suspend fun getAllRulesOnce(): List<AppBlockRuleEntity>

    @Query("SELECT * FROM app_block_rules WHERE packageName = :packageName LIMIT 1")
    suspend fun getRuleForPackage(packageName: String): AppBlockRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: AppBlockRuleEntity)

    @Query("DELETE FROM app_block_rules WHERE packageName = :packageName")
    suspend fun deleteRule(packageName: String)
}

@Dao
interface BlockedWebsiteDao {
    @Query("SELECT * FROM blocked_websites ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<BlockedWebsiteEntity>>

    /** Returns -1 when the domain already exists (unique index + IGNORE). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(website: BlockedWebsiteEntity): Long

    @Query("UPDATE blocked_websites SET alwaysActive = :alwaysActive WHERE id = :id")
    suspend fun setAlwaysActive(id: Long, alwaysActive: Boolean)

    @Query("DELETE FROM blocked_websites WHERE id = :id")
    suspend fun deleteById(id: Long)
}
