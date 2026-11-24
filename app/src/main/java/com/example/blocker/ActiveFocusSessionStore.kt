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
 * Process-wide reactive bridge between FocusViewModel, FocusAccessibilityService,
 * and BlockingOverlayActivity so foreground blocking decisions are instantaneous.
 */
object ActiveFocusSessionStore {

    private val storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(ActiveFocusRuntimeState())
    val state: StateFlow<ActiveFocusRuntimeState> = _state.asStateFlow()

    val current: ActiveFocusRuntimeState
        get() = _state.value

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
