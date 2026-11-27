package com.example.blocker

import android.content.Context
import android.os.SystemClock
import com.example.FocusLockApplication
import com.example.data.local.FocusTimerMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

data class ActiveFocusRuntimeState(
    val isFocusSessionRunning: Boolean = false,
    val strictModeEnabled: Boolean = false,
    val subjectTag: String = "General",
    val mode: FocusTimerMode = FocusTimerMode.POMODORO,
    val remainingSeconds: Int = 0,
    val elapsedSeconds: Int = 0
)

/**
 * Short-form video blocking preferences mirrored from Room (UserSettingsEntity) so the
 * accessibility service can read them synchronously, the same way it reads strict mode.
 */
data class ShortFormBlockSettings(
    val blockInstagramReels: Boolean = false,
    val instagramReelsAlwaysActive: Boolean = false,
    val blockYoutubeShorts: Boolean = false,
    val youtubeShortsAlwaysActive: Boolean = false,
    val youtubeStudyMode: Boolean = false
) {
    fun reelsBlockingApplies(isFocusSessionRunning: Boolean): Boolean =
        blockInstagramReels && (instagramReelsAlwaysActive || isFocusSessionRunning)

    /** Study Mode only applies while a focus session is running. */
    fun studyModeApplies(isFocusSessionRunning: Boolean): Boolean =
        youtubeStudyMode && isFocusSessionRunning

    /** Study Mode forces Shorts blocking on even when the standalone Shorts toggle is off. */
    fun shortsBlockingApplies(isFocusSessionRunning: Boolean): Boolean =
        studyModeApplies(isFocusSessionRunning) ||
            (blockYoutubeShorts && (youtubeShortsAlwaysActive || isFocusSessionRunning))
}

/**
 * Whitelist Mode and Wind Down preferences mirrored from Room (UserSettingsEntity, v5) so the
 * accessibility service can read them synchronously.
 */
data class FocusModeSettings(
    val whitelistModeEnabled: Boolean = false,
    val whitelistedPackages: Set<String> = emptySet(),
    val windDownEnabled: Boolean = false,
    val windDownStartMinutes: Int = DEFAULT_WIND_DOWN_START_MINUTES,
    val windDownEndMinutes: Int = DEFAULT_WIND_DOWN_END_MINUTES
) {
    companion object {
        const val DEFAULT_WIND_DOWN_START_MINUTES = 1380 // 23:00
        const val DEFAULT_WIND_DOWN_END_MINUTES = 420 // 07:00

        /** Parses the comma-separated `whitelistedPackages` column into a set. */
        fun parsePackages(csv: String): Set<String> =
            csv.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }
}

/** A saved blocked website, mirrored from Room so the service never queries the database. */
data class BlockedWebsiteRule(
    val domain: String,
    val alwaysActive: Boolean
)

/**
 * Process-wide reactive bridge between FocusViewModel, FocusAccessibilityService,
 * and BlockingOverlayActivity so foreground blocking decisions are instantaneous.
 */
object ActiveFocusSessionStore {

    private val storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(ActiveFocusRuntimeState())
    val state: StateFlow<ActiveFocusRuntimeState> = _state.asStateFlow()

    val current: ActiveFocusRuntimeState
        get() = _state.value

    private val _shortFormSettings = MutableStateFlow(ShortFormBlockSettings())
    val shortFormSettings: StateFlow<ShortFormBlockSettings> = _shortFormSettings.asStateFlow()

    fun setShortFormSettings(settings: ShortFormBlockSettings) {
        _shortFormSettings.value = settings
    }

    fun updateShortFormSettings(transform: (ShortFormBlockSettings) -> ShortFormBlockSettings) {
        _shortFormSettings.update(transform)
    }

    private val _blockedWebsites = MutableStateFlow<List<BlockedWebsiteRule>>(emptyList())
    val blockedWebsites: StateFlow<List<BlockedWebsiteRule>> = _blockedWebsites.asStateFlow()

    fun setBlockedWebsites(sites: List<BlockedWebsiteRule>) {
        _blockedWebsites.value = sites
    }

    private val _focusModeSettings = MutableStateFlow(FocusModeSettings())
    val focusModeSettings: StateFlow<FocusModeSettings> = _focusModeSettings.asStateFlow()

    fun setFocusModeSettings(settings: FocusModeSettings) {
        _focusModeSettings.value = settings
    }

    fun updateFocusModeSettings(transform: (FocusModeSettings) -> FocusModeSettings) {
        _focusModeSettings.update(transform)
    }

    /** Packages with "Mindful Pause" enabled, mirrored from app_block_rules. */
    private val _mindfulPausePackages = MutableStateFlow<Set<String>>(emptySet())
    val mindfulPausePackages: StateFlow<Set<String>> = _mindfulPausePackages.asStateFlow()

    fun setMindfulPausePackages(packages: Set<String>) {
        _mindfulPausePackages.value = packages
    }

    // ---- Temporary passes ("Continue for 5 mins" on the Mindful Pause screen) ----
    // In memory only and based on elapsedRealtime, so changing the wall clock cannot extend a pass.

    const val TEMPORARY_PASS_DURATION_MS = 5 * 60_000L

    private val temporaryPassExpiry = ConcurrentHashMap<String, Long>()

    fun grantTemporaryPass(packageName: String, durationMs: Long = TEMPORARY_PASS_DURATION_MS) {
        temporaryPassExpiry[packageName] = SystemClock.elapsedRealtime() + durationMs
    }

    fun hasActiveTemporaryPass(packageName: String): Boolean {
        val expiry = temporaryPassExpiry[packageName] ?: return false
        if (SystemClock.elapsedRealtime() < expiry) return true
        temporaryPassExpiry.remove(packageName, expiry)
        return false
    }

    fun updateFocusRuntime(
        isFocusSessionRunning: Boolean,
        strictModeEnabled: Boolean,
        subjectTag: String,
        mode: FocusTimerMode,
        remainingSeconds: Int,
        elapsedSeconds: Int
    ) {
        _state.value = ActiveFocusRuntimeState(
            isFocusSessionRunning = isFocusSessionRunning,
            strictModeEnabled = strictModeEnabled,
            subjectTag = subjectTag,
            mode = mode,
            remainingSeconds = remainingSeconds,
            elapsedSeconds = elapsedSeconds
        )
    }

    fun updateStrictModeFlag(enabled: Boolean) {
        _state.update { it.copy(strictModeEnabled = enabled) }
    }

    /**
     * Developer safety hatch invoked after 7 rapid taps on the blocking overlay title.
     * Immediately turns off Strict Mode in memory and persists it to Room.
     */
    fun disableStrictModeFromSafetyHatch(context: Context) {
        _state.update { it.copy(strictModeEnabled = false) }
        val app = context.applicationContext as? FocusLockApplication ?: return
        storeScope.launch {
            app.repository.updateStrictMode(false)
        }
    }
}
