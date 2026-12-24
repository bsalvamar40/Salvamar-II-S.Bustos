package com.example.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Synthesizes crisp, zero-latency World Taekwondo tournament audio effects using AudioTrack PCM
 * waveforms (with ToneGenerator fallback) alongside tactile haptic alert patterns.
 */
class MatchFeedbackManager(context: Context) {
    private val appContext = context.applicationContext
    private val audioScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val vibrator: Vibrator? by lazy {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Exception) {
            null
        }
    }

    private var toneGenerator: ToneGenerator? = null

    private fun getToneGenerator(): ToneGenerator? {
        if (toneGenerator == null) {
            toneGenerator = try {
                ToneGenerator(AudioManager.STREAM_MUSIC, 90)
            } catch (_: Exception) {
                null
            }
        }
        return toneGenerator
    }

    fun onScore(sound: Boolean, haptics: Boolean) {
        if (sound) {
            playSynthesized(
                segments = listOf(ToneSegment(freqHz = 920.0, durationMs = 65, volume = 0.45f)),
                fallbackTone = ToneGenerator.TONE_PROP_BEEP,
                fallbackMs = 65,
            )
        }
        if (haptics) vibrateOneShot(28L)
    }

    /** Crisp arena start chime / referee whistle burst for Si-jak (round start). */
    fun onRoundStart(sound: Boolean, haptics: Boolean) {
        if (sound) {
            playSynthesized(
                segments = listOf(
                    ToneSegment(freqHz = 784.0, secondaryFreqHz = 1175.0, durationMs = 110, volume = 0.6f),
                    ToneSegment(freqHz = 0.0, durationMs = 40, volume = 0f),
                    ToneSegment(freqHz = 1046.5, secondaryFreqHz = 1568.0, durationMs = 260, volume = 0.7f),
                ),
                fallbackTone = ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD,
                fallbackMs = 260,
            )
        }
        if (haptics) vibrateWaveform(longArrayOf(0, 75, 45, 130))
    }

    /** Short clean chirp for Gye-sok (resume match). */
    fun onResume(sound: Boolean, haptics: Boolean) {
        if (sound) {
            playSynthesized(
                segments = listOf(ToneSegment(freqHz = 988.0, durationMs = 110, volume = 0.55f)),
                fallbackTone = ToneGenerator.TONE_PROP_ACK,
                fallbackMs = 100,
            )
        }
        if (haptics) vibrateOneShot(45L)
    }

    /** Descending double cue for Kal-yeo (pause match). */
    fun onPause(sound: Boolean, haptics: Boolean) {
        if (sound) {
            playSynthesized(
                segments = listOf(
                    ToneSegment(freqHz = 740.0, durationMs = 70, volume = 0.45f),
                    ToneSegment(freqHz = 0.0, durationMs = 30, volume = 0f),
                    ToneSegment(freqHz = 554.0, durationMs = 100, volume = 0.45f),
                ),
                fallbackTone = ToneGenerator.TONE_PROP_NACK,
                fallbackMs = 120,
            )
        }
        if (haptics) vibrateWaveform(longArrayOf(0, 40, 30, 50))
    }

    /** Urgent double-pulse stadium warning beep upon entering the final 10 seconds. */
    fun onFinalTenSecondEntry(sound: Boolean, haptics: Boolean) {
        if (sound) {
            playSynthesized(
                segments = listOf(
                    ToneSegment(freqHz = 1046.5, secondaryFreqHz = 1318.5, durationMs = 130, volume = 0.72f, harmonic = true),
                    ToneSegment(freqHz = 0.0, durationMs = 70, volume = 0f),
                    ToneSegment(freqHz = 1046.5, secondaryFreqHz = 1318.5, durationMs = 180, volume = 0.78f, harmonic = true),
                ),
                fallbackTone = ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD,
                fallbackMs = 240,
            )
        }
        if (haptics) vibrateWaveform(longArrayOf(0, 110, 60, 150))
    }

    /** Crisp countdown tick for seconds 5..1. */
    fun onSecondTickWarning(sound: Boolean, haptics: Boolean) {
        if (sound) {
            playSynthesized(
                segments = listOf(ToneSegment(freqHz = 1175.0, durationMs = 55, volume = 0.48f)),
                fallbackTone = ToneGenerator.TONE_PROP_BEEP2,
                fallbackMs = 50,
            )
        }
        if (haptics) vibrateOneShot(22L)
    }

    /** Distinct referee buzzer for Gam-jeom (+1 pt) and dramatic double-klaxon for final-10s (+2 pts). */
    fun onGamJeom(isTwoPointPenalty: Boolean, sound: Boolean, haptics: Boolean) {
        if (sound) {
            if (isTwoPointPenalty) {
                playSynthesized(
                    segments = listOf(
                        ToneSegment(freqHz = 262.0, secondaryFreqHz = 392.0, durationMs = 170, volume = 0.85f, harsh = true),
                        ToneSegment(freqHz = 0.0, durationMs = 65, volume = 0f),
                        ToneSegment(freqHz = 247.0, secondaryFreqHz = 370.0, durationMs = 280, volume = 0.9f, harsh = true),
                    ),
                    fallbackTone = ToneGenerator.TONE_SUP_ERROR,
                    fallbackMs = 300,
                )
            } else {
                playSynthesized(
                    segments = listOf(
                        ToneSegment(freqHz = 311.0, secondaryFreqHz = 415.0, durationMs = 180, volume = 0.7f, harsh = true),
                    ),
                    fallbackTone = ToneGenerator.TONE_PROP_NACK,
                    fallbackMs = 170,
                )
            }
        }
        if (haptics) {
            if (isTwoPointPenalty) {
                vibrateWaveform(longArrayOf(0, 90, 50, 90, 50, 140))
            } else {
                vibrateWaveform(longArrayOf(0, 75, 45, 75))
            }
        }
    }

    /** Deep resonant arena horn signaling round end or automatic stoppage (PTG / PUN). */
    fun onRoundEndHorn(sound: Boolean, haptics: Boolean) {
        if (sound) {
            playSynthesized(
                segments = listOf(
                    ToneSegment(
                        freqHz = 220.0,
                        secondaryFreqHz = 330.0,
                        durationMs = 640,
                        volume = 0.88f,
                        harsh = true,
                        harmonic = true,
                    ),
                ),
                fallbackTone = ToneGenerator.TONE_CDMA_ABBR_ALERT,
                fallbackMs = 600,
            )
        }
        if (haptics) vibrateWaveform(longArrayOf(0, 260, 80, 260))
    }

    fun release() {
        audioScope.cancel()
        try {
            toneGenerator?.release()
        } catch (_: Exception) {
        }
        toneGenerator = null
    }

    private data class ToneSegment(
        val freqHz: Double,
        val secondaryFreqHz: Double = 0.0,
        val durationMs: Int,
        val volume: Float,
        val harsh: Boolean = false,
        val harmonic: Boolean = false,
    )

    private fun playSynthesized(
        segments: List<ToneSegment>,
        fallbackTone: Int,
        fallbackMs: Int,
    ) {
        audioScope.launch {
            val sampleRate = 22050
            val totalSamples = segments.sumOf { (sampleRate * it.durationMs) / 1000 }
            if (totalSamples <= 0) return@launch

            val pcm = ShortArray(totalSamples)
            var writeIndex = 0
            for (seg in segments) {
                val count = (sampleRate * seg.durationMs) / 1000
                val fadeSamples = (count * 0.08).toInt().coerceAtLeast(1)
                for (i in 0 until count) {
                    if (writeIndex >= pcm.size) break
                    if (seg.freqHz <= 0.0 || seg.volume <= 0f) {
                        pcm[writeIndex++] = 0
                        continue
                    }
                    val t = i.toDouble() / sampleRate.toDouble()
                    var wave = sin(2.0 * PI * seg.freqHz * t)
                    if (seg.secondaryFreqHz > 0.0) {
                        wave = (wave + 0.65 * sin(2.0 * PI * seg.secondaryFreqHz * t)) / 1.65
                    }
                    if (seg.harmonic) {
                        wave = (wave + 0.35 * sin(2.0 * PI * seg.freqHz * 2.0 * t)) / 1.35
                    }
                    if (seg.harsh) {
                        // Gentle odd-harmonic clipping for authentic arena horn / buzzer texture
                        wave = (wave * 1.45).coerceIn(-1.0, 1.0)
                    }
                    val env = when {
                        i < fadeSamples -> i.toFloat() / fadeSamples.toFloat()
                        i > count - fadeSamples -> (count - i).toFloat() / fadeSamples.toFloat()
                        else -> 1f
                    }.coerceIn(0f, 1f)
                    val sample = (wave * seg.volume * env * Short.MAX_VALUE).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    pcm[writeIndex++] = sample.toShort()
                }
            }

            try {
                val bufferBytes = pcm.size * 2
                val audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(bufferBytes.coerceAtLeast(2048))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                audioTrack.write(pcm, 0, pcm.size)
                audioTrack.play()
                val sleepMs = segments.sumOf { it.durationMs }.toLong() + 120L
                kotlinx.coroutines.delay(sleepMs)
                audioTrack.stop()
                audioTrack.release()
            } catch (_: Exception) {
                playFallbackTone(fallbackTone, fallbackMs)
            }
        }
    }

    private fun playFallbackTone(type: Int, durationMs: Int) {
        try {
            getToneGenerator()?.startTone(type, durationMs)
        } catch (_: Exception) {
        }
    }

    private fun vibrateOneShot(durationMs: Long) {
        try {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
        } catch (_: Exception) {
        }
    }

    private fun vibrateWaveform(timings: LongArray) {
        try {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createWaveform(timings, -1))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(timings, -1)
            }
        } catch (_: Exception) {
        }
    }
}
