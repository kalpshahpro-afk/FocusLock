package com.example.ui.focus

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.FocusSessionEntity
import com.example.data.local.FocusTimerMode
import com.example.data.local.SubjectTagEntity
import com.example.data.repository.BuddyLevel
import com.example.data.repository.BuddyProgress
import com.example.ui.onboarding.CompanionBuddy
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.ElectricIndigoBright
import com.example.ui.theme.SoftTeal
import com.example.ui.theme.TabularStatTextStyle
import com.example.ui.theme.WarmAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import androidx.compose.material.icons.rounded.Replay
import com.example.ui.components.pressScale

@Composable
fun FocusScreen(
    uiState: FocusUiState,
    onSelectTag: (String) -> Unit,
    onAddTag: (String, Long) -> Unit,
    onSelectMode: (FocusTimerMode) -> Unit,
    onSelectPomodoroPhase: (PomodoroPhase) -> Unit,
    onUpdateCustomMinutes: (Int) -> Unit,
    onUpdatePomodoroIntervals: (Int, Int, Int) -> Unit,
    onUpdateDailyGoal: (Int) -> Unit,
    onToggleStrictMode: (Boolean) -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onGiveUpOrFinish: () -> Unit,
    onToggleRain: () -> Unit,
    onToggleBrown: () -> Unit,
    onToggleWhite: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onMuteAllSounds: () -> Unit,
    onOpenSchedulePlanner: () -> Unit,
    celebration: SessionCelebration?,
    onDismissCelebration: () -> Unit,
    onReplayIntro: () -> Unit,
    onDismissStreakFreezeBanner: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showAmbientSheet by remember { mutableStateOf(false) }
    var showAddTagDialog by remember { mutableStateOf(false) }
    var showEditGoalDialog by remember { mutableStateOf(false) }
    var showPomodoroDialog by remember { mutableStateOf(false) }
    var showGiveUpDialog by remember { mutableStateOf(false) }
    var showBuddySheet by remember { mutableStateOf(false) }
    var dismissedFreezeBannerId by remember { mutableIntStateOf(0) }

    // The "Streak Freeze saved your streak" banner hides itself after a few seconds
    val freezeBanner = uiState.streakFreezeBanner
    LaunchedEffect(freezeBanner?.id) {
        if (freezeBanner != null) {
            delay(6_000L)
            dismissedFreezeBannerId = freezeBanner.id
            onDismissStreakFreezeBanner()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        Color(0xFF10121A),
                        MaterialTheme.colorScheme.background
                    )
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FocusTopBar(
                isSoundPlaying = uiState.ambientState.isAnyActive,
                onOpenSounds = { showAmbientSheet = true },
                onOpenSchedule = onOpenSchedulePlanner,
                onReplayIntro = onReplayIntro
            )

            Spacer(modifier = Modifier.height(12.dp))

            BuddyHeaderBadge(
                progress = uiState.stats.buddy,
                onClick = { showBuddySheet = true }
            )

            AnimatedVisibility(
                visible = freezeBanner != null && freezeBanner.id != dismissedFreezeBannerId,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                freezeBanner?.let { banner ->
                    Column {
                        Spacer(modifier = Modifier.height(10.dp))
                        StreakFreezeSavedBanner(
                            banner = banner,
                            onDismiss = {
                                dismissedFreezeBannerId = banner.id
                                onDismissStreakFreezeBanner()
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            HeaderStatsRow(
                streakDays = uiState.stats.streakDays,
                todayMinutes = uiState.stats.todayFocusMinutes,
                dailyGoalMinutes = uiState.settings.dailyGoalMinutes,
                streakFreezeTokens = uiState.streakFreezeTokens,
                streakFreezeMax = uiState.streakFreezeMax,
                onEditGoalClick = { showEditGoalDialog = true }
            )

            Spacer(modifier = Modifier.height(20.dp))

            SubjectTagsSection(
                tags = uiState.tags,
                selectedTagName = uiState.selectedTagName,
                onSelectTag = onSelectTag,
                onAddTagClick = { showAddTagDialog = true }
            )

            Spacer(modifier = Modifier.height(18.dp))

            TimerModeSegmentedBar(
                selectedMode = uiState.selectedMode,
                enabled = uiState.runState == TimerRunState.IDLE,
                onSelectMode = onSelectMode
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Mode-specific quick configuration strip
            AnimatedVisibility(
                visible = uiState.runState == TimerRunState.IDLE && uiState.selectedMode == FocusTimerMode.POMODORO,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                PomodoroPhaseQuickBar(
                    activePhase = uiState.pomodoroPhase,
                    focusMin = uiState.settings.pomodoroFocusMinutes,
                    shortMin = uiState.settings.pomodoroShortBreakMinutes,
                    longMin = uiState.settings.pomodoroLongBreakMinutes,
                    onSelectPhase = onSelectPomodoroPhase,
                    onOpenSettings = { showPomodoroDialog = true }
                )
            }

            AnimatedVisibility(
                visible = uiState.runState == TimerRunState.IDLE && uiState.selectedMode == FocusTimerMode.CUSTOM,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                CustomCountdownSelectorCard(
                    minutes = uiState.settings.customCountdownMinutes,
                    onMinutesChange = onUpdateCustomMinutes
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            AnimatedTimerRing(
                displaySeconds = uiState.displaySeconds,
                progress = uiState.ringProgress,
                runState = uiState.runState,
                mode = uiState.selectedMode,
                pomodoroPhase = uiState.pomodoroPhase,
                completedPomodoros = uiState.completedPomodorosInCycle,
                selectedTagName = uiState.selectedTagName
            )

            Spacer(modifier = Modifier.height(22.dp))

            TimerControlButtons(
                uiState = uiState,
                onStartOrResume = onStartOrResume,
                onPause = onPause,
                onReset = onReset,
                onGiveUpRequest = {
                    if (uiState.isBreakPhase || uiState.selectedMode == FocusTimerMode.STOPWATCH) {
                        onGiveUpOrFinish()
                    } else {
                        showGiveUpDialog = true
                    }
                }
            )

            Spacer(modifier = Modifier.height(20.dp))

            StrictModeCard(
                enabled = uiState.settings.strictModeEnabled,
                onToggle = onToggleStrictMode
            )

            Spacer(modifier = Modifier.height(16.dp))

            TodaySessionsCard(sessions = uiState.stats.todaySessions)
        }

        if (celebration != null) {
            SessionCompleteCelebration(
                celebration = celebration,
                todayMinutes = uiState.stats.todayFocusMinutes,
                dailyGoalMinutes = uiState.settings.dailyGoalMinutes,
                onDismiss = onDismissCelebration
            )
        }
    }

    if (showAmbientSheet) {
        AmbientSoundsBottomSheet(
            state = uiState.ambientState,
            onToggleRain = onToggleRain,
            onToggleBrown = onToggleBrown,
            onToggleWhite = onToggleWhite,
            onVolumeChange = onVolumeChange,
            onMuteAll = onMuteAllSounds,
            onDismiss = { showAmbientSheet = false }
        )
    }

    if (showBuddySheet) {
        BuddyProgressSheet(
            progress = uiState.stats.buddy,
            streakFreezeTokens = uiState.streakFreezeTokens,
            streakFreezeMax = uiState.streakFreezeMax,
            onDismiss = { showBuddySheet = false }
        )
    }

    if (showAddTagDialog) {
        AddTagDialog(
            onConfirm = { name, colorHex ->
                onAddTag(name, colorHex)
                showAddTagDialog = false
            },
            onDismiss = { showAddTagDialog = false }
        )
    }

    if (showEditGoalDialog) {
        EditDailyGoalDialog(
            currentGoalMinutes = uiState.settings.dailyGoalMinutes,
            onConfirm = { minutes ->
                onUpdateDailyGoal(minutes)
                showEditGoalDialog = false
            },
            onDismiss = { showEditGoalDialog = false }
        )
    }

    if (showPomodoroDialog) {
        PomodoroSettingsDialog(
            focusMinutes = uiState.settings.pomodoroFocusMinutes,
            shortBreakMinutes = uiState.settings.pomodoroShortBreakMinutes,
            longBreakMinutes = uiState.settings.pomodoroLongBreakMinutes,
            onConfirm = { focus, shortBreak, longBreak ->
                onUpdatePomodoroIntervals(focus, shortBreak, longBreak)
                showPomodoroDialog = false
            },
            onDismiss = { showPomodoroDialog = false }
        )
    }

    if (showGiveUpDialog) {
        GiveUpConfirmationDialog(
            elapsedSeconds = uiState.elapsedSeconds,
            tagName = uiState.selectedTagName,
            onConfirm = {
                showGiveUpDialog = false
                onGiveUpOrFinish()
            },
            onDismiss = { showGiveUpDialog = false }
        )
    }
}

@Composable
private fun FocusTopBar(
    isSoundPlaying: Boolean,
    onOpenSounds: () -> Unit,
    onOpenSchedule: () -> Unit,
    onReplayIntro: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(ElectricIndigo, SoftTeal))
                    )
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = if (isSoundPlaying) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                border = BorderStroke(
                    1.dp,
                    if (isSoundPlaying) SoftTeal.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Box {
                    IconButton(
                        onClick = onOpenSounds,
                        modifier = Modifier.testTag("ambient_sounds_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = stringResource(R.string.cd_ambient_sounds),
                            tint = if (isSoundPlaying) SoftTeal else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (isSoundPlaying) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(SoftTeal)
                        )
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                IconButton(
                    onClick = onReplayIntro,
                    modifier = Modifier.testTag("replay_intro_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay,
                        contentDescription = stringResource(R.string.cd_replay_intro),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                IconButton(
                    onClick = onOpenSchedule,
                    modifier = Modifier.testTag("schedule_planner_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = stringResource(R.string.cd_schedule_planner),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderStatsRow(
    streakDays: Int,
    todayMinutes: Int,
    dailyGoalMinutes: Int,
    streakFreezeTokens: Int,
    streakFreezeMax: Int,
    onEditGoalClick: () -> Unit
) {
    val goalProgress = (todayMinutes.toFloat() / dailyGoalMinutes.coerceAtLeast(1).toFloat())
        .coerceIn(0f, 1f)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Streak Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .weight(1f)
                .testTag("streak_stat_card")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = WarmAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.stat_streak_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    StreakFreezeBadge(
                        tokens = streakFreezeTokens,
                        max = streakFreezeMax,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                val dayWord = if (streakDays == 1) "day" else "days"
                Text(
                    text = stringResource(R.string.stat_streak_days, streakDays, dayWord),
                    style = TabularStatTextStyle,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    if (streakDays > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((streakDays / 7f).coerceIn(0.18f, 1f))
                                .height(5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(WarmAmber)
                        )
                    }
                }
            }
        }

        // Daily Focus Goal Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .weight(1.2f)
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onEditGoalClick)
                .testTag("daily_goal_stat_card")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Flag,
                            contentDescription = null,
                            tint = SoftTeal,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = stringResource(R.string.stat_today_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.cd_edit_goal),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.stat_goal_progress, todayMinutes, dailyGoalMinutes),
                    style = TabularStatTextStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    if (goalProgress > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(goalProgress)
                                .height(5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(listOf(ElectricIndigo, SoftTeal))
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectTagsSection(
    tags: List<SubjectTagEntity>,
    selectedTagName: String,
    onSelectTag: (String) -> Unit,
    onAddTagClick: () -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("subject_tags_row"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 2.dp)
    ) {
        items(tags, key = { it.id }) { tag ->
            val selected = tag.name == selectedTagName
            val dotColor = Color(tag.colorHex)
            FilterChip(
                selected = selected,
                onClick = { onSelectTag(tag.name) },
                label = {
                    Text(
                        text = tag.name,
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                leadingIcon = {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                    selectedBorderColor = ElectricIndigo.copy(alpha = 0.8f)
                ),
                modifier = Modifier
                    .pressScale()
                    .testTag("tag_chip_${tag.name.lowercase(Locale.US)}")
            )
        }

        item(key = "add_tag_chip") {
            FilterChip(
                selected = false,
                onClick = onAddTagClick,
                label = {
                    Text(
                        text = stringResource(R.string.tag_add_chip),
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    labelColor = SoftTeal,
                    iconColor = SoftTeal
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = false,
                    borderColor = SoftTeal.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .pressScale()
                    .testTag("add_tag_chip")
            )
        }
    }
}

@Composable
private fun TimerModeSegmentedBar(
    selectedMode: FocusTimerMode,
    enabled: Boolean,
    onSelectMode: (FocusTimerMode) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("timer_mode_selector")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val items = listOf(
                FocusTimerMode.POMODORO to R.string.mode_pomodoro,
                FocusTimerMode.CUSTOM to R.string.mode_custom,
                FocusTimerMode.STOPWATCH to R.string.mode_stopwatch
            )
            items.forEach { (mode, labelRes) ->
                val isSelected = selectedMode == mode
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) ElectricIndigo else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .pressScale(enabled = enabled)
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = enabled) { onSelectMode(mode) }
                        .testTag("mode_tab_${mode.storageKey.lowercase(Locale.US)}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = when {
                                isSelected -> Color.White
                                enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PomodoroPhaseQuickBar(
    activePhase: PomodoroPhase,
    focusMin: Int,
    shortMin: Int,
    longMin: Int,
    onSelectPhase: (PomodoroPhase) -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val phases = listOf(
            Triple(PomodoroPhase.FOCUS, "Focus", "${focusMin}m"),
            Triple(PomodoroPhase.SHORT_BREAK, "Short", "${shortMin}m"),
            Triple(PomodoroPhase.LONG_BREAK, "Long", "${longMin}m")
        )
        phases.forEach { (phase, label, duration) ->
            val selected = activePhase == phase
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                border = BorderStroke(
                    1.dp,
                    if (selected) SoftTeal.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .weight(1f)
                    .pressScale()
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectPhase(phase) }
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 6.dp)
                ) {
                    Text(
                        text = "$label ",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = duration,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (selected) SoftTeal else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("pomodoro_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = stringResource(R.string.cd_pomodoro_settings),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun CustomCountdownSelectorCard(
    minutes: Int,
    onMinutesChange: (Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.custom_duration_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.duration_minutes_format, minutes),
                    style = TabularStatTextStyle.copy(fontSize = MaterialTheme.typography.titleSmall.fontSize),
                    color = SoftTeal
                )
            }
            Slider(
                value = minutes.toFloat(),
                onValueChange = { value ->
                    val snapped = ((value / 5f).roundToInt() * 5).coerceIn(10, 180)
                    onMinutesChange(snapped)
                },
                valueRange = 10f..180f,
                colors = SliderDefaults.colors(
                    thumbColor = ElectricIndigo,
                    activeTrackColor = ElectricIndigo,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_duration_slider")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(25, 45, 60, 90, 120).forEach { preset ->
                    val active = minutes == preset
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onMinutesChange(preset) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${preset}m",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimerControlButtons(
    uiState: FocusUiState,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onGiveUpRequest: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (uiState.runState) {
            TimerRunState.IDLE -> {
                Button(
                    onClick = onStartOrResume,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.isBreakPhase) SoftTeal else ElectricIndigo,
                        contentColor = if (uiState.isBreakPhase) Color(0xFF06201E) else Color.White
                    ),
                    modifier = Modifier
                        .pressScale()
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("timer_start_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (uiState.isBreakPhase) {
                            stringResource(R.string.action_start_break)
                        } else {
                            stringResource(R.string.action_start)
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            TimerRunState.RUNNING, TimerRunState.PAUSED -> {
                val isRunning = uiState.runState == TimerRunState.RUNNING
                Button(
                    onClick = if (isRunning) onPause else onStartOrResume,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRunning) {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        } else {
                            ElectricIndigo
                        },
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .pressScale()
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag(if (isRunning) "timer_pause_button" else "timer_resume_button")
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isRunning) {
                            stringResource(R.string.action_pause)
                        } else {
                            stringResource(R.string.action_resume)
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onReset,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .weight(1f)
                            .pressScale()
                            .height(50.dp)
                            .testTag("timer_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.action_reset))
                    }

                    val isStopwatch = uiState.selectedMode == FocusTimerMode.STOPWATCH
                    FilledTonalButton(
                        onClick = onGiveUpRequest,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = when {
                                isStopwatch || uiState.isBreakPhase -> MaterialTheme.colorScheme.secondaryContainer
                                else -> MaterialTheme.colorScheme.errorContainer
                            },
                            contentColor = when {
                                isStopwatch || uiState.isBreakPhase -> MaterialTheme.colorScheme.onSecondaryContainer
                                else -> MaterialTheme.colorScheme.onErrorContainer
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .pressScale()
                            .height(50.dp)
                            .testTag("timer_give_up_button")
                    ) {
                        Icon(
                            imageVector = when {
                                uiState.isBreakPhase -> Icons.Rounded.SkipNext
                                isStopwatch -> Icons.Rounded.CheckCircle
                                else -> Icons.Rounded.Stop
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                uiState.isBreakPhase -> stringResource(R.string.action_skip_break)
                                isStopwatch -> stringResource(R.string.action_finish)
                                else -> stringResource(R.string.action_give_up)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StrictModeCard(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) ElectricIndigo.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable { onToggle(!enabled) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (enabled) ElectricIndigo.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (enabled) ElectricIndigo else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.strict_mode_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.strict_mode_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = ElectricIndigo
                ),
                modifier = Modifier.testTag("strict_mode_switch")
            )
        }
    }
}

@Composable
private fun TodaySessionsCard(sessions: List<FocusSessionEntity>) {
    val timeFormatter = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("today_sessions_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.recent_sessions_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${sessions.size}",
                    style = TabularStatTextStyle.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize),
                    color = SoftTeal
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (sessions.isEmpty()) {
                Text(
                    text = stringResource(R.string.recent_sessions_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    sessions.take(5).forEach { session ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = session.tagName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${session.mode.lowercase().replaceFirstChar { it.uppercase() }} • ${timeFormatter.format(Date(session.timestamp))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "+${session.durationMinutes} min",
                                style = TabularStatTextStyle.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize),
                                color = SoftTeal
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Companion buddy badge + progress sheet, Streak Freeze badge + banner
// ---------------------------------------------------------------------------------------------

private val FreezeIce = Color(0xFF7DD3FC)
private val FreezeIceDeep = Color(0xFF38BDF8)
private val BuddySilver = Color(0xFFCBD5E1)

private fun buddyAccent(level: BuddyLevel): Color = when (level) {
    BuddyLevel.SPARK -> SoftTeal
    BuddyLevel.LEARNER -> ElectricIndigoBright
    BuddyLevel.DEEP_WORKER -> BuddySilver
    BuddyLevel.FOCUS_MASTER -> WarmAmber
}

private fun formatBuddyMinutes(minutes: Int): String {
    val m = minutes.coerceAtLeast(0)
    return when {
        m < 60 -> "${m}m"
        m % 60 == 0 -> "${m / 60}h"
        else -> "${m / 60}h ${m % 60}m"
    }
}

/** Compact tappable badge: the evolving buddy, its level and progress to the next tier. */
@Composable
private fun BuddyHeaderBadge(
    progress: BuddyProgress,
    onClick: () -> Unit
) {
    val accent = buddyAccent(progress.level)
    val next = progress.nextLevel
    val description = "Companion buddy, ${progress.level.label}. Tap to see progress."

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = description }
            .testTag("buddy_header_badge")
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompanionBuddy(
                mood = 0f,
                evolutionTier = progress.level.level - 1,
                testTag = "focus_companion_badge",
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = progress.level.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = if (next == null) "Max level" else "${progress.minutesToNext} min to Lv.${next.level}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                BuddyProgressBar(fraction = progress.fractionToNext, accent = accent)
            }
        }
    }
}

@Composable
private fun BuddyProgressBar(
    fraction: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        label = "buddy_progress"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        if (animated > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animated.coerceAtLeast(0.04f))
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.65f), accent)))
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BuddyProgressSheet(
    progress: BuddyProgress,
    streakFreezeTokens: Int,
    streakFreezeMax: Int,
    onDismiss: () -> Unit
) {
    val accent = buddyAccent(progress.level)
    val next = progress.nextLevel

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
                .testTag("buddy_progress_sheet"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CompanionBuddy(
                mood = 0f,
                evolutionTier = progress.level.level - 1,
                testTag = "focus_companion_large",
                modifier = Modifier.size(150.dp)
            )
            Text(
                text = progress.level.label,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${formatBuddyMinutes(progress.totalMinutes)} focused in total",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(18.dp))
            BuddyProgressBar(fraction = progress.fractionToNext, accent = accent)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = progress.level.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = next?.label ?: "Max level",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (next == null) {
                    "You've reached the top tier. Keep showing up to keep that crown shining."
                } else {
                    "${progress.minutesToNext} more focus minutes to evolve into ${next.title}."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BuddyLevel.values().forEach { tier ->
                    BuddyTierRow(
                        level = tier,
                        reached = progress.totalMinutes >= tier.minMinutes,
                        current = tier == progress.level
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = FreezeIce.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, FreezeIce.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IceShieldIcon(
                        modifier = Modifier.size(28.dp),
                        alpha = if (streakFreezeTokens > 0) 1f else 0.45f
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Streak Freezes: $streakFreezeTokens/$streakFreezeMax",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Earn one every 3rd streak day. If you miss a single day, one is used automatically to keep your streak alive.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BuddyTierRow(
    level: BuddyLevel,
    reached: Boolean,
    current: Boolean
) {
    val accent = buddyAccent(level)
    val next = level.next
    val start = "%,d".format(level.minMinutes)
    val range = if (next == null) {
        "$start+ min"
    } else {
        val end = "%,d".format(next.minMinutes - 1)
        "$start\u2013$end min"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (current) accent.copy(alpha = 0.14f) else Color.Transparent,
        border = BorderStroke(
            1.dp,
            if (current) accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (reached) accent else MaterialTheme.colorScheme.outlineVariant)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = level.label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (current) FontWeight.Bold else FontWeight.Medium,
                color = if (reached) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.weight(1f)
            )
            Text(
                text = range,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (reached) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/** Compact ice-shield chip showing stored Streak Freezes, e.g. `1/2`. */
@Composable
private fun StreakFreezeBadge(
    tokens: Int,
    max: Int,
    modifier: Modifier = Modifier
) {
    val active = tokens > 0
    val description = "$tokens of $max Streak Freezes available"
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(FreezeIce.copy(alpha = if (active) 0.16f else 0.06f))
            .padding(horizontal = 5.dp, vertical = 2.dp)
            .semantics { contentDescription = description }
            .testTag("streak_freeze_badge"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        IceShieldIcon(
            modifier = Modifier.size(12.dp),
            alpha = if (active) 1f else 0.45f
        )
        Text(
            text = "$tokens/$max",
            style = MaterialTheme.typography.labelSmall,
            color = if (active) FreezeIce else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun StreakFreezeSavedBanner(
    banner: StreakFreezeBanner,
    onDismiss: () -> Unit
) {
    val freezeWord = if (banner.tokensLeft == 1) "Streak Freeze" else "Streak Freezes"
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = FreezeIce.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, FreezeIce.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onDismiss)
            .testTag("streak_freeze_saved_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IceShieldIcon(modifier = Modifier.size(26.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Streak Freeze saved your streak!",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Your ${banner.savedStreakDays}-day streak is safe. ${banner.tokensLeft} $freezeWord left.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Small shield with a snowflake, drawn on a Canvas so it needs no icon assets. */
@Composable
private fun IceShieldIcon(
    modifier: Modifier = Modifier,
    alpha: Float = 1f
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val shield = Path().apply {
            moveTo(w * 0.5f, h * 0.04f)
            lineTo(w * 0.90f, h * 0.20f)
            lineTo(w * 0.90f, h * 0.52f)
            cubicTo(w * 0.90f, h * 0.78f, w * 0.70f, h * 0.92f, w * 0.5f, h * 0.98f)
            cubicTo(w * 0.30f, h * 0.92f, w * 0.10f, h * 0.78f, w * 0.10f, h * 0.52f)
            lineTo(w * 0.10f, h * 0.20f)
            close()
        }
        drawPath(
            path = shield,
            brush = Brush.verticalGradient(listOf(FreezeIce, FreezeIceDeep)),
            alpha = alpha
        )

        val c = Offset(w * 0.5f, h * 0.5f)
        val arm = w * 0.19f
        val ink = Color(0xFF0B2A3F).copy(alpha = 0.85f * alpha)
        for (degrees in listOf(0f, 60f, 120f)) {
            val radians = degrees * 0.017453292f
            val dx = cos(radians) * arm
            val dy = sin(radians) * arm
            drawLine(
                color = ink,
                start = Offset(c.x - dx, c.y - dy),
                end = Offset(c.x + dx, c.y + dy),
                strokeWidth = w * 0.07f,
                cap = StrokeCap.Round
            )
        }
    }
}
