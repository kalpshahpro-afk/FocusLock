package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "subject_tags",
    indices = [Index(value = ["name"], unique = true)]
)
data class SubjectTagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val colorHex: Long,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val tagName: String,
    val durationMinutes: Int,
    val durationSeconds: Int,
    val timestamp: Long,
    val mode: String,
    val completed: Boolean = true
)

@Entity(tableName = "schedule_blocks")
data class ScheduleBlockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val hour: Int,
    val minute: Int,
    val durationMinutes: Int,
    /**
     * Bitmask for days of week:
     * Bit 0 = Monday (1), Bit 1 = Tuesday (2), Bit 2 = Wednesday (4),
     * Bit 3 = Thursday (8), Bit 4 = Friday (16), Bit 5 = Saturday (32), Bit 6 = Sunday (64)
     */
    val daysOfWeekMask: Int,
    val tagName: String = "General",
    val isEnabled: Boolean = true
)

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val dailyGoalMinutes: Int = 120,
    val strictModeEnabled: Boolean = false,
    val pomodoroFocusMinutes: Int = 25,
    val pomodoroShortBreakMinutes: Int = 5,
    val pomodoroLongBreakMinutes: Int = 15,
    val customCountdownMinutes: Int = 45,
    val ambientVolume: Float = 0.6f,
    val blockInstagramReels: Boolean = false,
    val instagramReelsAlwaysActive: Boolean = false,
    val blockYoutubeShorts: Boolean = false,
    val youtubeShortsAlwaysActive: Boolean = false,
    val youtubeStudyMode: Boolean = false,
    // v5: Whitelist Mode + Wind Down
    val whitelistModeEnabled: Boolean = false,
    /** Comma-separated package names allowed while Whitelist Mode is on. */
    val whitelistedPackages: String = "",
    val windDownEnabled: Boolean = false,
    /** Minutes after local midnight; 1380 = 23:00. */
    val windDownStartMinutes: Int = 1380,
    /** Minutes after local midnight; 420 = 07:00. */
    val windDownEndMinutes: Int = 420
)

@Entity(tableName = "app_block_rules")
data class AppBlockRuleEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val blockDuringFocus: Boolean = false,
    val dailyLimitMinutes: Int = 0,
    /** v5: "Take a Breath" - show a 10-second breathing pause every time this app opens. */
    val mindfulPause: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "blocked_websites",
    indices = [Index(value = ["domain"], unique = true)]
)
data class BlockedWebsiteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val domain: String,
    val alwaysActive: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

enum class FocusTimerMode(val storageKey: String) {
    POMODORO("POMODORO"),
    CUSTOM("CUSTOM"),
    STOPWATCH("STOPWATCH");

    companion object {
        fun fromStorageKey(key: String): FocusTimerMode =
            entries.firstOrNull { it.storageKey == key } ?: POMODORO
    }
}

object DayOfWeekMask {
    const val MONDAY = 1 shl 0
    const val TUESDAY = 1 shl 1
    const val WEDNESDAY = 1 shl 2
    const val THURSDAY = 1 shl 3
    const val FRIDAY = 1 shl 4
    const val SATURDAY = 1 shl 5
    const val SUNDAY = 1 shl 6

    const val WEEKDAYS = MONDAY or TUESDAY or WEDNESDAY or THURSDAY or FRIDAY
    const val WEEKENDS = SATURDAY or SUNDAY
    const val EVERY_DAY = WEEKDAYS or WEEKENDS

    val orderedBits = listOf(
        MONDAY to "M",
        TUESDAY to "T",
        WEDNESDAY to "W",
        THURSDAY to "T",
        FRIDAY to "F",
        SATURDAY to "S",
        SUNDAY to "S"
    )

    val orderedShortNames = listOf(
        MONDAY to "Mon",
        TUESDAY to "Tue",
        WEDNESDAY to "Wed",
        THURSDAY to "Thu",
        FRIDAY to "Fri",
        SATURDAY to "Sat",
        SUNDAY to "Sun"
    )

    fun isDaySelected(mask: Int, bit: Int): Boolean = (mask and bit) != 0

    fun toggleDay(mask: Int, bit: Int): Int = mask xor bit

    fun formatSummary(mask: Int): String = when (mask) {
        EVERY_DAY -> "Every day"
        WEEKDAYS -> "Weekdays"
        WEEKENDS -> "Weekends"
        0 -> "One-time"
        else -> orderedShortNames
            .filter { (bit, _) -> isDaySelected(mask, bit) }
            .joinToString(", ") { it.second }
    }
}
