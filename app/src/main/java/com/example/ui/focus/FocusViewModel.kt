package com.example.ui.focus

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.audio.AmbientSoundEngine
import com.example.blocker.ActiveFocusSessionStore
import com.example.data.local.FocusDayKeys
import com.example.data.local.FocusTimerMode
import com.example.data.local.StreakFreezeEngine
import com.example.data.local.StreakFreezePreferences
import com.example.data.local.SubjectTagEntity
import com.example.data.local.UserSettingsEntity
import com.example.data.remote.GroupsRepository
import com.example.data.repository.FocusRepository
import com.example.data.repository.FocusStatsSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class PomodoroPhase {
    FOCUS,
    SHORT_BREAK,
    LONG_BREAK
}

enum class TimerRunState {
    IDLE,
    RUNNING,
    PAUSED
}

data class AmbientSoundUiState(
    val rainEnabled: Boolean = false,
    val brownEnabled: Boolean = false,
    val whiteEnabled: Boolean = false,
    val volume: Float = 0.6f
) {
    val isAnyActive: Boolean get() = rainEnabled || brownEnabled || whiteEnabled
}

private data class TimerInternalState(
    val selectedTagName: String = "Math",
    val selectedMode: FocusTimerMode = FocusTimerMode.POMODORO,
    val pomodoroPhase: PomodoroPhase = PomodoroPhase.FOCUS,
    val completedPomodorosInCycle: Int = 0,
    val runState: TimerRunState = TimerRunState.IDLE,
    val totalDurationSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val elapsedSeconds: Int = 0
)

private data class StreakFreezeInternalState(
    /** Streak with frozen days bridged; null until the first evaluation has run. */
    val streakDays: Int? = null,
    val tokens: Int = 0,
    val banner: StreakFreezeBanner? = null
)

/** Brief "a Streak Freeze saved your streak" message. [id] changes with every new banner. */
data class StreakFreezeBanner(
    val id: Int,
    val savedStreakDays: Int,
    val tokensLeft: Int
)

data class FocusUiState(
    val stats: FocusStatsSummary = FocusStatsSummary(),
    val settings: UserSettingsEntity = UserSettingsEntity(),
    val tags: List<SubjectTagEntity> = emptyList(),
    val selectedTagName: String = "Math",
    val selectedMode: FocusTimerMode = FocusTimerMode.POMODORO,
    val pomodoroPhase: PomodoroPhase = PomodoroPhase.FOCUS,
    val completedPomodorosInCycle: Int = 0,
    val runState: TimerRunState = TimerRunState.IDLE,
    val totalDurationSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val elapsedSeconds: Int = 0,
    val ambientState: AmbientSoundUiState = AmbientSoundUiState(),
    val streakFreezeTokens: Int = 0,
    val streakFreezeMax: Int = StreakFreezeEngine.MAX_TOKENS,
    val streakFreezeBanner: StreakFreezeBanner? = null
) {
    val isBreakPhase: Boolean
        get() = selectedMode == FocusTimerMode.POMODORO && pomodoroPhase != PomodoroPhase.FOCUS

    val displaySeconds: Int
        get() = when (selectedMode) {
            FocusTimerMode.STOPWATCH -> elapsedSeconds
            else -> remainingSeconds
        }

    val ringProgress: Float
        get() = when (selectedMode) {
            FocusTimerMode.STOPWATCH -> {
                if (elapsedSeconds == 0) 0f else ((elapsedSeconds % 60) / 60f).let { if (it == 0f) 1f else it }
            }
            else -> {
                if (totalDurationSeconds <= 0) 0f
                else (elapsedSeconds.toFloat() / totalDurationSeconds.toFloat()).coerceIn(0f, 1f)
            }
        }
}

/** Shown as a celebration overlay on the Focus tab after a session is completed. */
data class SessionCelebration(
    val id: Int,
    val minutes: Int,
    val tagName: String
)

sealed interface FocusUiEvent {
    data class SessionLogged(val minutes: Int, val tagName: String) : FocusUiEvent
    data object SessionTooShort : FocusUiEvent
    data object BreakCompleted : FocusUiEvent
    data class TagCreated(val name: String) : FocusUiEvent
    data object TagDuplicateError : FocusUiEvent
}

