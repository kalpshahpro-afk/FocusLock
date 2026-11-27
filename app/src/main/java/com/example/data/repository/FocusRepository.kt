package com.example.data.repository

import com.example.data.local.AppBlockRuleEntity
import com.example.data.local.BlockedWebsiteEntity
import com.example.data.local.FocusDatabase
import com.example.data.local.FocusDayKeys
import com.example.data.local.FocusSessionEntity
import com.example.data.local.FocusTimerMode
import com.example.data.local.ScheduleBlockEntity
import com.example.data.local.StreakFreezeEngine
import com.example.data.local.SubjectTagEntity
import com.example.data.local.UserSettingsEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class FocusStatsSummary(
    val streakDays: Int = 0,
    val todayFocusMinutes: Int = 0,
    val todaySessions: List<FocusSessionEntity> = emptyList(),
    /** Cumulative minutes across every logged session; drives the companion buddy's level. */
    val totalFocusMinutes: Int = 0
) {
    val buddy: BuddyProgress get() = BuddyProgress.forTotalMinutes(totalFocusMinutes)
}

/** Companion buddy evolution tiers, unlocked by total cumulative focus minutes. */
enum class BuddyLevel(val level: Int, val title: String, val minMinutes: Int) {
    SPARK(level = 1, title = "Spark", minMinutes = 0),
    LEARNER(level = 2, title = "Learner", minMinutes = 120),
    DEEP_WORKER(level = 3, title = "Deep Worker", minMinutes = 600),
    FOCUS_MASTER(level = 4, title = "Focus Master", minMinutes = 1800);

    val label: String get() = "Lv.$level $title"

    val next: BuddyLevel? get() = values().getOrNull(ordinal + 1)

    companion object {
        fun forTotalMinutes(totalMinutes: Int): BuddyLevel {
            val safe = totalMinutes.coerceAtLeast(0)
            return values().last { safe >= it.minMinutes }
        }
    }
}

/** The buddy's current level plus how far along the way to the next one it is. */
data class BuddyProgress(
    val totalMinutes: Int,
    val level: BuddyLevel,
    val nextLevel: BuddyLevel?
) {
    val isMaxLevel: Boolean get() = nextLevel == null

    val minutesToNext: Int
        get() = nextLevel?.let { (it.minMinutes - totalMinutes).coerceAtLeast(0) } ?: 0

    /** 0f..1f progress through the current tier; 1f once the top tier is reached. */
    val fractionToNext: Float
        get() = nextLevel?.let { next ->
            val span = (next.minMinutes - level.minMinutes).coerceAtLeast(1)
            ((totalMinutes - level.minMinutes).toFloat() / span).coerceIn(0f, 1f)
        } ?: 1f

    companion object {
        fun forTotalMinutes(totalMinutes: Int): BuddyProgress {
            val safe = totalMinutes.coerceAtLeast(0)
            val level = BuddyLevel.forTotalMinutes(safe)
            return BuddyProgress(totalMinutes = safe, level = level, nextLevel = level.next)
        }
    }
}

data class DailyFocusDayBucket(
    val dayKey: Int,
    val dayLabel: String,
    val dayStartMillis: Long,
    val focusMinutes: Int
)

class FocusRepository(database: FocusDatabase) {
    private val tagDao = database.subjectTagDao()
    private val sessionDao = database.focusSessionDao()
    private val scheduleDao = database.scheduleBlockDao()
    private val settingsDao = database.userSettingsDao()
    private val appBlockRuleDao = database.appBlockRuleDao()
    private val blockedWebsiteDao = database.blockedWebsiteDao()

    companion object {
        /** Whitelist (Allow-Only) Mode lets the user allow at most this many study apps. */
        const val MAX_WHITELISTED_PACKAGES = 5
    }

    val appBlockRules: Flow<List<AppBlockRuleEntity>> = appBlockRuleDao.observeAllRules()

    val blockedWebsites: Flow<List<BlockedWebsiteEntity>> = blockedWebsiteDao.observeAll()

    val subjectTags: Flow<List<SubjectTagEntity>> = tagDao.observeAllTags()

    val userSettings: Flow<UserSettingsEntity> = settingsDao.observeSettings()
        .map { it ?: UserSettingsEntity() }

    val scheduleBlocks: Flow<List<ScheduleBlockEntity>> = scheduleDao.observeAllBlocks()

    val focusStats: Flow<FocusStatsSummary> = sessionDao.observeAllSessions()
        .map { sessions -> computeFocusStats(sessions) }

