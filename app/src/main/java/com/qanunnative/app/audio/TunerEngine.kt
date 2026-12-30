package com.qanunnative.app.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.os.Process
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class PitchFrame(
    val frequency: Double,
    val clarity: Double,
    val level: Double
)

/**
 * Microphone pitch capture for the tuner.
 *
 * The detector uses a 4096-sample YIN window, a low input gate and the first
 * valid period rather than the strongest autocorrelation lobe. The screen does
 * the note-hold logic, so the analysis thread always reports a level even when
 * a frame has no usable pitch; that keeps the UI from blanking between plucks.
 */
class TunerEngine(
    private val sampleRate: Int = preferredSampleRate(),
    private val onFrame: (PitchFrame) -> Unit
) {
    @Volatile private var running = false
    private var thread: Thread? = null
    private var record: AudioRecord? = null
    private val main = Handler(Looper.getMainLooper())

    val isRunning: Boolean get() = running

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (running) return true
        val minBuffer = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) return false
        val bufferBytes = max(minBuffer * 2, 4096 * 2 * 2)
        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes
            )
        } catch (_: Throwable) {
            return false
        }
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return false
        }
        record = recorder
        running = true
        thread = Thread {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val buffer = ShortArray(4096)
            var consecutiveErrors = 0
            var lastAudioAt = System.nanoTime()
            try {
                recorder.startRecording()
                if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    return@Thread
                }
                while (running) {
                    val count = recorder.read(buffer, 0, buffer.size)
                    if (count > 0) {
                        consecutiveErrors = 0
                        lastAudioAt = System.nanoTime()
                        val frame = analyze(buffer, count)
                        if (running) main.post { onFrame(frame) }
                    } else {
                        if (count < 0) {
                            consecutiveErrors++
                            if (consecutiveErrors >= 8) break
                        }
                        // Some devices stop delivering samples after a call or
                        // a privacy toggle. Let the screen watchdog reopen it.
                        if (System.nanoTime() - lastAudioAt > 1_500_000_000L) break
                        Thread.sleep(18)
                    }
                    if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) break
                }
            } catch (_: Throwable) {
                // The microphone can disappear when another app takes it. The
                // screen's watchdog will try to reopen it.
            } finally {
                running = false
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                if (record === recorder) record = null
            }
        }.also { it.start() }
        return true
    }

    fun stop() {
        running = false
        record?.let { runCatching { it.stop() } }
        thread?.join(700)
        thread = null
    }

    private fun analyze(buffer: ShortArray, count: Int): PitchFrame {
        val window = min(4096, count)
        if (window < 1024) {
            return PitchFrame(0.0, 0.0, 0.0)
        }
        val offset = count - window
        val x = FloatArray(window)
        var sum = 0.0
        var mean = 0.0
        for (i in 0 until window) {
            val v = buffer[offset + i] / 32768.0
            mean += v
        }
        mean /= window
        for (i in 0 until window) {
            val v = buffer[offset + i] / 32768.0 - mean
            x[i] = v.toFloat()
            sum += v * v
        }
        val rms = sqrt(sum / window)
        val level = (rms * 12.0).coerceIn(0.0, 1.0)
        // Much lower than the old gate: quiet qanun strings and phone mics
        // still need to be visible to the tuner.
        if (rms < 0.0008) return PitchFrame(0.0, 0.0, level)

        val minLag = max(2, sampleRate / 2000)
        val maxLag = min(sampleRate / 45, window / 2)
        if (maxLag <= minLag + 2) return PitchFrame(0.0, 0.0, level)

        val difference = DoubleArray(maxLag + 1)
        for (lag in 1..maxLag) {
            var total = 0.0
            val limit = window - lag
            var i = 0
            // Every other sample is enough to lock the period and roughly
            // halves the analysis cost on phone CPUs.
            while (i < limit) {
                val d = x[i] - x[i + lag]
                total += d * d
                i += 2
            }
            difference[lag] = total * 2.0
        }
        val cmnd = DoubleArray(maxLag + 1)
        cmnd[0] = 1.0
        var runningSum = 0.0
        for (lag in 1..maxLag) {
            runningSum += difference[lag]
            cmnd[lag] = if (runningSum <= 1e-12) 1.0 else difference[lag] * lag / runningSum
        }

        var tau = -1
        for (lag in minLag..maxLag) {
            if (cmnd[lag] < 0.20) {
                tau = lag
                while (tau + 1 <= maxLag && cmnd[tau + 1] < cmnd[tau]) tau++
                break
            }
        }
        if (tau < 0) {
            var best = minLag
            for (lag in minLag..maxLag) if (cmnd[lag] < cmnd[best]) best = lag
            // Stay sensitive, but don't turn pure noise into a stable note.
            if (cmnd[best] > 0.56) return PitchFrame(0.0, 0.0, level)
            tau = best
        }
        if (tau <= 1 || tau >= maxLag) return PitchFrame(0.0, 0.0, level)

        val s0 = cmnd[tau - 1]
        val s1 = cmnd[tau]
        val s2 = cmnd[tau + 1]
        val denominator = 2.0 * (2.0 * s1 - s0 - s2)
        val shift = if (abs(denominator) < 1e-9) 0.0 else (s2 - s0) / denominator
        val refinedLag = tau + shift.coerceIn(-1.0, 1.0)
        val frequency = sampleRate / refinedLag
        val clarity = (1.0 - cmnd[tau]).coerceIn(0.0, 1.0)
        if (!frequency.isFinite() || frequency < 45.0 || frequency > 2000.0) {
            return PitchFrame(0.0, clarity, level)
        }
        return PitchFrame(frequency, clarity, level)
    }
}


private fun preferredSampleRate(): Int {
    for (rate in intArrayOf(48000, 44100, 22050)) {
        val size = AudioRecord.getMinBufferSize(
            rate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (size > 0) return rate
    }
    return 44100
}
