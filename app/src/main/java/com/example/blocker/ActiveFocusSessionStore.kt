package com.example.blocker

import android.content.Context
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
