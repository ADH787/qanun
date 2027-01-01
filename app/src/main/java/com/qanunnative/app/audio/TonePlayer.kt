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
import kotlin.math.roundToInt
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
        volume: Float = 0.24f,
        speed: Float = 1f,
        loop: Boolean = false,
    ) {
        stop()
        job = scope.launch {
            runCatching {
                val beatMs = 60_000.0 / (bpm.coerceIn(30, 300) * speed.coerceIn(0.4f, 2f))
                do {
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
                } while (loop && isActive)
            }
        }
    }

    fun playScale(midis: List<Double>, bpm: Int = 88) {
        val list = midis.map { it to if (it == midis.last()) 1.8 else 0.62 }
        playSequence(list, bpm, 0.94, 0.25f)
    }

    fun playMelody(
        melody: List<Theory.MelodyNote>,
        bpm: Int = 92,
        speed: Float = 1f,
        loop: Boolean = false,
        startBeat: Double = 0.0,
        endBeat: Double = Double.MAX_VALUE,
    ) {
        val safeStart = startBeat.coerceAtLeast(0.0)
        val safeEnd = endBeat.coerceAtLeast(safeStart + 0.25)
        val list = mutableListOf<Pair<Double, Double>>()
        var cursor = 0.0
        for (note in melody) {
            val noteStart = cursor
            val noteEnd = cursor + note.beats
            cursor = noteEnd
            if (noteEnd <= safeStart) continue
            if (noteStart >= safeEnd) break
            val clippedStart = maxOf(noteStart, safeStart)
            val clippedEnd = minOf(noteEnd, safeEnd)
            list += note.midi to (clippedEnd - clippedStart).coerceAtLeast(0.05)
        }
        if (list.isEmpty()) return
        playSequence(list, bpm, 0.90, 0.26f, speed, loop)
    }

    // ── Drone (root + fifth reference tone) ────────────────────────────
    private var droneJob: Job? = null
    private var droneTrack: AudioTrack? = null

    fun startDrone(midi: Double, withFifth: Boolean = true, level: Float = 0.35f) {
        stopDrone()
        droneJob = scope.launch {
            runCatching {
                val pcm = synthDrone(midi, withFifth, level)
                val track = AudioTrack.Builder()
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
                synchronized(lock) { droneTrack = track }
                track.write(pcm, 0, pcm.size)
                track.setLoopPoints(0, pcm.size, -1)
                track.play()
                while (isActive) delay(250)
            }
        }
    }

    fun stopDrone() {
        droneJob?.cancel()
        droneJob = null
        synchronized(lock) {
            val track = droneTrack
            droneTrack = null
            if (track != null) {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }
    }

    fun stopAll() {
        stop()
        stopDrone()
    }

    private fun synthDrone(midi: Double, withFifth: Boolean, level: Float): ShortArray {
        val seconds = 2.0
        val samples = (sampleRate * seconds).toInt()
        val out = ShortArray(samples)
        val base = Theory.frequencyForMidi(midi)
        // Quantise to whole cycles per loop so the static AudioTrack loops seamlessly.
        fun quantise(f: Double): Double = (f * seconds).roundToInt() / seconds
        val voices = if (withFifth) listOf(quantise(base), quantise(base * 1.5)) else listOf(quantise(base))
        val gain = (0.10 + level.coerceIn(0f, 1f) * 0.30) / voices.size
        for (i in 0 until samples) {
            val t = i.toDouble() / sampleRate
            var value = 0.0
            for ((vi, f) in voices.withIndex()) {
                value += (if (vi == 0) 0.8 else 0.55) * (
                    0.72 * sin(2.0 * PI * f * t) +
                        0.18 * sin(4.0 * PI * f * t + 0.3) +
                        0.06 * sin(6.0 * PI * f * t + 0.5)
                    )
            }
            out[i] = (value * gain * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return out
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
