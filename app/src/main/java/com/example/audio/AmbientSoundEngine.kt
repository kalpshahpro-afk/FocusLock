package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Real-time procedural ambient sound synthesizer using Android AudioTrack on a background coroutine.
 * Generates Rain, Brown Noise, and White Noise with zero external audio asset files.
 */
class AmbientSoundEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playbackJob: Job? = null

    @Volatile private var rainEnabled: Boolean = false
    @Volatile private var brownEnabled: Boolean = false
    @Volatile private var whiteEnabled: Boolean = false
    @Volatile private var masterVolume: Float = 0.6f

    private val sampleRate = 44100

    fun updateState(
        rain: Boolean,
        brown: Boolean,
        white: Boolean,
        volume: Float
    ) {
        rainEnabled = rain
        brownEnabled = brown
        whiteEnabled = white
        masterVolume = volume.coerceIn(0f, 1f)

        val anyActive = rain || brown || white
        if (anyActive && playbackJob?.isActive != true) {
            startSynthesis()
        } else if (!anyActive) {
            stopSynthesis()
        }
    }

    private fun startSynthesis() {
        playbackJob?.cancel()
        playbackJob = scope.launch {
            val minBufferBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val audioTrack = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBufferBytes * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Throwable) {
                return@launch
            }

            if (audioTrack.state != AudioTrack.STATE_INITIALIZED) {
                audioTrack.release()
                return@launch
            }

            val chunkSize = 2048
            val pcmBuffer = ShortArray(chunkSize)
            val random = Random(System.nanoTime())

            // Filter states
            var prevWhite = 0f
            var brownState = 0f
            // Paul Kellet pink-noise states for realistic soft rainfall bed
            var b0 = 0f
            var b1 = 0f
            var b2 = 0f
            var rainLp = 0f
            var dropEnv = 0f
            var dropFreq = 1800f
            var dropPhase = 0f
            var lfoPhase = 0.0
            var smoothedGain = 0f

            try {
                audioTrack.play()
                while (isActive && (rainEnabled || brownEnabled || whiteEnabled)) {
                    val targetRain = rainEnabled
                    val targetBrown = brownEnabled
                    val targetWhite = whiteEnabled
                    val targetVol = masterVolume

                    val activeCount = (if (targetRain) 1 else 0) +
                        (if (targetBrown) 1 else 0) +
                        (if (targetWhite) 1 else 0)
                    val mixScale = if (activeCount > 1) 1f / (1f + (activeCount - 1) * 0.45f) else 1f

                    for (i in 0 until chunkSize) {
                        val rawWhite = random.nextFloat() * 2f - 1f
                        var mixed = 0f

                        if (targetWhite) {
                            // Gently softened white noise to avoid harsh treble fatigue
                            val softWhite = 0.62f * rawWhite + 0.38f * prevWhite
                            prevWhite = softWhite
                            mixed += softWhite * 0.24f
                        }

                        if (targetBrown) {
                            val w = random.nextFloat() * 2f - 1f
                            brownState = (brownState + 0.022f * w) / 1.022f
                            mixed += (brownState * 3.4f).coerceIn(-1f, 1f) * 0.52f
                        }

                        if (targetRain) {
                            val w = random.nextFloat() * 2f - 1f
                            b0 = 0.99765f * b0 + w * 0.0990460f
                            b1 = 0.96300f * b1 + w * 0.2965164f
                            b2 = 0.57000f * b2 + w * 1.0526913f
                            val pink = (b0 + b1 + b2 + w * 0.1848f) * 0.11f

                            // Band-shape pink noise for steady soothing rainfall
                            rainLp += 0.28f * (pink - rainLp)
                            val rainBed = rainLp * (0.86f + 0.14f * sin(lfoPhase).toFloat())
                            lfoPhase += (2.0 * PI * 0.11) / sampleRate
                            if (lfoPhase > 2.0 * PI) lfoPhase -= 2.0 * PI

                            // Subtle organic raindrop impulses
                            if (dropEnv < 0.002f && random.nextFloat() < 0.00055f) {
                                dropEnv = 0.16f + random.nextFloat() * 0.18f
                                dropFreq = 1200f + random.nextFloat() * 2200f
                                dropPhase = 0f
                            }
                            var dropSample = 0f
                            if (dropEnv > 0.001f) {
                                dropSample = sin(dropPhase) * dropEnv
                                dropPhase += (2.0 * PI * dropFreq / sampleRate).toFloat()
                                dropEnv *= 0.9935f
                            }

                            mixed += (rainBed * 1.15f + dropSample * 0.28f)
                        }

                        // Smooth volume ramp to prevent clicks on slider or toggle transitions
                        smoothedGain += (targetVol - smoothedGain) * 0.0025f
                        val scaled = mixed * mixScale * smoothedGain
                        // Soft saturation limiter
                        val limited = scaled / (1f + abs(scaled) * 0.35f)
                        pcmBuffer[i] = (limited * Short.MAX_VALUE)
                            .toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            .toShort()
                    }

                    val written = audioTrack.write(pcmBuffer, 0, chunkSize)
                    if (written < 0) break
                }
            } finally {
                try {
                    audioTrack.pause()
                    audioTrack.flush()
                } catch (_: Throwable) {
                    // Ignore release edge cases
                }
                audioTrack.release()
            }
        }
    }

    fun stopSynthesis() {
        rainEnabled = false
        brownEnabled = false
        whiteEnabled = false
        playbackJob?.cancel()
        playbackJob = null
    }

    fun release() {
        stopSynthesis()
        scope.cancel()
    }
}
