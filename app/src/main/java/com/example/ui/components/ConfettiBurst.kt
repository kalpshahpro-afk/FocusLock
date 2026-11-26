package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.ui.components.ConfettiBurst
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.ElectricIndigoBright
import com.example.ui.theme.SoftTeal
import com.example.ui.theme.SoftTealBright
import com.example.ui.theme.WarmAmber
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

private const val ConfettiDurationMs = 3200
private const val ConfettiParticleCount = 120
private const val Gravity = 1.6f
private const val DragK = 1.3f

private val ConfettiColors = listOf(
    ElectricIndigo,
    ElectricIndigoBright,
    SoftTeal,
    SoftTealBright,
    WarmAmber,
    CoralDanger,
    Color.White
)

private class ConfettiParticle(
    val originX: Float,
    val originY: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val color: Color,
    val spin: Float,
    val phase: Float,
    val isCircle: Boolean
)

private class ConfettiEmitter(
    val originX: Float,
    val originY: Float,
    val angleDeg: Float,
    val spreadDeg: Float
)

private val ConfettiEmitters = listOf(
    ConfettiEmitter(originX = 0.10f, originY = 0.66f, angleDeg = -62f, spreadDeg = 34f),
    ConfettiEmitter(originX = 0.50f, originY = 0.46f, angleDeg = -90f, spreadDeg = 62f),
    ConfettiEmitter(originX = 0.90f, originY = 0.66f, angleDeg = -118f, spreadDeg = 34f)
)

private fun buildParticles(seed: Int): List<ConfettiParticle> {
    val random = Random(seed)
    return List(ConfettiParticleCount) { index ->
        val emitter = ConfettiEmitters[index % ConfettiEmitters.size]
        val angle = (emitter.angleDeg + (random.nextFloat() - 0.5f) * 2f * emitter.spreadDeg) * (PI / 180.0)
        val speed = 0.55f + random.nextFloat() * 0.95f
        ConfettiParticle(
            originX = emitter.originX,
            originY = emitter.originY,
            vx = (cos(angle) * speed).toFloat(),
            vy = (sin(angle) * speed).toFloat(),
            size = 0.012f + random.nextFloat() * 0.014f,
            color = ConfettiColors[random.nextInt(ConfettiColors.size)],
            spin = (random.nextFloat() - 0.5f) * 720f,
            phase = random.nextFloat() * 6.28f,
            isCircle = random.nextInt(4) == 0
        )
    }
}

/**
 * One-shot confetti burst drawn on a Canvas. Changing [trigger] restarts it with a new random
 * layout. Particles launch from three emitters, slow down with air drag, fall under gravity,
 * tumble, and fade out over the last third of the animation.
 */
@Composable
fun ConfettiBurst(
    trigger: Int,
    modifier: Modifier = Modifier,
    onFinished: () -> Unit = {}
) {
    val particles = remember(trigger) { buildParticles(trigger) }
    val progress = remember(trigger) { Animatable(0f) }

    LaunchedEffect(trigger) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(ConfettiDurationMs, easing = LinearEasing))
        onFinished()
    }

    Canvas(modifier = modifier) {
        val p = progress.value
        if (p <= 0f || p >= 1f) return@Canvas
        val t = p * (ConfettiDurationMs / 1000f)
        val unit = size.minDimension
        val drag = (1f - exp(-DragK * t)) / DragK
        val fade = (1f - (p - 0.62f) / 0.38f).coerceIn(0f, 1f)

        particles.forEach { particle ->
            val x = particle.originX * size.width + particle.vx * unit * drag
            val y = particle.originY * size.height +
                particle.vy * unit * drag +
                0.5f * Gravity * unit * t * t
            val side = particle.size * unit
            val flutter = 0.45f + 0.55f * abs(sin(particle.phase + t * 6f))
            val center = Offset(x, y)

            rotate(degrees = particle.spin * t, pivot = center) {
                if (particle.isCircle) {
                    drawCircle(
                        color = particle.color.copy(alpha = fade),
                        radius = side * 0.5f,
                        center = center
                    )
                } else {
                    drawRect(
                        color = particle.color.copy(alpha = fade),
                        topLeft = Offset(x - side * 0.5f, y - side * 0.8f * flutter),
                        size = Size(side, side * 1.6f * flutter)
                    )
                }
            }
        }
    }
}
