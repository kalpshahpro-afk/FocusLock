package com.example.ui.onboarding

import android.content.Context

/**
 * Tiny SharedPreferences wrapper for first-launch state. Deliberately not Room: this flag
 * must be readable synchronously before any database or ViewModel work happens.
 */
class OnboardingPreferences(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var hasCompletedOnboarding: Boolean
        get() = prefs.getBoolean(KEY_HAS_COMPLETED_ONBOARDING, false)
        set(value) {
            prefs.edit().putBoolean(KEY_HAS_COMPLETED_ONBOARDING, value).apply()
        }

    companion object {
        private const val PREFS_NAME = "focuslock_prefs"
        const val KEY_HAS_COMPLETED_ONBOARDING = "has_completed_onboarding"
    }
}