    /**
     * Distinct local calendar days (see [FocusDayKeys]) that have at least one logged session.
     * Feeds the Streak Freeze rules, which live outside the database.
     */
    val activeFocusDays: Flow<Set<Int>> = sessionDao.observeAllSessions()
        .map { sessions ->
            sessions.filter { it.durationMinutes >= 1 }.map { toDayKey(it.timestamp) }.toSet()
        }
        .distinctUntilChanged()

    suspend fun ensureDefaultsInitialized() {
        settingsDao.insertDefaultSettings(UserSettingsEntity())
        if (tagDao.getTagCount() == 0) {
            val now = System.currentTimeMillis()
            val defaults = listOf(
                SubjectTagEntity(name = "Math", colorHex = 0xFF6366F1L, isDefault = true, createdAt = now),
                SubjectTagEntity(name = "Science", colorHex = 0xFF2DD4BFL, isDefault = true, createdAt = now + 1),
                SubjectTagEntity(name = "Coding", colorHex = 0xFF38BDF8L, isDefault = true, createdAt = now + 2),
                SubjectTagEntity(name = "Reading", colorHex = 0xFFF59E0BL, isDefault = true, createdAt = now + 3),
                SubjectTagEntity(name = "General", colorHex = 0xFFA78BFAL, isDefault = true, createdAt = now + 4)
            )
            tagDao.insertTags(defaults)
        }
    }

