package com.qanunnative.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.qanunnative.app.data.Theory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Synthesises a warm, plucked qanun-like tone and plays tones, chords and
 * melodic sequences. All playback is asynchronous and can be cut off by the
 * global stop button.
 */
class TonePlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private val lock = Any()
    private var activeTrack: AudioTrack? = null
    private val sampleRate = 44100

    fun playTone(midi: Double, durationMs: Int = 1100, volume: Float = 0.30f) {
        playChord(listOf(midi), durationMs, volume)
    }

    fun playChord(midis: List<Double>, durationMs: Int = 1100, volume: Float = 0.26f) {
        stop()
        job = scope.launch {
            runCatching {
                val pcm = synthChord(midis, durationMs, volume)
                playPcmBlocking(pcm, durationMs.toLong())
            }
        }
    }

    fun playInterval(rootMidi: Double, semitones: Int) {
        playChord(listOf(rootMidi, rootMidi + semitones), 1400, 0.25f)
    }

    fun playSequence(
        notes: List<Pair<Double, Double>>,
        bpm: Int,
        gapFactor: Double = 0.92,
        volume: Float = 0.24f
    ) {
        stop()
        job = scope.launch {
            runCatching {
                val beatMs = 60_000.0 / bpm.coerceIn(30, 300)
                for ((index, pair) in notes.withIndex()) {
                    if (!isActive) break
                    val (midi, beats) = pair
                    val duration = (beatMs * beats * gapFactor).toInt().coerceIn(70, 4000)
                    if (midi >= 0) {
                        val pcm = synthChord(listOf(midi), duration, volume)
                        playPcmBlocking(pcm, duration.toLong() + 18L)
                    } else {
                        delay(duration.toLong())
                    }
                    if (index == notes.lastIndex) break
                }
            }
        }
    }

    fun playScale(midis: List<Double>, bpm: Int = 88) {
        val list = midis.map { it to if (it == midis.last()) 1.8 else 0.62 }
        playSequence(list, bpm, 0.94, 0.25f)
    }

    fun playMelody(melody: List<Theory.MelodyNote>, bpm: Int = 92) {
        val list = melody.map { it.midi to it.beats }
        playSequence(list, bpm, 0.90, 0.26f)
    }

    fun stop() {
        job?.cancel()
        job = null
        synchronized(lock) {
            val track = activeTrack
            activeTrack = null
            if (track != null) {
                runCatching { track.pause() }
                runCatching { track.flush() }
                runCatching { track.release() }
            }
        }
    }

    fun release() {
        stop()
        scope.coroutineContext[Job]?.cancel()
    }

    private suspend fun playPcmBlocking(pcm: ShortArray, durationMs: Long) {
        if (pcm.isEmpty()) return
        val track = runCatching {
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
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        }.getOrNull() ?: return
        synchronized(lock) { activeTrack = track }
        try {
            val written = track.write(pcm, 0, pcm.size)
            if (written > 0) {
                track.play()
                delay(durationMs.coerceAtLeast(30))
            }
        } finally {
            synchronized(lock) {
                if (activeTrack === track) activeTrack = null
            }
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    private fun synthChord(midis: List<Double>, durationMs: Int, volume: Float): ShortArray {
        val safeDuration = durationMs.coerceIn(40, 6000)
        val samples = (sampleRate * safeDuration / 1000.0).toInt().coerceAtLeast(64)
        val out = ShortArray(samples)
        val active = midis.filter { it > 0 }
        if (active.isEmpty()) return out
        val perVoice = 1.0 / active.size.toDouble()
        for (i in 0 until samples) {
            val t = i.toDouble() / sampleRate
            var value = 0.0
            for (midi in active) {
                val freq = Theory.frequencyForMidi(midi)
                val attack = min(1.0, t / 0.012)
                val decay = exp(-2.8 * t / (safeDuration / 1000.0))
                val envelope = attack * decay
                value += perVoice * envelope * (
                    0.72 * sin(2.0 * PI * freq * t) +
                        0.19 * sin(4.0 * PI * freq * t + 0.2) +
                        0.07 * sin(6.0 * PI * freq * t + 0.4)
                    )
            }
            out[i] = (value * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return out
    }
}
