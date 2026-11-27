package com.example.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.components.pressScale
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.theme.CharcoalBackground
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.ElectricIndigoBright
import com.example.ui.theme.ElectricIndigoContainer
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.OnElectricIndigoContainer
import com.example.ui.theme.SoftTeal
import com.example.ui.theme.SoftTealBright
import com.example.ui.theme.SoftTealContainer
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.SurfaceContainerHigh
import com.example.ui.theme.SurfaceContainerHighest
import com.example.ui.theme.TextMuted
import com.example.ui.theme.WarmAmber
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

private const val TotalSteps = 5

private class DistractionOption(val label: String, val caption: String, val icon: ImageVector)

private class GoalOption(
    val label: String,
    val caption: String,
    val icon: ImageVector,
    val suggestedMinutes: Int
)

private val DistractionOptions = listOf(
    DistractionOption("Instagram Reels", "Endless vertical clips", Icons.Rounded.VideoLibrary),
    DistractionOption("YouTube Shorts", "One more... and another", Icons.Rounded.Movie),
    DistractionOption("Gaming", "Just one more match", Icons.Rounded.SportsEsports),
    DistractionOption("Late-Night Scrolling", "Bedtime, but make it phone", Icons.Rounded.NightsStay),
    DistractionOption("Social Media", "Feeds, DMs and notifications", Icons.Rounded.Groups)
)

private val GoalOptions = listOf(
    GoalOption("Ace Exams", "Revise smarter", Icons.Rounded.School, 180),
    GoalOption("Deep Coding", "Long, unbroken flow", Icons.Rounded.Code, 240),
    GoalOption("Read More", "Finish the stack", Icons.Rounded.MenuBook, 60),
    GoalOption("Break Phone Addiction", "Take your attention back", Icons.Rounded.Block, 120)
)

private val FocusTargetOptions = listOf(60, 120, 180, 240)

private val ChecklistItems = listOf(
    "Analyzing distraction triggers...",
    "Calibrating focus timer...",
    "Locking in your daily goal..."
)

