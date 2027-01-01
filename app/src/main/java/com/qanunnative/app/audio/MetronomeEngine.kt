package com.qanunnative.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

data class MetronomeConfig(
    val bpm: Int = 92,
    val beatsPerBar: Int = 4,
    val subdivision: Int = 1,
    val accentFirst: Boolean = true,
    val subdivisionEnabled: Boolean = false,
    val countIn: Boolean = false,
    val volume: Float = 0.85f,
    /** Optional iqaʿ pattern: D = dum, T = tak, - = rest. When set it replaces the regular click cycle. */
    val pattern: List<String>? = null,
)

data class MetronomeUiState(
    val playing: Boolean = false,
    val beatIndex: Int = -1,
    val countInRemaining: Int = 0,
    val barCount: Int = 0
)

/** Sample-accurate-enough click scheduling with SoundPool for low latency. */
class MetronomeEngine(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private val _state = MutableStateFlow(MetronomeUiState())
    val state: StateFlow<MetronomeUiState> = _state

    @Volatile private var config = MetronomeConfig()
    @Volatile private var playing = false

    private val sounds = ClickSoundFiles.ensure(context)
    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(8)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()
    private val accentId = pool.load(sounds.accent.absolutePath, 1)
    private val beatId = pool.load(sounds.beat.absolutePath, 1)
    private val subId = pool.load(sounds.subdivision.absolutePath, 1)

    fun start(next: MetronomeConfig) {
        config = next
        if (playing) return
        playing = true
        _state.value = MetronomeUiState(playing = true)
        job = scope.launch {
            val initial = config.pattern
            if (!initial.isNullOrEmpty()) {
                var index = 0
                var bar = 0
                var countInLeft = if (config.countIn) initial.size else 0
                var nextTick = System.nanoTime()
                while (isActive && playing) {
                    val cfg = config
                    val pat = cfg.pattern?.takeIf { it.isNotEmpty() } ?: break
                    val step = index % pat.size
                    if (countInLeft > 0) {
                        pool.play(if (step == 0) accentId else beatId, cfg.volume, cfg.volume, 1, 0, 1f)
                        countInLeft--
                        _state.value = MetronomeUiState(
                            playing = true, beatIndex = -1, countInRemaining = countInLeft, barCount = bar
                        )
                    } else {
                        when (pat[step]) {
                            "D" -> pool.play(beatId, cfg.volume, cfg.volume, 2, 0, 0.82f)
                            "T" -> pool.play(accentId, cfg.volume * 0.82f, cfg.volume * 0.82f, 2, 0, 1.16f)
                            else -> Unit
                        }
                        _state.value = MetronomeUiState(
                            playing = true, beatIndex = step, countInRemaining = 0, barCount = bar
                        )
                    }
                    index++
                    if (index % pat.size == 0) bar++
                    val intervalNanos = (60_000_000_000.0 / cfg.bpm.coerceIn(30, 300)).toLong()
                    nextTick += intervalNanos
                    val wait = nextTick - System.nanoTime()
                    if (wait > 0L) delay((wait + 999_999L) / 1_000_000L) else nextTick = System.nanoTime()
                }
                return@launch
            }
            var beat = 0
            var sub = 0
            var countInLeft = if (config.countIn) config.beatsPerBar else 0
            var bar = 0
            var nextTick = System.nanoTime()
            while (isActive && playing) {
                val cfg = config
                if (countInLeft > 0) {
                    if (sub == 0) {
                        pool.play(accentId, cfg.volume, cfg.volume, 1, 0, 1f)
                        countInLeft--
                        _state.value = MetronomeUiState(
                            playing = true,
                            beatIndex = -1,
                            countInRemaining = countInLeft,
                            barCount = bar
                        )
                    }
                } else if (sub == 0) {
                    val accent = beat == 0 && cfg.accentFirst
                    pool.play(
                        if (accent) accentId else beatId,
                        cfg.volume,
                        cfg.volume,
                        2,
                        0,
                        1f
                    )
                    _state.value = MetronomeUiState(
                        playing = true,
                        beatIndex = beat,
                        barCount = bar
                    )
                    beat++
                    if (beat >= cfg.beatsPerBar) {
                        beat = 0
                        bar++
                    }
                } else if (cfg.subdivisionEnabled) {
                    pool.play(subId, cfg.volume * 0.68f, cfg.volume * 0.68f, 1, 0, 1f)
                }
                sub++
                if (sub >= cfg.subdivision.coerceAtLeast(1)) sub = 0
                val intervalNanos = (60_000_000_000.0 / (cfg.bpm.coerceIn(30, 300) * cfg.subdivision.coerceAtLeast(1))).toLong()
                nextTick += intervalNanos
                val wait = nextTick - System.nanoTime()
                if (wait > 0L) {
                    delay((wait + 999_999L) / 1_000_000L)
                } else {
                    nextTick = System.nanoTime()
                }
                if (countInLeft == 0 && sub == 0 && beat == 0) {
                    // The loop's next action is the downbeat; keep this branch
                    // only as a readable state reset point.
                }
            }
        }
    }

    fun update(next: MetronomeConfig) {
        config = next
    }

    fun stop() {
        playing = false
        job?.cancel()
        job = null
        _state.value = MetronomeUiState(playing = false)
    }

    fun release() {
        stop()
        scope.coroutineContext[Job]?.cancel()
        pool.release()
    }
}

