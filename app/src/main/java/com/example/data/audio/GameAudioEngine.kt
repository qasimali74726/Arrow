package com.example.data.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class GameAudioEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var musicJob: Job? = null

    @Volatile
    var musicEnabled: Boolean = true
        private set

    @Volatile
    var musicVolume: Float = 0.55f
        private set

    @Volatile
    var sfxEnabled: Boolean = true
        private set

    @Volatile
    var sfxVolume: Float = 0.8f
        private set

    fun updateSettings(
        musicEnabled: Boolean,
        musicVolume: Float,
        sfxEnabled: Boolean,
        sfxVolume: Float
    ) {
        val wasMusicEnabled = this.musicEnabled
        this.musicEnabled = musicEnabled
        this.musicVolume = musicVolume.coerceIn(0f, 1f)
        this.sfxEnabled = sfxEnabled
        this.sfxVolume = sfxVolume.coerceIn(0f, 1f)

        if (musicEnabled && !wasMusicEnabled) {
            startMusic()
        } else if (!musicEnabled) {
            stopMusic()
        }
    }

    fun startMusic() {
        if (!musicEnabled || musicJob?.isActive == true) return
        musicJob = scope.launch {
            delay(500L)
            if (!isActive || !musicEnabled) return@launch
            val sampleRate = 22050
            val notesHz = doubleArrayOf(
                220.0, 261.63, 329.63, 392.0,
                293.66, 349.23, 440.0, 523.25,
                246.94, 329.63, 392.0, 493.88,
                220.0, 261.63, 329.63, 440.0
            )
            val noteDurationSec = 0.42
            val samplesPerNote = (sampleRate * noteDurationSec).toInt()
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(samplesPerNote * 2)

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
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
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Throwable) {
                return@launch
            }

            try {
                track.play()
                var step = 0
                val buffer = ShortArray(samplesPerNote)
                while (isActive && musicEnabled) {
                    val freq = notesHz[step % notesHz.size]
                    val subFreq = freq * 0.5
                    val vol = musicVolume * 0.22f
                    for (i in 0 until samplesPerNote) {
                        val t = i.toDouble() / sampleRate
                        val env = sin(PI * i / samplesPerNote) * exp(-2.2 * t)
                        val wave = sin(2.0 * PI * freq * t) * 0.65 + sin(2.0 * PI * subFreq * t) * 0.35
                        buffer[i] = (wave * env * vol * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                    track.write(buffer, 0, buffer.size)
                    step++
                    delay(10)
                }
            } catch (_: Throwable) {
                // Audio device unavailable in headless/test runtime
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun stopMusic() {
        musicJob?.cancel()
        musicJob = null
    }

    fun playLaunch(combo: Int = 1) {
        if (!sfxEnabled) return
        val base = 440.0 + (combo.coerceAtMost(8) * 55.0)
        playTone(startFreq = base, endFreq = base * 1.45, durationMs = 110)
    }

    fun playBlocked() {
        if (!sfxEnabled) return
        playTone(startFreq = 165.0, endFreq = 110.0, durationMs = 120)
    }

    fun playVictory() {
        if (!sfxEnabled) return
        scope.launch {
            playToneSync(523.25, 523.25, 90)
            playToneSync(659.25, 659.25, 90)
            playToneSync(783.99, 1046.5, 220)
        }
    }

    fun playCoin() {
        if (!sfxEnabled) return
        scope.launch {
            playToneSync(880.0, 880.0, 65)
            playToneSync(1174.66, 1174.66, 110)
        }
    }

    private fun playTone(startFreq: Double, endFreq: Double, durationMs: Int) {
        scope.launch {
            playToneSync(startFreq, endFreq, durationMs)
        }
    }

    private fun playToneSync(startFreq: Double, endFreq: Double, durationMs: Int) {
        val sampleRate = 22050
        val count = (sampleRate * durationMs / 1000).coerceAtLeast(100)
        val samples = ShortArray(count)
        val vol = sfxVolume * 0.32f
        var phase = 0.0
        for (i in 0 until count) {
            val progress = i.toDouble() / count
            val freq = startFreq + (endFreq - startFreq) * progress
            val env = (1.0 - progress) * sin(PI * progress.coerceAtLeast(0.02))
            phase += 2.0 * PI * freq / sampleRate
            samples[i] = (sin(phase) * env * vol * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        try {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(samples, 0, samples.size)
            track.play()
            Thread.sleep(durationMs.toLong() + 30L)
            track.stop()
            track.release()
        } catch (_: Throwable) {
        }
    }
}
