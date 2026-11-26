package com.example.ui.focus

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.FocusTimerMode
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.ElectricIndigoBright
import com.example.ui.theme.SoftTeal
import com.example.ui.theme.SoftTealBright
import com.example.ui.theme.TimerDisplayTextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut

@Composable
fun AnimatedTimerRing(
    displaySeconds: Int,
    progress: Float,
    runState: TimerRunState,
    mode: FocusTimerMode,
    pomodoroPhase: PomodoroPhase,
    completedPomodoros: Int,
    selectedTagName: String,
    modifier: Modifier = Modifier
) {
    val isBreak = mode == FocusTimerMode.POMODORO && pomodoroPhase != PomodoroPhase.FOCUS
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "timer_ring_progress"
    )

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val tickColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val surfaceCenterColor = MaterialTheme.colorScheme.surfaceContainer
    val primaryAccent = if (isBreak) SoftTeal else ElectricIndigo
    val secondaryAccent = if (isBreak) SoftTealBright else SoftTeal
    val glowAlpha = 0.10f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 300.dp)
            .aspectRatio(1f)
            .testTag("timer_ring_container"),
        contentAlignment = Alignment.Center
    ) {
        // Breathing halo that only exists (and only animates) while the timer is running
        AnimatedVisibility(
            visible = runState == TimerRunState.RUNNING,
            enter = fadeIn(tween(600)),
            exit = fadeOut(tween(400)),
            modifier = Modifier.fillMaxSize()
        ) {
            RunningPulseGlow(
                primary = primaryAccent,
                secondary = secondaryAccent,
                modifier = Modifier.fillMaxSize()
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val diameter = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val strokeWidth = diameter * 0.048f
            val outerRadius = (diameter / 2f) - strokeWidth * 1.45f

            // Ambient radial backlight behind the ring
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryAccent.copy(alpha = glowAlpha),
                        secondaryAccent.copy(alpha = glowAlpha * 0.35f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = diameter * 0.52f
                ),
                radius = diameter * 0.52f,
                center = center
            )

            // Subtle inner dial face
            drawCircle(
                color = surfaceCenterColor.copy(alpha = 0.85f),
                radius = outerRadius - strokeWidth * 0.75f,
                center = center
            )

            // Subtle outer precision tick marks (60 ticks)
            val tickOuter = outerRadius + strokeWidth * 1.05f
            val tickInnerMinor = outerRadius + strokeWidth * 0.72f
            val tickInnerMajor = outerRadius + strokeWidth * 0.58f
            for (i in 0 until 60) {
                val angleRad = (i * 6.0 - 90.0) * (PI / 180.0)
                val isMajor = i % 5 == 0
                val innerR = if (isMajor) tickInnerMajor else tickInnerMinor
                val start = Offset(
                    x = center.x + (innerR * cos(angleRad)).toFloat(),
                    y = center.y + (innerR * sin(angleRad)).toFloat()
                )
                val end = Offset(
                    x = center.x + (tickOuter * cos(angleRad)).toFloat(),
                    y = center.y + (tickOuter * sin(angleRad)).toFloat()
                )
                drawLine(
                    color = if (isMajor) tickColor else tickColor.copy(alpha = 0.25f),
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 2.2f else 1.2f,
                    cap = StrokeCap.Round
                )
            }

            // Base circular track
            val arcTopLeft = Offset(center.x - outerRadius, center.y - outerRadius)
            val arcSize = Size(outerRadius * 2f, outerRadius * 2f)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Active animated gradient progress arc
            val sweepAngle = (animatedProgress * 360f).coerceAtLeast(if (runState == TimerRunState.RUNNING) 4f else 0f)
            if (sweepAngle > 0f) {
                rotate(degrees = -90f, pivot = center) {
                    val arcBrush = Brush.sweepGradient(
                        0.0f to primaryAccent,
                        0.55f to ElectricIndigoBright,
                        1.0f to secondaryAccent,
                        center = center
                    )
                    // Soft glow halo stroke
                    drawArc(
                        brush = arcBrush,
                        startAngle = 0f,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        alpha = 0.28f,
                        style = Stroke(width = strokeWidth * 1.9f, cap = StrokeCap.Round)
                    )
                    // Crisp foreground arc
                    drawArc(
                        brush = arcBrush,
                        startAngle = 0f,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }

                // Glowing indicator dot at arc tip
                val tipAngleRad = (sweepAngle - 90.0) * (PI / 180.0)
                val tipOffset = Offset(
                    x = center.x + (outerRadius * cos(tipAngleRad)).toFloat(),
                    y = center.y + (outerRadius * sin(tipAngleRad)).toFloat()
                )
                drawCircle(
                    color = Color.White,
                    radius = strokeWidth * 0.34f,
                    center = tipOffset
                )
            }
        }

        // Center Typography Readout
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            val phaseLabel = when (mode) {
                FocusTimerMode.POMODORO -> when (pomodoroPhase) {
                    PomodoroPhase.FOCUS -> stringResource(R.string.phase_focus)
                    PomodoroPhase.SHORT_BREAK -> stringResource(R.string.phase_short_break)
                    PomodoroPhase.LONG_BREAK -> stringResource(R.string.phase_long_break)
                }
                FocusTimerMode.CUSTOM -> stringResource(R.string.mode_custom)
                FocusTimerMode.STOPWATCH -> stringResource(R.string.mode_stopwatch)
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = if (isBreak) {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                }
            ) {
                Text(
                    text = phaseLabel.uppercase(Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isBreak) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = formatTimerSeconds(displaySeconds),
                style = TimerDisplayTextStyle,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("timer_countdown_text")
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = selectedTagName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (mode == FocusTimerMode.POMODORO) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(4) { index ->
                        val filled = index < completedPomodoros
                        Box(
                            modifier = Modifier
                                .size(if (filled) 8.dp else 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) SoftTeal
                                    else MaterialTheme.colorScheme.outline
                                )
                        )
                    }
                }
            }
        }
    }
}

fun formatTimerSeconds(totalSeconds: Int): String {
    val safeSeconds = totalSeconds.coerceAtLeast(0)
    val hours = safeSeconds / 3600
    val minutes = (safeSeconds % 3600) / 60
    val seconds = safeSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/**
 * Soft pulsing radial glow behind the ring. Lives in its own composable so its infinite
 * transition is only running while the timer is.
 */
@Composable
private fun RunningPulseGlow(
    primary: Color,
    secondary: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "running_glow")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "running_glow_pulse"
    )

    Canvas(modifier = modifier) {
        val diameter = size.minDimension
        val glowCenter = Offset(size.width / 2f, size.height / 2f)
        val haloRadius = diameter * (0.50f + 0.07f * pulse)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = 0.10f + 0.22f * pulse),
                    secondary.copy(alpha = 0.05f + 0.10f * pulse),
                    Color.Transparent
                ),
                center = glowCenter,
                radius = haloRadius
            ),
            radius = haloRadius,
            center = glowCenter
        )
        // A faint ring echo that expands and fades with each breath
        drawCircle(
            color = secondary.copy(alpha = 0.20f * (1f - pulse)),
            radius = diameter * (0.40f + 0.10f * pulse),
            center = glowCenter,
            style = Stroke(width = diameter * 0.012f)
        )
    }
}