data class ClickSoundSet(val accent: File, val beat: File, val subdivision: File)

object ClickSoundFiles {
    fun ensure(context: Context): ClickSoundSet {
        val dir = File(context.cacheDir, "clicks").apply { mkdirs() }
        val accent = File(dir, "accent.wav")
        val beat = File(dir, "beat.wav")
        val sub = File(dir, "sub.wav")
        if (!accent.exists()) writeWav(accent, clickSamples(1180.0, 45, 0.80))
        if (!beat.exists()) writeWav(beat, clickSamples(760.0, 38, 0.62))
        if (!sub.exists()) writeWav(sub, clickSamples(480.0, 24, 0.32))
        return ClickSoundSet(accent, beat, sub)
    }

    private fun clickSamples(freq: Double, durationMs: Int, amplitude: Double): ShortArray {
        val sampleRate = 44100
        val count = sampleRate * durationMs / 1000
        val result = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-9.5 * t / (durationMs / 1000.0))
            val noise = if (i < 20) (Math.random() - 0.5) * 0.35 else 0.0
            val value = (sin(2.0 * PI * freq * t) + 0.35 * sin(4.0 * PI * freq * t)) * env + noise * env
            result[i] = (value * amplitude * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
        }
        return result
    }

    private fun writeWav(file: File, samples: ShortArray) {
        FileOutputStream(file).use { out ->
            val dataSize = samples.size * 2
            val header = ByteArray(44)
            fun putInt(offset: Int, value: Int) {
                header[offset] = (value and 0xff).toByte()
                header[offset + 1] = ((value shr 8) and 0xff).toByte()
                header[offset + 2] = ((value shr 16) and 0xff).toByte()
                header[offset + 3] = ((value shr 24) and 0xff).toByte()
            }
            fun putShort(offset: Int, value: Int) {
                header[offset] = (value and 0xff).toByte()
                header[offset + 1] = ((value shr 8) and 0xff).toByte()
            }
            header[0] = 'R'.code.toByte(); header[1] = 'I'.code.toByte()
            header[2] = 'F'.code.toByte(); header[3] = 'F'.code.toByte()
            putInt(4, 36 + dataSize)
            header[8] = 'W'.code.toByte(); header[9] = 'A'.code.toByte()
            header[10] = 'V'.code.toByte(); header[11] = 'E'.code.toByte()
            header[12] = 'f'.code.toByte(); header[13] = 'm'.code.toByte()
            header[14] = 't'.code.toByte(); header[15] = ' '.code.toByte()
            putInt(16, 16); putShort(20, 1); putShort(22, 1)
            putInt(24, 44100); putInt(28, 44100 * 2)
            putShort(32, 2); putShort(34, 16)
            header[36] = 'd'.code.toByte(); header[37] = 'a'.code.toByte()
            header[38] = 't'.code.toByte(); header[39] = 'a'.code.toByte()
            putInt(40, dataSize)
            out.write(header)
            val bytes = ByteArray(samples.size * 2)
            for (i in samples.indices) {
                val value = samples[i].toInt()
                bytes[i * 2] = (value and 0xff).toByte()
                bytes[i * 2 + 1] = ((value shr 8) and 0xff).toByte()
            }
            out.write(bytes)
        }
    }
}
