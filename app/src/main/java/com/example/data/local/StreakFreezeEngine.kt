package com.example.data.local

import java.util.Calendar

/**
 * Local calendar-day keys (`year * 1000 + dayOfYear`). Same format `FocusRepository` has always
 * used for grouping sessions by day, so keys from both places are interchangeable.
 */
object FocusDayKeys {
    fun of(epochMillis: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        return keyOf(cal)
    }

    /** [dayKey] moved by [deltaDays] calendar days (negative = earlier). */
    fun shift(dayKey: Int, deltaDays: Int): Int {
        val cal = calendarAtNoon(dayKey)
        cal.add(Calendar.DAY_OF_YEAR, deltaDays)
        return keyOf(cal)
    }

    internal fun keyOf(cal: Calendar): Int =
        cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)

    /** Noon avoids DST edge cases when stepping day by day. */
    internal fun calendarAtNoon(dayKey: Int): Calendar =
        Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, dayKey / 1000)
            set(Calendar.DAY_OF_YEAR, dayKey % 1000)
            set(Calendar.HOUR_OF_DAY, 12)
        }
}

/** Everything the Streak Freeze rules need to remember between evaluations. */
data class StreakFreezeState(
    val tokens: Int = 0,
    /** Missed days a token was spent on; they bridge the streak without adding to it. */
    val frozenDays: Set<Int> = emptySet(),
    /** Day key of the last evaluation, or 0 if the rules have never run. */
    val lastEvaluatedDayKey: Int = 0,
    /** Highest streak milestone (multiple of 3) that has already been rewarded. */
    val lastAwardedMilestone: Int = 0
)

data class StreakFreezeResult(
    val state: StreakFreezeState,
    /** Current streak, with frozen days bridged. */
    val streakDays: Int,
    /** True when this evaluation spent a token to save the streak. */
    val consumedToken: Boolean,
    /** True when this evaluation granted a new token. */
    val awardedToken: Boolean
)

/**
 * Pure Streak Freeze rules (no Android dependencies, so they are trivial to unit test).
 *
 * - A token is earned at every 3rd consecutive streak day (3, 6, 9, ...), capped at [MAX_TOKENS].
 * - If exactly one calendar day was missed (yesterday) after an active day, and a token is
 *   available, the token is spent and yesterday is recorded as frozen so the streak survives.
 * - Two or more missed days in a row still reset the streak; a freeze covers a single day only.
 */
object StreakFreezeEngine {
    const val MAX_TOKENS = 2
    const val MILESTONE_INTERVAL = 3

    fun evaluate(activeDays: Set<Int>, state: StreakFreezeState, todayKey: Int): StreakFreezeResult {
        var tokens = state.tokens.coerceIn(0, MAX_TOKENS)
        var frozen = state.frozenDays
        var consumed = false

        val yesterday = FocusDayKeys.shift(todayKey, -1)
        val dayBefore = FocusDayKeys.shift(todayKey, -2)
        val missedExactlyOneDay = yesterday !in activeDays &&
            yesterday !in frozen &&
            dayBefore in activeDays
        if (tokens > 0 && missedExactlyOneDay) {
            tokens -= 1
            frozen = frozen + yesterday
            consumed = true
        }

        val streak = calculateStreak(activeDays, frozen, todayKey)

        val milestone = (streak / MILESTONE_INTERVAL) * MILESTONE_INTERVAL
        var lastAwarded = state.lastAwardedMilestone
        var awarded = false
        when {
            // First run: don't hand out retroactive rewards for a streak that already exists.
            state.lastEvaluatedDayKey == 0 -> lastAwarded = milestone
            // Streak was lost: the next streak can earn milestones again.
            milestone < lastAwarded -> lastAwarded = milestone
            milestone > lastAwarded -> {
                val before = tokens
                tokens = (tokens + (milestone - lastAwarded) / MILESTONE_INTERVAL).coerceAtMost(MAX_TOKENS)
                awarded = tokens > before
                lastAwarded = milestone
            }
        }

        return StreakFreezeResult(
            state = StreakFreezeState(
                tokens = tokens,
                frozenDays = frozen,
                lastEvaluatedDayKey = todayKey,
                lastAwardedMilestone = lastAwarded
            ),
            streakDays = streak,
            consumedToken = consumed,
            awardedToken = awarded
        )
    }

    /**
     * Consecutive-day streak ending today (or yesterday, if today has no session yet).
     * Days in [frozenDays] keep the chain alive but are not counted.
     */
    fun calculateStreak(activeDays: Set<Int>, frozenDays: Set<Int>, todayKey: Int): Int {
        if (activeDays.isEmpty()) return 0

        val cursor = FocusDayKeys.calendarAtNoon(todayKey)
        if (todayKey !in activeDays) {
            cursor.add(Calendar.DAY_OF_YEAR, -1)
            val yesterdayKey = FocusDayKeys.keyOf(cursor)
            if (yesterdayKey !in activeDays && yesterdayKey !in frozenDays) return 0
        }

        var streak = 0
        while (true) {
            val key = FocusDayKeys.keyOf(cursor)
            when {
                key in activeDays -> streak++
                key in frozenDays -> Unit
                else -> break
            }
            cursor.add(Calendar.DAY_OF_YEAR, -1)
        }
        return streak
    }
}
