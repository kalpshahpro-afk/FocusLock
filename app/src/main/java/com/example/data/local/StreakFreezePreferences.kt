package com.example.data.local

import android.content.Context
import android.content.SharedPreferences

/**
 * Tiny SharedPreferences store for Streak Freeze state, so no Room schema change is needed.
 *
 * Besides the two values the feature is built around (available [tokens], 0..[MAX_TOKENS], and the
 * [lastEvaluatedDayKey] calendar day), it keeps which missed days were already frozen and the last
 * rewarded streak milestone. Those two make the rules idempotent: re-evaluating the same day never
 * spends or awards a second token.
 *
 * Day keys are `year * 1000 + dayOfYear` in the device's local time zone (see [FocusDayKeys]).
 */
class StreakFreezePreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Streak Freeze tokens currently available, always within 0..[MAX_TOKENS]. */
    var tokens: Int
        get() = prefs.getInt(KEY_TOKENS, 0).coerceIn(0, MAX_TOKENS)
        set(value) {
            prefs.edit().putInt(KEY_TOKENS, value.coerceIn(0, MAX_TOKENS)).apply()
        }

    /** Local calendar day of the last evaluation, or 0 if streak rules have never run. */
    var lastEvaluatedDayKey: Int
        get() = prefs.getInt(KEY_LAST_EVALUATED_DAY, 0)
        set(value) {
            prefs.edit().putInt(KEY_LAST_EVALUATED_DAY, value).apply()
        }

    fun load(): StreakFreezeState = StreakFreezeState(
        tokens = tokens,
        frozenDays = parseDays(prefs.getString(KEY_FROZEN_DAYS, null)),
        lastEvaluatedDayKey = lastEvaluatedDayKey,
        lastAwardedMilestone = prefs.getInt(KEY_LAST_AWARDED_MILESTONE, 0)
    )

    /** Writes the whole state in one atomic edit. */
    fun save(state: StreakFreezeState) {
        prefs.edit()
            .putInt(KEY_TOKENS, state.tokens.coerceIn(0, MAX_TOKENS))
            .putInt(KEY_LAST_EVALUATED_DAY, state.lastEvaluatedDayKey)
            .putInt(KEY_LAST_AWARDED_MILESTONE, state.lastAwardedMilestone)
            .putString(KEY_FROZEN_DAYS, state.frozenDays.sorted().joinToString(","))
            .apply()
    }

    private fun parseDays(raw: String?): Set<Int> =
        raw.orEmpty()
            .split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()

    companion object {
        const val MAX_TOKENS = StreakFreezeEngine.MAX_TOKENS

        private const val PREFS_NAME = "focuslock_streak_freeze"
        private const val KEY_TOKENS = "tokens"
        private const val KEY_LAST_EVALUATED_DAY = "last_evaluated_day_key"
        private const val KEY_LAST_AWARDED_MILESTONE = "last_awarded_milestone"
        private const val KEY_FROZEN_DAYS = "frozen_day_keys"
    }
}