    suspend fun addCustomTag(name: String, colorHex: Long): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        val insertedId = tagDao.insertTag(
            SubjectTagEntity(
                name = trimmed,
                colorHex = colorHex,
                isDefault = false,
                createdAt = System.currentTimeMillis()
            )
        )
        return insertedId != -1L
    }

    suspend fun deleteCustomTag(tagId: Long) {
        tagDao.deleteCustomTag(tagId)
    }

    suspend fun logFocusSession(
        tagName: String,
        durationSeconds: Int,
        mode: FocusTimerMode,
        completed: Boolean
    ): FocusSessionEntity? {
        if (durationSeconds < 60) return null
        val durationMinutes = durationSeconds / 60
        val entity = FocusSessionEntity(
            tagName = tagName,
            durationMinutes = durationMinutes,
            durationSeconds = durationSeconds,
            timestamp = System.currentTimeMillis(),
            mode = mode.storageKey,
            completed = completed
        )
        val id = sessionDao.insertSession(entity)
        return entity.copy(id = id)
    }

    suspend fun updateDailyGoal(minutes: Int) {
        val current = settingsDao.getSettings() ?: UserSettingsEntity()
        settingsDao.upsertSettings(current.copy(dailyGoalMinutes = minutes.coerceIn(15, 720)))
    }

    suspend fun updateStrictMode(enabled: Boolean) {
        val current = settingsDao.getSettings() ?: UserSettingsEntity()
        settingsDao.upsertSettings(current.copy(strictModeEnabled = enabled))
    }

    suspend fun updateBlockInstagramReels(enabled: Boolean) {
        val current = settingsDao.getSettings() ?: UserSettingsEntity()
        settingsDao.upsertSettings(current.copy(blockInstagramReels = enabled))
    }

    suspend fun updateInstagramReelsAlwaysActive(alwaysActive: Boolean) {
        val current = settingsDao.getSettings() ?: UserSettingsEntity()
        settingsDao.upsertSettings(current.copy(instagramReelsAlwaysActive = alwaysActive))
    }

    suspend fun updateBlockYoutubeShorts(enabled: Boolean) {
        val current = settingsDao.getSettings() ?: UserSettingsEntity()
        settingsDao.upsertSettings(current.copy(blockYoutubeShorts = enabled))
    }

    suspend fun updateYoutubeShortsAlwaysActive(alwaysActive: Boolean) {
        val current = settingsDao.getSettings() ?: UserSettingsEntity()
        settingsDao.upsertSettings(current.copy(youtubeShortsAlwaysActive = alwaysActive))
    }

    suspend fun updateYoutubeStudyMode(enabled: Boolean) {
        val current = settingsDao.getSettings() ?: UserSettingsEntity()
        settingsDao.upsertSettings(current.copy(youtubeStudyMode = enabled))
    }

    suspend fun updateWhitelistModeEnabled(enabled: Boolean) {
        val current = settingsDao.getSettings() ?: UserSettingsEntity()
        settingsDao.upsertSettings(current.copy(whitelistModeEnabled = enabled))
    }

    /**
     * Saves the allowed study apps as a comma-separated list (trimmed, de-duplicated, capped at
     * [MAX_WHITELISTED_PACKAGES], order kept). Returns the list that was actually stored.
     */
    suspend fun updateWhitelistedPackages(packages: List<String>): List<String> {
        val cleaned = packages
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.contains(',') }
            .distinct()
            .take(MAX_WHITELISTED_PACKAGES)
        val current = settingsDao.getSettings() ?: UserSettingsEntity()
        settingsDao.upsertSettings(current.copy(whitelistedPackages = cleaned.joinToString(",")))
        return cleaned
    }

    suspend fun updateWindDownEnabled(enabled: Boolean) {
        val current = settingsDao.getSettings() ?: UserSettingsEntity()
        settingsDao.upsertSettings(current.copy(windDownEnabled = enabled))
    }

    /** Minutes after local midnight, clamped to 0..1439. Returns the stored value. */
    suspend fun updateWindDownStartMinutes(minutes: Int): Int {
        val clamped = minutes.coerceIn(0, 1439)
        val current = settingsDao.getSettings() ?: UserSettingsEntity()
        settingsDao.upsertSettings(current.copy(windDownStartMinutes = clamped))
        return clamped
    }

    /** Minutes after local midnight, clamped to 0..1439. Returns the stored value. */
    suspend fun updateWindDownEndMinutes(minutes: Int): Int {
        val clamped = minutes.coerceIn(0, 1439)
        val current = settingsDao.getSettings() ?: UserSettingsEntity()
        settingsDao.upsertSettings(current.copy(windDownEndMinutes = clamped))
        return clamped
    }

    /** Returns true if a new row was saved, false if the domain was already in the list. */
    suspend fun addBlockedWebsite(domain: String, alwaysActive: Boolean = false): Boolean {
        return blockedWebsiteDao.insert(
            BlockedWebsiteEntity(domain = domain, alwaysActive = alwaysActive)
        ) != -1L
    }

    suspend fun setBlockedWebsiteAlwaysActive(id: Long, alwaysActive: Boolean) {
        blockedWebsiteDao.setAlwaysActive(id, alwaysActive)
    }

    suspend fun removeBlockedWebsite(id: Long) {
        blockedWebsiteDao.deleteById(id)
    }

    suspend fun updatePomodoroConfig(focusMin: Int, shortBreakMin: Int, longBreakMin: Int) {
        val current = settingsDao.getSettings() ?: UserSettingsEntity()
        settingsDao.upsertSettings(
            current.copy(
                pomodoroFocusMinutes = focusMin.coerceIn(5, 90),
                pomodoroShortBreakMinutes = shortBreakMin.coerceIn(1, 30),
                pomodoroLongBreakMinutes = longBreakMin.coerceIn(5, 60)
            )
        )
    }

    suspend fun updateCustomCountdownMinutes(minutes: Int) {
        val current = settingsDao.getSettings() ?: UserSettingsEntity()
        settingsDao.upsertSettings(current.copy(customCountdownMinutes = minutes.coerceIn(10, 180)))
    }

    suspend fun updateAmbientVolume(volume: Float) {
        val current = settingsDao.getSettings() ?: UserSettingsEntity()
        settingsDao.upsertSettings(current.copy(ambientVolume = volume.coerceIn(0f, 1f)))
    }

    suspend fun saveScheduleBlock(block: ScheduleBlockEntity): Long {
        return scheduleDao.insertBlock(block)
    }

    suspend fun setScheduleBlockEnabled(id: Long, enabled: Boolean) {
        scheduleDao.setBlockEnabled(id, enabled)
    }

    suspend fun deleteScheduleBlock(id: Long) {
        scheduleDao.deleteBlockById(id)
    }

    suspend fun getScheduleBlockById(id: Long): ScheduleBlockEntity? = scheduleDao.getBlockById(id)

    suspend fun getEnabledScheduleBlocks(): List<ScheduleBlockEntity> = scheduleDao.getEnabledBlocks()

    suspend fun getVerifiedDailyAndWeeklyMinutes(nowMillis: Long = System.currentTimeMillis()): Pair<Int, Int> {
        val sessions = sessionDao.getAllSessionsOnce()
        val todayKey = com.example.data.remote.DateKeys.todayKey(nowMillis)
        val weekKey = com.example.data.remote.DateKeys.currentWeekKey(nowMillis)
        var daily = 0
        var weekly = 0
        sessions.forEach { session ->
            if (com.example.data.remote.DateKeys.todayKey(session.timestamp) == todayKey) {
                daily += session.durationMinutes
            }
            if (com.example.data.remote.DateKeys.currentWeekKey(session.timestamp) == weekKey) {
                weekly += session.durationMinutes
            }
        }
        return daily.coerceIn(0, 1440) to weekly.coerceIn(0, 10080)
    }

    suspend fun getAppBlockRule(packageName: String): AppBlockRuleEntity? =
        appBlockRuleDao.getRuleForPackage(packageName)

    suspend fun getAllAppBlockRulesOnce(): List<AppBlockRuleEntity> =
        appBlockRuleDao.getAllRulesOnce()

    suspend fun setBlockDuringFocus(packageName: String, appName: String, enabled: Boolean) {
        val existing = appBlockRuleDao.getRuleForPackage(packageName)
        saveOrDeleteRule(
            packageName = packageName,
            appName = appName,
            blockDuringFocus = enabled,
            dailyLimitMinutes = existing?.dailyLimitMinutes ?: 0,
            mindfulPause = existing?.mindfulPause ?: false
        )
    }

    suspend fun setDailyLimitMinutes(packageName: String, appName: String, limitMinutes: Int) {
        val clamped = limitMinutes.coerceIn(0, 720)
        val existing = appBlockRuleDao.getRuleForPackage(packageName)
        saveOrDeleteRule(
            packageName = packageName,
            appName = appName,
            blockDuringFocus = existing?.blockDuringFocus ?: false,
            dailyLimitMinutes = clamped,
            mindfulPause = existing?.mindfulPause ?: false
        )
    }

    suspend fun setMindfulPause(packageName: String, appName: String, enabled: Boolean) {
        val existing = appBlockRuleDao.getRuleForPackage(packageName)
        saveOrDeleteRule(
            packageName = packageName,
            appName = appName,
            blockDuringFocus = existing?.blockDuringFocus ?: false,
            dailyLimitMinutes = existing?.dailyLimitMinutes ?: 0,
            mindfulPause = enabled
        )
    }

    /** A rule row only exists while at least one of its three settings is active. */
    private suspend fun saveOrDeleteRule(
        packageName: String,
        appName: String,
        blockDuringFocus: Boolean,
        dailyLimitMinutes: Int,
        mindfulPause: Boolean
    ) {
        if (!blockDuringFocus && dailyLimitMinutes <= 0 && !mindfulPause) {
            appBlockRuleDao.deleteRule(packageName)
        } else {
            appBlockRuleDao.upsertRule(
                AppBlockRuleEntity(
                    packageName = packageName,
                    appName = appName,
                    blockDuringFocus = blockDuringFocus,
                    dailyLimitMinutes = dailyLimitMinutes,
                    mindfulPause = mindfulPause,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun observePast7DaysFocusMinutes(): Flow<List<DailyFocusDayBucket>> {
        return sessionDao.observeAllSessions().map { sessions ->
            val fmt = SimpleDateFormat("EEE", Locale.getDefault())
            val todayCal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val minutesByDay = sessions.groupBy { toDayKey(it.timestamp) }
                .mapValues { (_, list) -> list.sumOf { it.durationMinutes } }

            (6 downTo 0).map { daysAgo ->
                val dayCal = (todayCal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, -daysAgo)
                }
                val key = toDayKey(dayCal.timeInMillis)
                DailyFocusDayBucket(
                    dayKey = key,
                    dayLabel = fmt.format(dayCal.time),
                    dayStartMillis = dayCal.timeInMillis,
                    focusMinutes = minutesByDay[key] ?: 0
                )
            }
        }
    }

    private fun computeFocusStats(sessions: List<FocusSessionEntity>): FocusStatsSummary {
        if (sessions.isEmpty()) return FocusStatsSummary()

        val todayKey = toDayKey(System.currentTimeMillis())
        val todaySessions = sessions.filter { toDayKey(it.timestamp) == todayKey }
        val todayMinutes = todaySessions.sumOf { it.durationMinutes }

        // Distinct local calendar days with >= 1 logged focus session
        val activeDays = sessions
            .filter { it.durationMinutes >= 1 }
            .map { toDayKey(it.timestamp) }
            .toSet()

        val streakDays = calculateConsecutiveStreak(activeDays)

        // Total cumulative focus time decides which companion buddy tier is unlocked
        val totalMinutes = sessions.sumOf { it.durationMinutes }

        return FocusStatsSummary(
            streakDays = streakDays,
            todayFocusMinutes = todayMinutes,
            todaySessions = todaySessions,
            totalFocusMinutes = totalMinutes
        )
    }

    /** Raw streak from logged sessions only; Streak Freezes are layered on top in the ViewModel. */
    private fun calculateConsecutiveStreak(activeDays: Set<Int>): Int =
        StreakFreezeEngine.calculateStreak(
            activeDays = activeDays,
            frozenDays = emptySet(),
            todayKey = toDayKey(System.currentTimeMillis())
        )

    private fun toDayKey(epochMillis: Long): Int = FocusDayKeys.of(epochMillis)
}
