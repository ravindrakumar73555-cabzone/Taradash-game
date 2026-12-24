package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class MusicTrack(val bpm: Int) {
    MENU(112),
    SUNNY_MEADOW(126),
    CORAL_LAGOON(134),
    STARLIGHT_CITADEL(144)
}

enum class SfxType {
    DASH,
    WALL_BUMP,
    GEM,
    SWITCH,
    PORTAL_OPEN,
    TELEPORT,
    RICOCHET,
    CRACK,
    HURT,
    VICTORY,
    POP,
    CRATE_PUSH
}

/**
 * Pure-Kotlin real-time PCM synthesizer producing catchy looping arcade melodies
 * and punchy low-latency sound effects with zero external audio assets.
 */
class SoundEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var musicEnabled = true

    @Volatile
    private var sfxEnabled = true

    @Volatile
    private var activeTrack: MusicTrack = MusicTrack.MENU

    @Volatile
    private var isForeground = true

    private var musicJob: Job? = null
    private var currentAudioTrack: AudioTrack? = null

    fun setPreferences(music: Boolean, sfx: Boolean) {
        musicEnabled = music
        sfxEnabled = sfx
        updateMusicPlayback()
    }

    fun setForeground(foreground: Boolean) {
        isForeground = foreground
        updateMusicPlayback()
    }

    fun setTrack(track: MusicTrack) {
        if (activeTrack == track) return
        activeTrack = track
        if (musicEnabled && isForeground) {
            restartMusic()
        }
    }

    fun startMusic() {
        updateMusicPlayback()
    }

    fun release() {
        stopMusic()
    }

    private fun updateMusicPlayback() {
        if (musicEnabled && isForeground) {
            if (musicJob?.isActive != true) {
                restartMusic()
            }
        } else {
            stopMusic()
        }
    }

    private fun restartMusic() {
        stopMusic()
        val track = activeTrack
        musicJob = scope.launch {
            var audioTrack: AudioTrack? = null
            try {
                val loopSamples = renderLoop(track)
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)

                audioTrack = AudioTrack.Builder()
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

                currentAudioTrack = audioTrack
                audioTrack.play()

                val chunkSize = 2048
                var offset = 0
                while (isActive && musicEnabled && isForeground) {
                    val count = minOf(chunkSize, loopSamples.size - offset)
                    val written = audioTrack.write(loopSamples, offset, count)
                    if (written < 0) break
                    offset += count
                    if (offset >= loopSamples.size) offset = 0
                }
            } catch (e: Exception) {
                Log.w(TAG, "Music playback interrupted: ${e.message}")
            } finally {
                try {
                    audioTrack?.stop()
                    audioTrack?.release()
                } catch (_: Exception) {
                }
                if (currentAudioTrack === audioTrack) {
                    currentAudioTrack = null
                }
            }
        }
    }

    private fun stopMusic() {
        val job = musicJob
        musicJob = null
        job?.cancel()
        val track = currentAudioTrack
        currentAudioTrack = null
        try {
            track?.pause()
            track?.flush()
            track?.release()
        } catch (_: Exception) {
        }
    }

    fun playSfx(type: SfxType, combo: Int = 1) {
        if (!sfxEnabled || !isForeground) return
        scope.launch {
            var track: AudioTrack? = null
            try {
                val samples = renderSfx(type, combo.coerceIn(1, 8))
                val byteSize = samples.size * 2
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(byteSize)

                track = AudioTrack.Builder()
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
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(samples, 0, samples.size)
                track.play()
                val durationMs = (samples.size * 1000L) / sampleRate + 60L
                kotlinx.coroutines.delay(durationMs)
            } catch (e: Exception) {
                Log.w(TAG, "SFX playback error: ${e.message}")
            } finally {
                try {
                    track?.stop()
                    track?.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun midiToHz(midi: Int): Double = 440.0 * Math.pow(2.0, (midi - 69) / 12.0)

    private fun renderLoop(track: MusicTrack): ShortArray {
        val stepsPerBeat = 2 // eighth-note grid
        val totalSteps = 32 // 4 bars of 4/4 in 8th notes
        val stepSec = 60.0 / (track.bpm * stepsPerBeat)
        val totalSamples = (totalSteps * stepSec * sampleRate).toInt()
        val mix = DoubleArray(totalSamples)

        val melody: IntArray
        val bass: IntArray
        val arp: IntArray
        val leadBright: Double

        when (track) {
            MusicTrack.MENU -> {
                // Dreamy joyful C major pentatonic twinkle
                melody = intArrayOf(
                    72, 0, 76, 79, 81, 0, 79, 76,
                    74, 0, 76, 79, 76, 0, 72, 0,
                    69, 0, 72, 76, 79, 0, 76, 72,
                    74, 76, 79, 0, 76, 74, 72, 0
                )
                bass = intArrayOf(
                    48, 0, 0, 0, 48, 0, 55, 0,
                    50, 0, 0, 0, 55, 0, 43, 0,
                    45, 0, 0, 0, 52, 0, 45, 0,
                    53, 0, 0, 0, 55, 0, 48, 0
                )
                arp = intArrayOf(
                    60, 64, 67, 72, 60, 64, 67, 72,
                    62, 65, 69, 74, 59, 62, 67, 71,
                    57, 60, 64, 69, 57, 60, 64, 69,
                    53, 57, 60, 65, 55, 59, 62, 67
                )
                leadBright = 0.25
            }

            MusicTrack.SUNNY_MEADOW -> {
                // Bouncy upbeat marimba-chiptune adventure
                melody = intArrayOf(
                    72, 76, 79, 0, 76, 79, 84, 0,
                    81, 79, 76, 74, 76, 0, 72, 0,
                    74, 77, 81, 0, 83, 81, 79, 76,
                    77, 79, 81, 83, 84, 0, 79, 0
                )
                bass = intArrayOf(
                    48, 0, 55, 0, 48, 0, 55, 0,
                    45, 0, 52, 0, 45, 0, 52, 0,
                    53, 0, 48, 0, 53, 0, 48, 0,
                    55, 0, 50, 0, 55, 0, 43, 0
                )
                arp = intArrayOf(
                    60, 64, 67, 72, 67, 64, 60, 67,
                    57, 60, 64, 69, 64, 60, 57, 64,
                    65, 69, 72, 77, 72, 69, 65, 72,
                    67, 71, 74, 79, 74, 71, 67, 71
                )
                leadBright = 0.45
            }

            MusicTrack.CORAL_LAGOON -> {
                // Tropical steel-drum groove in F major / Lydian sparkle
                melody = intArrayOf(
                    77, 0, 81, 84, 86, 0, 84, 81,
                    79, 81, 83, 0, 81, 79, 77, 0,
                    74, 77, 81, 0, 84, 81, 79, 0,
                    77, 79, 81, 84, 86, 84, 81, 0
                )
                bass = intArrayOf(
                    53, 0, 0, 53, 48, 0, 53, 0,
                    55, 0, 0, 55, 50, 0, 55, 0,
                    50, 0, 0, 50, 57, 0, 50, 0,
                    48, 0, 55, 0, 52, 0, 48, 0
                )
                arp = intArrayOf(
                    65, 69, 72, 77, 65, 72, 69, 77,
                    67, 71, 74, 79, 67, 74, 71, 79,
                    62, 65, 69, 74, 62, 69, 65, 74,
                    60, 64, 67, 72, 64, 67, 72, 76
                )
                leadBright = 0.55
            }

            MusicTrack.STARLIGHT_CITADEL -> {
                // Energetic A-minor heroic synth-arcade bop
                melody = intArrayOf(
                    81, 0, 76, 81, 84, 83, 81, 76,
                    79, 0, 74, 79, 83, 81, 79, 74,
                    77, 0, 72, 77, 81, 79, 77, 72,
                    76, 79, 80, 83, 88, 0, 84, 83
                )
                bass = intArrayOf(
                    45, 45, 0, 45, 52, 45, 0, 45,
                    43, 43, 0, 43, 50, 43, 0, 43,
                    41, 41, 0, 41, 48, 41, 0, 41,
                    40, 40, 0, 47, 52, 0, 47, 40
                )
                arp = intArrayOf(
                    69, 72, 76, 81, 76, 72, 69, 76,
                    67, 71, 74, 79, 74, 71, 67, 74,
                    65, 69, 72, 77, 72, 69, 65, 72,
                    64, 68, 71, 76, 71, 68, 64, 71
                )
                leadBright = 0.7
            }
        }

        val rand = Random(track.ordinal * 97 + 13)
        for (step in 0 until totalSteps) {
            val startIdx = (step * stepSec * sampleRate).toInt()
            val maxLen = minOf((stepSec * 1.45 * sampleRate).toInt(), totalSamples - startIdx)
            val mNote = melody[step]
            if (mNote > 0) {
                val freq = midiToHz(mNote)
                for (i in 0 until maxLen) {
                    val t = i.toDouble() / sampleRate
                    val env = exp(-t * 6.5) * (1.0 - exp(-t * 180.0))
                    val fundamental = sin(2.0 * PI * freq * t)
                    val overtone = sin(4.0 * PI * freq * t) * 0.35 + sin(6.0 * PI * freq * t) * 0.12 * leadBright
                    val tri = (2.0 / PI) * kotlin.math.asin(sin(2.0 * PI * freq * t))
                    val wave = fundamental * (1.0 - leadBright * 0.4) + tri * (leadBright * 0.4) + overtone
                    mix[startIdx + i] += wave * env * 0.22
                }
            }

            val bNote = bass[step]
            if (bNote > 0) {
                val freq = midiToHz(bNote)
                val bLen = minOf((stepSec * 1.3 * sampleRate).toInt(), totalSamples - startIdx)
                for (i in 0 until bLen) {
                    val t = i.toDouble() / sampleRate
                    val env = exp(-t * 5.2) * (1.0 - exp(-t * 120.0))
                    val wave = sin(2.0 * PI * freq * t) * 0.8 + sin(4.0 * PI * freq * t) * 0.22
                    mix[startIdx + i] += wave * env * 0.24
                }
            }

            val aNote = arp[step]
            if (aNote > 0 && track != MusicTrack.MENU || (aNote > 0 && step % 2 == 0)) {
                val freq = midiToHz(aNote)
                val aLen = minOf((stepSec * 0.85 * sampleRate).toInt(), totalSamples - startIdx)
                for (i in 0 until aLen) {
                    val t = i.toDouble() / sampleRate
                    val env = exp(-t * 14.0) * (1.0 - exp(-t * 250.0))
                    mix[startIdx + i] += sin(2.0 * PI * freq * t) * env * 0.085
                }
            }

            // Light bouncy kick on beats 1 & 3 (steps 0, 4, 8, ...)
            if (step % 4 == 0 && track != MusicTrack.MENU) {
                val kLen = minOf((0.11 * sampleRate).toInt(), totalSamples - startIdx)
                var phase = 0.0
                for (i in 0 until kLen) {
                    val t = i.toDouble() / sampleRate
                    val f = 135.0 * exp(-t * 26.0) + 46.0
                    phase += 2.0 * PI * f / sampleRate
                    mix[startIdx + i] += sin(phase) * exp(-t * 22.0) * 0.22
                }
            }

            // Crisp hi-hat shaker on offbeats
            if (step % 2 == 1 && track != MusicTrack.MENU) {
                val hLen = minOf((0.035 * sampleRate).toInt(), totalSamples - startIdx)
                for (i in 0 until hLen) {
                    val t = i.toDouble() / sampleRate
                    val noise = rand.nextDouble() * 2.0 - 1.0
                    mix[startIdx + i] += noise * exp(-t * 95.0) * 0.045
                }
            }
        }

        val pcm = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            val clamped = mix[i].coerceIn(-0.92, 0.92)
            pcm[i] = (clamped * 24000.0).toInt().toShort()
        }
        return pcm
    }

    private fun renderSfx(type: SfxType, combo: Int): ShortArray {
        val rand = Random(type.ordinal * 31 + combo)
        return when (type) {
            SfxType.DASH -> {
                val n = (0.11 * sampleRate).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val f = 220.0 + t * 1800.0
                    val env = (1.0 - t / 0.11).coerceAtLeast(0.0)
                    val s = sin(2.0 * PI * f * t) * 0.35 + (rand.nextDouble() * 2.0 - 1.0) * 0.22
                    (s * env * 18000).toInt().toShort()
                }
            }

            SfxType.WALL_BUMP -> {
                val n = (0.09 * sampleRate).toInt()
                var phase = 0.0
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    phase += 2.0 * PI * (150.0 * exp(-t * 18.0) + 55.0) / sampleRate
                    (sin(phase) * exp(-t * 32.0) * 20000).toInt().toShort()
                }
            }

            SfxType.GEM -> {
                val n = (0.18 * sampleRate).toInt()
                val baseMidi = 72 + (combo - 1) * 2
                val f1 = midiToHz(baseMidi)
                val f2 = midiToHz(baseMidi + 4)
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val f = if (t < 0.055) f1 else f2
                    val env = exp(-t * 15.0)
                    val s = sin(2.0 * PI * f * t) * 0.75 + sin(4.0 * PI * f * t) * 0.25
                    (s * env * 22000).toInt().toShort()
                }
            }

            SfxType.SWITCH -> {
                val n = (0.12 * sampleRate).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val f = if (t < 0.04) 440.0 else 660.0
                    (sin(2.0 * PI * f * t) * exp(-t * 20.0) * 18000).toInt().toShort()
                }
            }

            SfxType.PORTAL_OPEN -> {
                val notes = intArrayOf(60, 64, 67, 72, 76, 84)
                val noteLen = (0.065 * sampleRate).toInt()
                ShortArray(notes.size * noteLen) { idx ->
                    val noteIdx = idx / noteLen
                    val localT = (idx % noteLen).toDouble() / sampleRate
                    val f = midiToHz(notes[noteIdx])
                    val env = exp(-localT * 10.0)
                    ((sin(2.0 * PI * f * localT) + 0.3 * sin(4.0 * PI * f * localT)) * env * 15000).toInt().toShort()
                }
            }

            SfxType.TELEPORT -> {
                val n = (0.20 * sampleRate).toInt()
                var phase = 0.0
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val f = 320.0 + 780.0 * sin(t * 40.0) + t * 1400.0
                    phase += 2.0 * PI * f / sampleRate
                    (sin(phase) * exp(-t * 9.0) * 16000).toInt().toShort()
                }
            }

            SfxType.RICOCHET -> {
                val n = (0.11 * sampleRate).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val f = 980.0 - t * 3200.0
                    (sin(2.0 * PI * f.coerceAtLeast(300.0) * t) * exp(-t * 24.0) * 19000).toInt().toShort()
                }
            }

            SfxType.CRACK -> {
                val n = (0.10 * sampleRate).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val s = (rand.nextDouble() * 2.0 - 1.0) * 0.7 + sin(2.0 * PI * 180.0 * t) * 0.3
                    (s * exp(-t * 36.0) * 17000).toInt().toShort()
                }
            }

            SfxType.CRATE_PUSH -> {
                val n = (0.09 * sampleRate).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val s = sin(2.0 * PI * 140.0 * t) * 0.65 + (rand.nextDouble() * 2.0 - 1.0) * 0.25
                    (s * exp(-t * 28.0) * 16000).toInt().toShort()
                }
            }

            SfxType.HURT -> {
                val n = (0.28 * sampleRate).toInt()
                var phase = 0.0
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val f = 320.0 * exp(-t * 5.0) + 60.0
                    phase += 2.0 * PI * f / sampleRate
                    val s = (if (sin(phase) > 0) 0.6 else -0.6) + (rand.nextDouble() * 2.0 - 1.0) * 0.15
                    (s * exp(-t * 8.0) * 17000).toInt().toShort()
                }
            }

            SfxType.VICTORY -> {
                val notes = intArrayOf(60, 64, 67, 72, 76, 79, 84)
                val durations = doubleArrayOf(0.08, 0.08, 0.08, 0.10, 0.10, 0.12, 0.34)
                val total = (durations.sum() * sampleRate).toInt()
                val out = ShortArray(total)
                var cursor = 0
                for (k in notes.indices) {
                    val len = (durations[k] * sampleRate).toInt()
                    val f = midiToHz(notes[k])
                    for (i in 0 until len) {
                        if (cursor + i >= total) break
                        val t = i.toDouble() / sampleRate
                        val env = exp(-t * (if (k == notes.lastIndex) 4.0 else 9.0))
                        val w = sin(2.0 * PI * f * t) * 0.7 + sin(4.0 * PI * f * t) * 0.25
                        out[cursor + i] = (w * env * 21000).toInt().toShort()
                    }
                    cursor += len
                }
                out
            }

            SfxType.POP -> {
                val n = (0.06 * sampleRate).toInt()
                ShortArray(n) { i ->
                    val t = i.toDouble() / sampleRate
                    val f = 520.0 + t * 2800.0
                    (sin(2.0 * PI * f * t) * exp(-t * 42.0) * 15000).toInt().toShort()
                }
            }
        }
    }

    private companion object {
        const val TAG = "SoundEngine"
    }
}