@Composable
fun OnboardingScreen(
    isReplay: Boolean,
    initialDailyGoalMinutes: Int,
    onSaveDailyGoal: (Int) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    var step by rememberSaveable { mutableStateOf(0) }
    var distractionMask by rememberSaveable { mutableStateOf(0) }
    var hours by rememberSaveable { mutableStateOf(4) }
    var goalIndex by rememberSaveable { mutableStateOf(-1) }
    var targetMinutes by rememberSaveable {
        mutableStateOf(FocusTargetOptions.minByOrNull { abs(it - initialDailyGoalMinutes) } ?: 120)
    }
    var targetTouched by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = step > 0 || isReplay) {
        if (step > 0) {
            step -= 1
        } else {
            onFinish()
        }
    }

    val progress by animateFloatAsState(
        targetValue = (step + 1) / TotalSteps.toFloat(),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow),
        label = "onboarding_progress"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(CharcoalBackground, Color(0xFF10121A), CharcoalBackground)
                )
            )
            // Swallow touches so the app underneath is inert while onboarding is up
            .pointerInput(Unit) { detectTapGestures { } }
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("onboarding_root"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = 24.dp)
        ) {
            OnboardingTopBar(
                progress = progress,
                canGoBack = step > 0,
                showSkip = step < TotalSteps - 1,
                onBack = { step -= 1 },
                onSkip = onFinish
            )

            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val forward = targetState > initialState
                    val slideSpec = spring<IntOffset>(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                    val enterTransition = slideInHorizontally(slideSpec) { width ->
                        if (forward) width / 3 else -width / 3
                    } + fadeIn(tween(280))
                    val exitTransition = slideOutHorizontally(slideSpec) { width ->
                        if (forward) -width / 3 else width / 3
                    } + fadeOut(tween(160))
                    enterTransition togetherWith exitTransition
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "onboarding_steps"
            ) { targetStep ->
                when (targetStep) {
                    0 -> WelcomeStep(onGetStarted = { step = 1 })
                    1 -> DistractionsStep(
                        selectedMask = distractionMask,
                        onToggle = { index -> distractionMask = distractionMask xor (1 shl index) },
                        onContinue = { step = 2 }
                    )
                    2 -> ScreenTimeStep(
                        hours = hours,
                        onHoursChange = { hours = it },
                        onContinue = { step = 3 }
                    )
                    3 -> GoalStep(
                        goalIndex = goalIndex,
                        targetMinutes = targetMinutes,
                        onSelectGoal = { index ->
                            goalIndex = index
                            if (!targetTouched) {
                                targetMinutes = GoalOptions[index].suggestedMinutes
                            }
                        },
                        onSelectTarget = { minutes ->
                            targetTouched = true
                            targetMinutes = minutes
                        },
                        onContinue = {
                            // Replaying the intro must not silently overwrite an existing goal
                            if (!isReplay || targetTouched) {
                                onSaveDailyGoal(targetMinutes)
                            }
                            step = 4
                        }
                    )
                    else -> PlanStep(
                        goal = GoalOptions.getOrNull(goalIndex),
                        targetMinutes = targetMinutes,
                        distractionMask = distractionMask,
                        hours = hours,
                        onFinish = onFinish
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Chrome
// ---------------------------------------------------------------------------------------------

@Composable
private fun OnboardingTopBar(
    progress: Float,
    canGoBack: Boolean,
    showSkip: Boolean,
    onBack: () -> Unit,
    onSkip: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            if (canGoBack) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("onboarding_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(SurfaceContainerHighest)
                .testTag("onboarding_progress_bar")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(ElectricIndigo, SoftTeal)))
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box(modifier = Modifier.width(60.dp), contentAlignment = Alignment.CenterEnd) {
            if (showSkip) {
                TextButton(
                    onClick = onSkip,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** Fades and slides its content up after [delayMillis]; [bounce] adds an overshooting pop-in. */
@Composable
private fun StaggerIn(
    delayMillis: Int,
    modifier: Modifier = Modifier,
    bounce: Boolean = false,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(delayMillis.toLong())
        visible = true
    }
    val reveal by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(
            dampingRatio = if (bounce) Spring.DampingRatioMediumBouncy else Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "stagger_in"
    )
    Box(
        modifier = modifier.graphicsLayer {
            alpha = reveal.coerceIn(0f, 1f)
            translationY = (1f - reveal) * 32.dp.toPx()
            if (bounce) {
                val popScale = 0.75f + 0.25f * reveal
                scaleX = popScale
                scaleY = popScale
            }
        }
    ) {
        content()
    }
}

@Composable
private fun StepHeader(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun OnboardingPrimaryButton(
    text: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = ElectricIndigo,
            contentColor = Color.White,
            disabledContainerColor = SurfaceContainerHigh,
            disabledContentColor = TextMuted
        ),
        modifier = modifier
            .pressScale(enabled = enabled)
            .fillMaxWidth()
            .height(56.dp)
            .testTag(testTag)
    ) {
        Text(text = text, style = MaterialTheme.typography.titleMedium)
    }
}

// ---------------------------------------------------------------------------------------------
// Step 1: Welcome
// ---------------------------------------------------------------------------------------------

@Composable
private fun WelcomeStep(onGetStarted: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.weight(1f))

        CompanionBuddy(mood = 0f, modifier = Modifier.size(230.dp))

        Spacer(modifier = Modifier.height(20.dp))

        StaggerIn(delayMillis = 150) {
            Text(
                text = "Meet FocusLock",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        StaggerIn(delayMillis = 320) {
            Text(
                text = "Your phone, finally on your side.",
                style = MaterialTheme.typography.titleMedium,
                color = SoftTeal,
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        StaggerIn(delayMillis = 490) {
            Text(
                text = "Answer a few quick questions and we will shape a focus plan around you.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        StaggerIn(delayMillis = 760, bounce = true) {
            Button(
                onClick = onGetStarted,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricIndigo,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .pressScale(pressedScale = 0.93f)
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("onboarding_get_started_button")
            ) {
                Text(text = "Get Started", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Step 2: Biggest distractions
// ---------------------------------------------------------------------------------------------

@Composable
private fun DistractionsStep(
    selectedMask: Int,
    onToggle: (Int) -> Unit,
    onContinue: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            StepHeader(
                title = "What pulls you away the most?",
                subtitle = "Pick everything that steals your focus."
            )
            Spacer(modifier = Modifier.height(6.dp))
            DistractionOptions.forEachIndexed { index, option ->
                StaggerIn(delayMillis = 80 + index * 70) {
                    SelectableOptionCard(
                        title = option.label,
                        caption = option.caption,
                        icon = option.icon,
                        selected = selectedMask and (1 shl index) != 0,
                        onClick = { onToggle(index) },
                        testTag = "onboarding_distraction_$index"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OnboardingPrimaryButton(
            text = "Continue",
            onClick = onContinue,
            enabled = selectedMask != 0,
            testTag = "onboarding_continue_distractions"
        )
    }
}

@Composable
private fun SelectableOptionCard(
    title: String,
    caption: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val shape = RoundedCornerShape(20.dp)
    val borderColor by animateColorAsState(
        targetValue = if (selected) ElectricIndigo else SubtleOutline,
        animationSpec = tween(220),
        label = "option_border"
    )
    val containerColor by animateColorAsState(
        targetValue = if (selected) ElectricIndigoContainer else ElevatedCardSurface,
        animationSpec = tween(220),
        label = "option_container"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "option_check"
    )

    Surface(
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.5.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .pressScale()
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (selected) ElectricIndigo.copy(alpha = 0.28f) else SurfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) ElectricIndigoBright else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (selected) ElectricIndigo else Color.Transparent)
                    .border(1.5.dp, if (selected) ElectricIndigo else SubtleOutline, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer {
                            scaleX = checkScale
                            scaleY = checkScale
                        }
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Step 3: Daily screen time
// ---------------------------------------------------------------------------------------------

@Composable
private fun ScreenTimeStep(
    hours: Int,
    onHoursChange: (Int) -> Unit,
    onContinue: () -> Unit
) {
    val mood = (hours - 1) / 9f
    val haptics = LocalHapticFeedback.current
    val hoursLostPerYear by animateIntAsState(
        targetValue = hours * 365,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "hours_lost_counter"
    )
    val accent by animateColorAsState(
        targetValue = lerp(SoftTeal, CoralDanger, mood),
        animationSpec = tween(400),
        label = "screen_time_accent"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Box(modifier = Modifier.fillMaxWidth()) {
                StepHeader(
                    title = "How long are you on your phone?",
                    subtitle = "Be honest. Your buddy can take it."
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            CompanionBuddy(mood = mood, modifier = Modifier.size(200.dp))

            Text(
                text = if (hours == 10) "10+ hours / day" else "$hours hours / day",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = accent,
                modifier = Modifier.testTag("onboarding_hours_label")
            )

            Slider(
                value = hours.toFloat(),
                onValueChange = { value ->
                    val next = value.roundToInt().coerceIn(1, 10)
                    if (next != hours) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onHoursChange(next)
                    }
                },
                valueRange = 1f..10f,
                steps = 8,
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = SurfaceContainerHighest,
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_hours_slider")
            )

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ElevatedCardSurface,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Hours lost per year",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = String.format(Locale.US, "%,d", hoursLostPerYear),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.testTag("onboarding_hours_lost_counter")
                    )
                    Text(
                        text = "That is about ${hoursLostPerYear / 24} full days a year",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OnboardingPrimaryButton(
            text = "Continue",
            onClick = onContinue,
            testTag = "onboarding_continue_screen_time"
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Step 4: Goal and daily target
// ---------------------------------------------------------------------------------------------

@Composable
private fun GoalStep(
    goalIndex: Int,
    targetMinutes: Int,
    onSelectGoal: (Int) -> Unit,
    onSelectTarget: (Int) -> Unit,
    onContinue: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            StepHeader(
                title = "What is your main goal?",
                subtitle = "We will tune your plan around it."
            )
            Spacer(modifier = Modifier.height(16.dp))

            GoalOptions.chunked(2).forEachIndexed { rowIndex, rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEachIndexed { columnIndex, option ->
                        val index = rowIndex * 2 + columnIndex
                        StaggerIn(
                            delayMillis = 80 + index * 70,
                            modifier = Modifier.weight(1f)
                        ) {
                            GoalCard(
                                option = option,
                                selected = goalIndex == index,
                                onClick = { onSelectGoal(index) },
                                testTag = "onboarding_goal_$index"
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Daily focus target",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FocusTargetOptions.forEach { minutes ->
                    TargetChip(
                        label = "${minutes}m",
                        selected = minutes == targetMinutes,
                        onClick = { onSelectTarget(minutes) },
                        testTag = "onboarding_target_$minutes",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "About ${formatTarget(targetMinutes)} of focused time a day.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        OnboardingPrimaryButton(
            text = "Continue",
            onClick = onContinue,
            enabled = goalIndex >= 0,
            testTag = "onboarding_continue_goal"
        )
    }
}

private fun formatTarget(minutes: Int): String =
    if (minutes % 60 == 0) "${minutes / 60}h" else "${minutes / 60}h ${minutes % 60}m"

@Composable
private fun GoalCard(
    option: GoalOption,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val shape = RoundedCornerShape(20.dp)
    val borderColor by animateColorAsState(
        targetValue = if (selected) SoftTeal else SubtleOutline,
        animationSpec = tween(220),
        label = "goal_border"
    )
    val containerColor by animateColorAsState(
        targetValue = if (selected) SoftTealContainer else ElevatedCardSurface,
        animationSpec = tween(220),
        label = "goal_container"
    )

    Surface(
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.5.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .pressScale()
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = option.icon,
                contentDescription = null,
                tint = if (selected) SoftTealBright else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(26.dp)
            )
            Text(
                text = option.label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = option.caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TargetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    val containerColor by animateColorAsState(
        targetValue = if (selected) ElectricIndigo else SurfaceContainerHigh,
        animationSpec = tween(200),
        label = "target_container"
    )
    Surface(
        shape = shape,
        color = containerColor,
        modifier = modifier
            .pressScale()
            .height(46.dp)
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Step 5: Building the plan
// ---------------------------------------------------------------------------------------------

@Composable
private fun PlanStep(
    goal: GoalOption?,
    targetMinutes: Int,
    distractionMask: Int,
    hours: Int,
    onFinish: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var completed by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        // 800 + 850 + 850 ms = 2.5 s end to end
        delay(800)
        completed = 1
        delay(850)
        completed = 2
        delay(850)
        completed = 3
    }
    val planReady = completed >= ChecklistItems.size
    LaunchedEffect(planReady) {
        if (planReady) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    val distractionNames = DistractionOptions
        .filterIndexed { index, _ -> distractionMask and (1 shl index) != 0 }
        .map { it.label }
    val distractionSummary = when {
        distractionNames.isEmpty() -> "None picked"
        distractionNames.size <= 2 -> distractionNames.joinToString(", ")
        else -> "${distractionNames.take(2).joinToString(", ")} +${distractionNames.size - 2}"
    }
    val hoursWonBack = String.format(Locale.US, "%,d", hours * 365 / 2)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(4.dp))
            CompanionBuddy(mood = 0f, modifier = Modifier.size(120.dp))
            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = if (planReady) "Your plan is ready" else "Building your plan...",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("onboarding_plan_title")
            )

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ElevatedCardSurface,
                border = BorderStroke(1.dp, SubtleOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    ChecklistItems.forEachIndexed { index, text ->
                        ChecklistRow(text = text, index = index, completed = completed)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            AnimatedVisibility(
                visible = planReady,
                enter = fadeIn(tween(300)) +
                    slideInVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) { it / 4 } +
                    scaleIn(initialScale = 0.92f)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = ElectricIndigoContainer,
                    border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_plan_summary")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Your focus plan",
                            style = MaterialTheme.typography.titleMedium,
                            color = OnElectricIndigoContainer
                        )
                        PlanRow(label = "Main goal", value = goal?.label ?: "Stay focused")
                        PlanRow(label = "Daily focus target", value = "$targetMinutes min")
                        PlanRow(label = "Biggest distractions", value = distractionSummary)
                        Text(
                            text = "Cut your $hours hours a day in half and you win back about $hoursWonBack hours a year.",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnElectricIndigoContainer.copy(alpha = 0.85f)
                        )
                        Text(
                            text = "Tip: open the Blocker tab to switch on Reels and Shorts blocking.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftTealBright
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        AnimatedVisibility(
            visible = planReady,
            enter = fadeIn(tween(250)) + scaleIn(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                ),
                initialScale = 0.7f
            )
        ) {
            OnboardingPrimaryButton(
                text = "Start Focusing",
                onClick = onFinish,
                testTag = "onboarding_start_focusing_button"
            )
        }
    }
}

@Composable
private fun ChecklistRow(text: String, index: Int, completed: Int) {
    val done = index < completed
    val active = index == completed
    val rowAlpha by animateFloatAsState(
        targetValue = if (index <= completed) 1f else 0.35f,
        animationSpec = tween(300),
        label = "checklist_alpha"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (done) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "checklist_check"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = rowAlpha }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            when {
                done -> Box(
                    modifier = Modifier
                        .size(24.dp)
                        .graphicsLayer {
                            scaleX = checkScale
                            scaleY = checkScale
                        }
                        .clip(CircleShape)
                        .background(SoftTeal),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color(0xFF06201E),
                        modifier = Modifier.size(16.dp)
                    )
                }
                active -> CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = ElectricIndigo
                )
                else -> Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, SubtleOutline, CircleShape)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (done) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PlanRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = OnElectricIndigoContainer.copy(alpha = 0.7f),
            modifier = Modifier.weight(0.45f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = OnElectricIndigoContainer,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.55f)
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Companion buddy (Canvas)
// ---------------------------------------------------------------------------------------------

private fun lerpF(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

/**
 * A glowing orb buddy drawn entirely on a Canvas. [mood] goes 0 (happy) to 1 (stressed): the
 * mouth curve, brows, eyes, colors, antennae and sweat drop all morph smoothly with it.
 * The buddy floats gently, breathes, and blinks at random intervals.
 *
 * [evolutionTier] (0..3) upgrades the look as the buddy levels up on the Focus tab: 0 is the
 * original onboarding buddy, 1 adds a sparkling aura, 2 adds a silver crown and 3 a golden crown
 * with a golden aura. Onboarding always uses tier 0.
 */
@Composable
fun CompanionBuddy(
    mood: Float,
    modifier: Modifier = Modifier,
    evolutionTier: Int = 0,
    testTag: String = "onboarding_companion"
) {
    val animatedMood by animateFloatAsState(
        targetValue = mood.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow),
        label = "buddy_mood"
    )
    val transition = rememberInfiniteTransition(label = "buddy_idle")
    val floatPhase by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "buddy_float"
    )
    val glowPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "buddy_glow"
    )
    val jitter by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(90, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "buddy_jitter"
    )
    val blink = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(Random.nextLong(2200L, 4200L))
            blink.animateTo(0.06f, tween(70))
            blink.animateTo(1f, tween(120))
            if (Random.nextInt(4) == 0) {
                delay(140)
                blink.animateTo(0.06f, tween(70))
                blink.animateTo(1f, tween(120))
            }
        }
    }

    val tier = evolutionTier.coerceIn(0, 3)
    Canvas(modifier = modifier.testTag(testTag)) {
        drawBuddy(
            mood = animatedMood,
            floatPhase = floatPhase,
            glowPhase = glowPhase,
            jitter = jitter,
            blink = blink.value,
            tier = tier
        )
    }
}

private const val DegToRad = 0.017453292f

/** Sparkle slots around an evolved buddy: angle (deg), distance in body radii, size (of canvas). */
private val BuddySparkles = listOf(
    Triple(-48f, 1.80f, 0.055f),
    Triple(205f, 1.70f, 0.045f),
    Triple(18f, 2.02f, 0.040f),
    Triple(-128f, 1.95f, 0.050f),
    Triple(152f, 1.95f, 0.035f),
    Triple(80f, 1.88f, 0.040f)
)

private fun DrawScope.drawBuddy(
    mood: Float,
    floatPhase: Float,
    glowPhase: Float,
    jitter: Float,
    blink: Float,
    tier: Int = 0
) {
    val s = size.minDimension
    val stress = ((mood - 0.55f) / 0.45f).coerceIn(0f, 1f)

    val bodyColor = lerp(ElectricIndigoBright, WarmAmber, mood)
    val baseGlow = lerp(SoftTeal, CoralDanger, mood)
    val glowColor = when {
        tier >= 3 -> lerp(baseGlow, WarmAmber, 0.6f * (1f - mood))
        tier == 2 -> lerp(baseGlow, ElectricIndigoBright, 0.45f * (1f - mood))
        else -> baseGlow
    }
    val inkColor = Color(0xFF14162B)

    val r = s * 0.27f
    val cx = size.width / 2f + jitter * s * 0.006f * stress
    val cy = size.height * 0.55f + floatPhase * s * 0.02f
    val body = Offset(cx, cy)

    // Ground shadow shrinks as the buddy floats up
    val shadowWidth = r * 1.5f * (1f - 0.1f * floatPhase)
    drawOval(
        color = Color.Black.copy(alpha = 0.28f - 0.06f * floatPhase),
        topLeft = Offset(size.width / 2f - shadowWidth / 2f, size.height * 0.92f),
        size = Size(shadowWidth, s * 0.04f)
    )

    // Soft aura
    val auraRadius = r * (1.9f + 0.2f * glowPhase + 0.12f * tier)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                glowColor.copy(alpha = 0.40f + 0.04f * tier + 0.14f * glowPhase),
                glowColor.copy(alpha = 0.10f),
                Color.Transparent
            ),
            center = body,
            radius = auraRadius
        ),
        radius = auraRadius,
        center = body
    )

    // Evolved aura: an outer ring plus twinkling sparkles (tier 0 keeps the original look)
    if (tier >= 1) {
        drawCircle(
            color = glowColor.copy(alpha = 0.16f + 0.14f * glowPhase),
            radius = r * (2.1f + 0.1f * glowPhase),
            center = body,
            style = Stroke(width = s * 0.008f)
        )
        val sparkleColor = if (tier >= 3) Color(0xFFFDE68A) else Color.White
        val sparkleCount = when (tier) {
            1 -> 3
            2 -> 4
            else -> 6
        }
        for (i in 0 until sparkleCount) {
            val (angleDeg, distance, sizeFactor) = BuddySparkles[i]
            val angle = angleDeg * DegToRad
            val sparkleCenter = Offset(
                x = cx + cos(angle) * r * distance,
                y = cy + sin(angle) * r * distance
            )
            val phase = (glowPhase + i * 0.33f) % 1f
            val twinkle = 1f - abs(2f * phase - 1f)
            drawSparkle(
                center = sparkleCenter,
                radius = s * sizeFactor * (0.7f + 0.5f * twinkle),
                color = sparkleColor.copy(alpha = 0.35f + 0.6f * twinkle)
            )
        }
    }

    // Antennae with glowing tips; they droop as stress rises
    for (side in listOf(-1f, 1f)) {
        val baseX = cx + side * r * 0.38f
        val baseY = cy - r * 0.9f
        val sway = floatPhase * s * 0.012f * side
        val tip = Offset(
            x = baseX + side * r * 0.28f + sway,
            y = baseY - r * lerpF(0.62f, 0.34f, mood)
        )
        val control = Offset(baseX + side * r * 0.04f, baseY - r * lerpF(0.42f, 0.18f, mood))
        val stem = Path().apply {
            moveTo(baseX, baseY)
            quadraticTo(control.x, control.y, tip.x, tip.y)
        }
        drawPath(
            path = stem,
            color = bodyColor.copy(alpha = 0.9f),
            style = Stroke(width = s * 0.012f, cap = StrokeCap.Round)
        )
        drawCircle(
            color = glowColor.copy(alpha = 0.30f + 0.25f * glowPhase),
            radius = s * 0.05f,
            center = tip
        )
        drawCircle(color = glowColor, radius = s * 0.022f, center = tip)
    }

    // Halo ring, fades out as the buddy gets stressed (crowned buddies skip it)
    if (tier < 2) {
        drawOval(
            color = SoftTealBright.copy(alpha = 0.55f * (1f - mood)),
            topLeft = Offset(cx - r * 0.40f, cy - r * 1.22f),
            size = Size(r * 0.8f, r * 0.2f),
            style = Stroke(width = s * 0.011f)
        )
    }

    // Body, face and sweat share a gentle breathing squash
    val breathe = 1f + floatPhase * 0.015f
    scale(scaleX = 2f - breathe, scaleY = breathe, pivot = body) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    lerp(bodyColor, Color.White, 0.38f),
                    bodyColor,
                    lerp(bodyColor, Color.Black, 0.38f)
                ),
                center = Offset(cx - r * 0.32f, cy - r * 0.38f),
                radius = r * 1.55f
            ),
            radius = r,
            center = body
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.14f),
            radius = r,
            center = body,
            style = Stroke(width = s * 0.008f)
        )
        drawOval(
            color = Color.White.copy(alpha = 0.26f),
            topLeft = Offset(cx - r * 0.62f, cy - r * 0.80f),
            size = Size(r * 0.42f, r * 0.22f)
        )

        // Cheeks fade out with stress
        val cheekColor = Color(0xFFFF8FA3).copy(alpha = 0.38f * (1f - mood))
        drawCircle(color = cheekColor, radius = r * 0.12f, center = Offset(cx - r * 0.58f, cy + r * 0.22f))
        drawCircle(color = cheekColor, radius = r * 0.12f, center = Offset(cx + r * 0.58f, cy + r * 0.22f))

        // Eyes: wider when worried, squash shut on blink
        val eyeY = cy - r * 0.08f
        val eyeDx = r * 0.36f
        val eyeW = r * 0.17f
        val eyeH = r * 0.27f * (1f + 0.2f * mood) * blink
        for (side in listOf(-1f, 1f)) {
            val ex = cx + side * eyeDx
            drawOval(
                color = inkColor,
                topLeft = Offset(ex - eyeW, eyeY - eyeH),
                size = Size(eyeW * 2f, eyeH * 2f)
            )
            if (blink > 0.5f) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.9f),
                    radius = eyeW * 0.32f,
                    center = Offset(ex - eyeW * 0.28f, eyeY - eyeH * 0.32f)
                )
            }
        }

        // Worried brows: inner ends rise with mood
        if (mood > 0.05f) {
            val browAlpha = (mood * 1.5f).coerceIn(0f, 1f)
            val browY = eyeY - r * 0.40f
            val lift = r * 0.12f * mood
            val browHalf = eyeW
            drawLine(
                color = inkColor.copy(alpha = browAlpha),
                start = Offset(cx - eyeDx - browHalf, browY + lift * 0.4f),
                end = Offset(cx - eyeDx + browHalf, browY - lift),
                strokeWidth = s * 0.014f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = inkColor.copy(alpha = browAlpha),
                start = Offset(cx + eyeDx - browHalf, browY - lift),
                end = Offset(cx + eyeDx + browHalf, browY + lift * 0.4f),
                strokeWidth = s * 0.014f,
                cap = StrokeCap.Round
            )
        }

        // Mouth morphs from a smile to a wobbly frown
        val mouthY = cy + r * (0.32f + 0.08f * mood)
        val mouthHalf = r * lerpF(0.22f, 0.15f, mood)
        val curve = r * lerpF(0.22f, -0.18f, mood)
        val wobble = jitter * r * 0.015f * stress
        val mouth = Path().apply {
            moveTo(cx - mouthHalf, mouthY)
            quadraticTo(cx + wobble, mouthY + curve, cx + mouthHalf, mouthY)
        }
        drawPath(
            path = mouth,
            color = inkColor,
            style = Stroke(width = s * 0.016f, cap = StrokeCap.Round)
        )

        // Sweat drop once the buddy is properly stressed
        if (stress > 0f) {
            val dropX = cx + r * 0.80f
            val dropY = cy - r * 0.30f + glowPhase * r * 0.06f
            val drop = Path().apply {
                moveTo(dropX, dropY - r * 0.17f)
                cubicTo(dropX + r * 0.11f, dropY - r * 0.02f, dropX + r * 0.11f, dropY + r * 0.11f, dropX, dropY + r * 0.11f)
                cubicTo(dropX - r * 0.11f, dropY + r * 0.11f, dropX - r * 0.11f, dropY - r * 0.02f, dropX, dropY - r * 0.17f)
                close()
            }
            drawPath(path = drop, color = Color(0xFF7DD3FC).copy(alpha = 0.9f * stress))
        }

        // Silver crown at tier 2, golden crown at tier 3
        if (tier >= 2) {
            drawBuddyCrown(cx = cx, cy = cy, r = r, s = s, gold = tier >= 3, glowPhase = glowPhase)
        }
    }
}

/** A small four-point twinkle star. */
private fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    val inner = radius * 0.26f
    val star = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path = star, color = color)
}

/** Three-point crown that sits on top of the buddy's head. */
private fun DrawScope.drawBuddyCrown(
    cx: Float,
    cy: Float,
    r: Float,
    s: Float,
    gold: Boolean,
    glowPhase: Float
) {
    val baseY = cy - r * 0.86f
    val half = r * 0.32f
    val tipY = baseY - r * 0.38f
    val centerTipY = baseY - r * 0.46f
    val crown = Path().apply {
        moveTo(cx - half, baseY)
        lineTo(cx - half, tipY)
        lineTo(cx - half * 0.5f, baseY - r * 0.20f)
        lineTo(cx, centerTipY)
        lineTo(cx + half * 0.5f, baseY - r * 0.20f)
        lineTo(cx + half, tipY)
        lineTo(cx + half, baseY)
        close()
    }
    val light = if (gold) Color(0xFFFDE68A) else Color(0xFFE2E8F0)
    val dark = if (gold) WarmAmber else Color(0xFF94A3B8)
    drawPath(
        path = crown,
        brush = Brush.verticalGradient(
            colors = listOf(light, dark),
            startY = centerTipY,
            endY = baseY
        )
    )
    drawPath(
        path = crown,
        color = Color.Black.copy(alpha = 0.22f),
        style = Stroke(width = s * 0.006f)
    )

    val gemRadius = r * 0.05f
    val gemAlpha = 0.6f + 0.4f * glowPhase
    val tipGems = listOf(
        Offset(cx - half, tipY),
        Offset(cx, centerTipY),
        Offset(cx + half, tipY)
    )
    for (tip in tipGems) {
        drawCircle(color = Color.White.copy(alpha = gemAlpha), radius = gemRadius, center = tip)
    }
    if (gold) {
        drawCircle(
            color = CoralDanger,
            radius = r * 0.055f,
            center = Offset(cx, baseY - r * 0.10f)
        )
    }
}