class FocusViewModel(
    private val repository: FocusRepository,
    private val groupsRepository: GroupsRepository? = null,
    private val soundEngine: AmbientSoundEngine = AmbientSoundEngine(),
    /** Null disables Streak Freezes (the streak then behaves exactly as before). */
    private val streakFreezePrefs: StreakFreezePreferences? = null
) : ViewModel() {

    private val timerState = MutableStateFlow(TimerInternalState())
    private val freezeState = MutableStateFlow(
        StreakFreezeInternalState(tokens = streakFreezePrefs?.tokens ?: 0)
    )
    private var freezeBannerCounter = 0
    private val ambientFlags = MutableStateFlow(Triple(false, false, false))
    private val _events = MutableSharedFlow<FocusUiEvent>()
    val events: SharedFlow<FocusUiEvent> = _events.asSharedFlow()

    private val _celebration = MutableStateFlow<SessionCelebration?>(null)
    val celebration: StateFlow<SessionCelebration?> = _celebration.asStateFlow()
    private var celebrationCounter = 0

    fun dismissCelebration() {
        _celebration.value = null
    }

    private fun celebrate(minutes: Int, tagName: String) {
        celebrationCounter += 1
        _celebration.value = SessionCelebration(
            id = celebrationCounter,
            minutes = minutes,
            tagName = tagName
        )
    }

    private var timerJob: Job? = null
    private var latestSettings: UserSettingsEntity = UserSettingsEntity()
    private var activeSessionWallStartMs: Long = 0L

    /** Session stats with the Streak Freeze-aware streak layered over the raw one. */
    private val statsWithFreeze = combine(repository.focusStats, freezeState) { stats, freeze ->
        // Frozen days only ever extend a streak, so the larger value is always the right one
        // (and it hides the brief gap between the two database observers updating).
        val streak = maxOf(stats.streakDays, freeze.streakDays ?: 0)
        stats.copy(streakDays = streak) to freeze
    }

    val uiState: StateFlow<FocusUiState> = combine(
        statsWithFreeze,
        repository.userSettings,
        repository.subjectTags,
        timerState,
        ambientFlags
    ) { (stats, freeze), settings, tags, timer, soundFlags ->
        val validTag = if (tags.any { it.name == timer.selectedTagName }) {
            timer.selectedTagName
        } else {
            tags.firstOrNull()?.name ?: "General"
        }

        val resolvedTotal = if (timer.runState == TimerRunState.IDLE) {
            durationForMode(timer.selectedMode, timer.pomodoroPhase, settings)
        } else {
            timer.totalDurationSeconds
        }

        val resolvedRemaining = if (timer.runState == TimerRunState.IDLE) {
            resolvedTotal
        } else {
            timer.remainingSeconds
        }

        FocusUiState(
            stats = stats,
            settings = settings,
            tags = tags,
            selectedTagName = validTag,
            selectedMode = timer.selectedMode,
            pomodoroPhase = timer.pomodoroPhase,
            completedPomodorosInCycle = timer.completedPomodorosInCycle,
            runState = timer.runState,
            totalDurationSeconds = resolvedTotal,
            remainingSeconds = resolvedRemaining,
            elapsedSeconds = timer.elapsedSeconds,
            ambientState = AmbientSoundUiState(
                rainEnabled = soundFlags.first,
                brownEnabled = soundFlags.second,
                whiteEnabled = soundFlags.third,
                volume = settings.ambientVolume
            ),
            streakFreezeTokens = freeze.tokens,
            streakFreezeBanner = freeze.banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FocusUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureDefaultsInitialized()
        }
        streakFreezePrefs?.let { prefs ->
            viewModelScope.launch {
                repository.activeFocusDays.collect { activeDays ->
                    applyStreakFreeze(prefs, activeDays)
                }
            }
        }
        viewModelScope.launch {
            repository.userSettings.collect { settings ->
                latestSettings = settings
                syncSoundEngine(ambientFlags.value, settings.ambientVolume)
                if (timerState.value.runState == TimerRunState.IDLE) {
                    val newDuration = durationForMode(
                        timerState.value.selectedMode,
                        timerState.value.pomodoroPhase,
                        settings
                    )
                    timerState.update {
                        it.copy(
                            totalDurationSeconds = newDuration,
                            remainingSeconds = newDuration,
                            elapsedSeconds = 0
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            combine(timerState, repository.userSettings) { timer, settings ->
                timer to settings
            }.collect { (timer, settings) ->
                val isFocusRunning = timer.runState == TimerRunState.RUNNING &&
                    (timer.selectedMode != FocusTimerMode.POMODORO || timer.pomodoroPhase == PomodoroPhase.FOCUS)
                ActiveFocusSessionStore.updateFocusRuntime(
                    isFocusSessionRunning = isFocusRunning,
                    strictModeEnabled = settings.strictModeEnabled,
                    subjectTag = timer.selectedTagName,
                    mode = timer.selectedMode,
                    remainingSeconds = timer.remainingSeconds,
                    elapsedSeconds = timer.elapsedSeconds
                )
            }
        }
    }

    fun dismissStreakFreezeBanner() {
        freezeState.update { it.copy(banner = null) }
    }

    /**
     * Runs the Streak Freeze rules for today: awards a token on every 3rd streak day and spends one
     * to bridge a single missed day. Runs whenever the set of active days changes, which includes
     * the first emission after the app opens (when a missed day is detected).
     */
    private suspend fun applyStreakFreeze(prefs: StreakFreezePreferences, activeDays: Set<Int>) {
        val todayKey = FocusDayKeys.of(System.currentTimeMillis())
        val result = withContext(Dispatchers.Default) {
            StreakFreezeEngine.evaluate(activeDays, prefs.load(), todayKey).also { prefs.save(it.state) }
        }

        val newBanner = if (result.consumedToken) {
            freezeBannerCounter += 1
            StreakFreezeBanner(
                id = freezeBannerCounter,
                savedStreakDays = result.streakDays,
                tokensLeft = result.state.tokens
            )
        } else {
            null
        }
        freezeState.update { current ->
            StreakFreezeInternalState(
                streakDays = result.streakDays,
                tokens = result.state.tokens,
                banner = newBanner ?: current.banner
            )
        }

        if (newBanner != null) {
            // Fallback in case the screen never reports the banner as seen
            viewModelScope.launch {
                delay(BANNER_FALLBACK_CLEAR_MS)
                freezeState.update { if (it.banner?.id == newBanner.id) it.copy(banner = null) else it }
            }
        }
    }

    fun selectTag(tagName: String) {
        timerState.update { it.copy(selectedTagName = tagName) }
    }

    fun addCustomTag(name: String, colorHex: Long) {
        viewModelScope.launch {
            val trimmed = name.trim()
            if (trimmed.isEmpty()) return@launch
            val inserted = repository.addCustomTag(trimmed, colorHex)
            if (inserted) {
                timerState.update { it.copy(selectedTagName = trimmed) }
                _events.emit(FocusUiEvent.TagCreated(trimmed))
            } else {
                _events.emit(FocusUiEvent.TagDuplicateError)
            }
        }
    }

    fun deleteCustomTag(tagId: Long) {
        viewModelScope.launch {
            repository.deleteCustomTag(tagId)
        }
    }

    fun selectMode(mode: FocusTimerMode) {
        if (timerState.value.runState != TimerRunState.IDLE) return
        val phase = PomodoroPhase.FOCUS
        val total = durationForMode(mode, phase, latestSettings)
        timerState.update {
            it.copy(
                selectedMode = mode,
                pomodoroPhase = phase,
                totalDurationSeconds = total,
                remainingSeconds = total,
                elapsedSeconds = 0
            )
        }
    }

    fun selectPomodoroPhase(phase: PomodoroPhase) {
        if (timerState.value.runState != TimerRunState.IDLE) return
        val total = durationForMode(FocusTimerMode.POMODORO, phase, latestSettings)
        timerState.update {
            it.copy(
                selectedMode = FocusTimerMode.POMODORO,
                pomodoroPhase = phase,
                totalDurationSeconds = total,
                remainingSeconds = total,
                elapsedSeconds = 0
            )
        }
    }

    fun updateCustomCountdownMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(10, 180)
        if (timerState.value.runState == TimerRunState.IDLE &&
            timerState.value.selectedMode == FocusTimerMode.CUSTOM
        ) {
            val seconds = clamped * 60
            timerState.update {
                it.copy(
                    totalDurationSeconds = seconds,
                    remainingSeconds = seconds,
                    elapsedSeconds = 0
                )
            }
        }
        viewModelScope.launch {
            repository.updateCustomCountdownMinutes(clamped)
        }
    }

    fun updatePomodoroIntervals(focusMin: Int, shortBreakMin: Int, longBreakMin: Int) {
        viewModelScope.launch {
            repository.updatePomodoroConfig(focusMin, shortBreakMin, longBreakMin)
        }
    }

    fun updateDailyGoal(minutes: Int) {
        viewModelScope.launch {
            repository.updateDailyGoal(minutes)
        }
    }

    fun toggleStrictMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateStrictMode(enabled)
        }
    }

    fun startOrResumeTimer() {
        val current = timerState.value
        if (current.runState == TimerRunState.RUNNING) return

        val totalSeconds = if (current.runState == TimerRunState.IDLE) {
            durationForMode(current.selectedMode, current.pomodoroPhase, latestSettings)
        } else {
            current.totalDurationSeconds
        }
        val initialElapsed = if (current.runState == TimerRunState.IDLE) 0 else current.elapsedSeconds

        val isFocusPhase = current.selectedMode != FocusTimerMode.POMODORO ||
            current.pomodoroPhase == PomodoroPhase.FOCUS
        activeSessionWallStartMs = if (isFocusPhase) {
            System.currentTimeMillis() - (initialElapsed * 1000L)
        } else {
            0L
        }

        timerState.update {
            it.copy(
                runState = TimerRunState.RUNNING,
                totalDurationSeconds = totalSeconds,
                remainingSeconds = (totalSeconds - initialElapsed).coerceAtLeast(0),
                elapsedSeconds = initialElapsed
            )
        }

        syncCurrentStateToCloud()

        val anchorElapsedRealtime = SystemClock.elapsedRealtime() - (initialElapsed * 1000L)
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(200L)
                val nowElapsed = ((SystemClock.elapsedRealtime() - anchorElapsedRealtime) / 1000L)
                    .toInt()
                    .coerceAtLeast(0)
                val active = timerState.value
                if (active.runState != TimerRunState.RUNNING) break

                if (active.selectedMode == FocusTimerMode.STOPWATCH) {
                    if (nowElapsed != active.elapsedSeconds) {
                        timerState.update { it.copy(elapsedSeconds = nowElapsed) }
                    }
                } else {
                    val remaining = (active.totalDurationSeconds - nowElapsed).coerceAtLeast(0)
                    if (nowElapsed != active.elapsedSeconds || remaining != active.remainingSeconds) {
                        timerState.update {
                            it.copy(
                                elapsedSeconds = nowElapsed.coerceAtMost(active.totalDurationSeconds),
                                remainingSeconds = remaining
                            )
                        }
                    }
                    if (remaining == 0) {
                        onCountdownCompleted()
                        break
                    }
                }
            }
        }
    }

    fun pauseTimer() {
        if (timerState.value.runState != TimerRunState.RUNNING) return
        timerJob?.cancel()
        timerJob = null
        activeSessionWallStartMs = 0L
        timerState.update { it.copy(runState = TimerRunState.PAUSED) }
        syncCurrentStateToCloud()
    }

    fun resetTimer() {
        timerJob?.cancel()
        timerJob = null
        activeSessionWallStartMs = 0L
        val current = timerState.value
        val freshTotal = durationForMode(current.selectedMode, current.pomodoroPhase, latestSettings)
        timerState.update {
            it.copy(
                runState = TimerRunState.IDLE,
                totalDurationSeconds = freshTotal,
                remainingSeconds = freshTotal,
                elapsedSeconds = 0
            )
        }
        syncCurrentStateToCloud()
    }

    fun giveUpOrFinishSession() {
        timerJob?.cancel()
        timerJob = null
        activeSessionWallStartMs = 0L

        val snapshot = uiState.value
        val isFocusSession = snapshot.selectedMode != FocusTimerMode.POMODORO ||
            snapshot.pomodoroPhase == PomodoroPhase.FOCUS
        val elapsed = snapshot.elapsedSeconds

        val nextPhase = if (snapshot.selectedMode == FocusTimerMode.POMODORO &&
            snapshot.pomodoroPhase != PomodoroPhase.FOCUS
        ) {
            PomodoroPhase.FOCUS
        } else {
            snapshot.pomodoroPhase
        }
        val freshTotal = durationForMode(snapshot.selectedMode, nextPhase, latestSettings)
        timerState.update {
            it.copy(
                runState = TimerRunState.IDLE,
                pomodoroPhase = nextPhase,
                totalDurationSeconds = freshTotal,
                remainingSeconds = freshTotal,
                elapsedSeconds = 0
            )
        }

        viewModelScope.launch {
            if (isFocusSession && elapsed >= 60) {
                val logged = repository.logFocusSession(
                    tagName = snapshot.selectedTagName,
                    durationSeconds = elapsed,
                    mode = snapshot.selectedMode,
                    completed = snapshot.selectedMode == FocusTimerMode.STOPWATCH
                )
                if (logged != null) {
                    _events.emit(FocusUiEvent.SessionLogged(logged.durationMinutes, logged.tagName))
                    if (snapshot.selectedMode == FocusTimerMode.STOPWATCH) {
                        celebrate(logged.durationMinutes, logged.tagName)
                    }
                }
            } else if (snapshot.selectedMode == FocusTimerMode.STOPWATCH && elapsed in 1..59) {
                _events.emit(FocusUiEvent.SessionTooShort)
            }
            pushPresenceAndStatsToCloud()
        }
    }

    private suspend fun onCountdownCompleted() {
        val snapshot = uiState.value
        val isFocusPhase = snapshot.selectedMode != FocusTimerMode.POMODORO ||
            snapshot.pomodoroPhase == PomodoroPhase.FOCUS

        if (isFocusPhase) {
            val logged = repository.logFocusSession(
                tagName = snapshot.selectedTagName,
                durationSeconds = snapshot.totalDurationSeconds,
                mode = snapshot.selectedMode,
                completed = true
            )
            if (logged != null) {
                _events.emit(FocusUiEvent.SessionLogged(logged.durationMinutes, logged.tagName))
                celebrate(logged.durationMinutes, logged.tagName)
            }

            if (snapshot.selectedMode == FocusTimerMode.POMODORO) {
                val nextCount = snapshot.completedPomodorosInCycle + 1
                val nextPhase = if (nextCount % 4 == 0) {
                    PomodoroPhase.LONG_BREAK
                } else {
                    PomodoroPhase.SHORT_BREAK
                }
                val nextDuration = durationForMode(FocusTimerMode.POMODORO, nextPhase, latestSettings)
                timerState.update {
                    it.copy(
                        runState = TimerRunState.IDLE,
                        pomodoroPhase = nextPhase,
                        completedPomodorosInCycle = nextCount % 4,
                        totalDurationSeconds = nextDuration,
                        remainingSeconds = nextDuration,
                        elapsedSeconds = 0
                    )
                }
            } else {
                val freshTotal = durationForMode(snapshot.selectedMode, PomodoroPhase.FOCUS, latestSettings)
                timerState.update {
                    it.copy(
                        runState = TimerRunState.IDLE,
                        totalDurationSeconds = freshTotal,
                        remainingSeconds = freshTotal,
                        elapsedSeconds = 0
                    )
                }
            }
        } else {
            _events.emit(FocusUiEvent.BreakCompleted)
            val focusTotal = durationForMode(FocusTimerMode.POMODORO, PomodoroPhase.FOCUS, latestSettings)
            timerState.update {
                it.copy(
                    runState = TimerRunState.IDLE,
                    pomodoroPhase = PomodoroPhase.FOCUS,
                    totalDurationSeconds = focusTotal,
                    remainingSeconds = focusTotal,
                    elapsedSeconds = 0
                )
            }
        }
        activeSessionWallStartMs = 0L
        pushPresenceAndStatsToCloud()
    }

    fun syncCurrentStateToCloud() {
        viewModelScope.launch {
            pushPresenceAndStatsToCloud()
        }
    }

    suspend fun clearPresenceBeforeSignOut() {
        val repo = groupsRepository ?: return
        val (daily, weekly) = repository.getVerifiedDailyAndWeeklyMinutes()
        repo.syncLivePresenceAndStats(
            studyingActive = false,
            subjectTag = "",
            mode = "",
            sessionStartedEpochMs = 0L,
            verifiedDailyMinutes = daily,
            verifiedWeeklyMinutes = weekly
        )
    }

    private suspend fun pushPresenceAndStatsToCloud() {
        val repo = groupsRepository ?: return
        val state = timerState.value
        val isStudyingLive = state.runState == TimerRunState.RUNNING &&
            (state.selectedMode != FocusTimerMode.POMODORO || state.pomodoroPhase == PomodoroPhase.FOCUS)
        val (daily, weekly) = repository.getVerifiedDailyAndWeeklyMinutes()
        val startMs = if (isStudyingLive) {
            if (activeSessionWallStartMs > 0L) activeSessionWallStartMs
            else System.currentTimeMillis() - (state.elapsedSeconds * 1000L)
        } else {
            0L
        }
        repo.syncLivePresenceAndStats(
            studyingActive = isStudyingLive,
            subjectTag = if (isStudyingLive) uiState.value.selectedTagName else "",
            mode = if (isStudyingLive) state.selectedMode.storageKey else "",
            sessionStartedEpochMs = startMs,
            verifiedDailyMinutes = daily,
            verifiedWeeklyMinutes = weekly
        )
    }

    fun toggleRainSound() {
        ambientFlags.update { (rain, brown, white) -> Triple(!rain, brown, white) }
        syncSoundEngine(ambientFlags.value, latestSettings.ambientVolume)
    }

    fun toggleBrownNoise() {
        ambientFlags.update { (rain, brown, white) -> Triple(rain, !brown, white) }
        syncSoundEngine(ambientFlags.value, latestSettings.ambientVolume)
    }

    fun toggleWhiteNoise() {
        ambientFlags.update { (rain, brown, white) -> Triple(rain, brown, !white) }
        syncSoundEngine(ambientFlags.value, latestSettings.ambientVolume)
    }

    fun muteAllSounds() {
        ambientFlags.value = Triple(false, false, false)
        syncSoundEngine(ambientFlags.value, latestSettings.ambientVolume)
    }

    fun updateAmbientVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        syncSoundEngine(ambientFlags.value, clamped)
        viewModelScope.launch {
            repository.updateAmbientVolume(clamped)
        }
    }

    private fun syncSoundEngine(flags: Triple<Boolean, Boolean, Boolean>, volume: Float) {
        soundEngine.updateState(
            rain = flags.first,
            brown = flags.second,
            white = flags.third,
            volume = volume
        )
    }

    private fun durationForMode(
        mode: FocusTimerMode,
        phase: PomodoroPhase,
        settings: UserSettingsEntity
    ): Int = when (mode) {
        FocusTimerMode.POMODORO -> when (phase) {
            PomodoroPhase.FOCUS -> settings.pomodoroFocusMinutes * 60
            PomodoroPhase.SHORT_BREAK -> settings.pomodoroShortBreakMinutes * 60
            PomodoroPhase.LONG_BREAK -> settings.pomodoroLongBreakMinutes * 60
        }
        FocusTimerMode.CUSTOM -> settings.customCountdownMinutes * 60
        FocusTimerMode.STOPWATCH -> 0
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        soundEngine.release()
        ActiveFocusSessionStore.updateFocusRuntime(
            isFocusSessionRunning = false,
            strictModeEnabled = latestSettings.strictModeEnabled,
            subjectTag = timerState.value.selectedTagName,
            mode = timerState.value.selectedMode,
            remainingSeconds = 0,
            elapsedSeconds = 0
        )
    }

    class Factory(
        private val repository: FocusRepository,
        private val groupsRepository: GroupsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FocusViewModel(repository, groupsRepository) as T
        }

        /**
         * Preferred path: `viewModel(factory = ...)` supplies [CreationExtras] carrying the
         * Application, which is all the Streak Freeze preferences need. No call-site changes.
         */
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            val application: Application? = extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
            val prefs = application?.let { StreakFreezePreferences(it) }
            return FocusViewModel(repository, groupsRepository, streakFreezePrefs = prefs) as T
        }
    }

    private companion object {
        const val BANNER_FALLBACK_CLEAR_MS = 15_000L
    }
}
