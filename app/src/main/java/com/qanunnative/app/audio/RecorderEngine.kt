package com.qanunnative.app.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Environment
import com.qanunnative.app.i18n.tr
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
import java.io.RandomAccessFile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

data class RecorderState(
    val recording: Boolean = false,
    val paused: Boolean = false,
    val elapsedMs: Long = 0L,
    val error: String? = null
)

data class RecordingItem(
    val file: File,
    val title: String,
    val date: Long,
    val durationMs: Long,
    val peaks: List<Float>
)

/**
 * Records 16-bit mono WAV files into the app's private Music folder and
 * produces waveform thumbnails for the Tracks screen.
 */
class RecorderEngine(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(RecorderState())
    val state: StateFlow<RecorderState> = _state
    private var job: Job? = null
    @Volatile private var active = false
    @Volatile private var paused = false
    private var currentFile: File? = null

    val folder: File
        get() {
            val base = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
            return File(base, "Qanun Recordings").apply { mkdirs() }
        }

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (active) return true
        val dir = folder
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val file = File(dir, "Qanun-$stamp.wav")
        currentFile = file
        active = true
        paused = false
        _state.value = RecorderState(recording = true)
        job = scope.launch {
            var record: AudioRecord? = null
            var raf: RandomAccessFile? = null
            val peaks = mutableListOf<Float>()
            var peak = 0f
            var peakFrames = 0
            var dataBytes = 0L
            var errorMessage: String? = null
            try {
                val minBuffer = AudioRecord.getMinBufferSize(
                    44100,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val bufferBytes = max(minBuffer, 8192)
                record = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    44100,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferBytes
                )
                if (record.state != AudioRecord.STATE_INITIALIZED) {
                    errorMessage = tr("Could not open the microphone", "تعذّر فتح الميكروفون")
                    _state.value = RecorderState(error = errorMessage)
                    active = false
                    return@launch
                }
                raf = RandomAccessFile(file, "rw").apply {
                    setLength(0)
                    write(ByteArray(44))
                }
                record.startRecording()
                val buffer = ShortArray(2048)
                val bytes = ByteArray(2048 * 2)
                var lastUi = 0L
                while (active && isActive) {
                    val count = record.read(buffer, 0, buffer.size)
                    if (count > 0) {
                        if (paused) {
                            delay(16)
                            continue
                        }
                        for (i in 0 until count) {
                            val s = buffer[i]
                            val a = abs(s.toInt())
                            if (a > peak) peak = a.toFloat()
                            peakFrames++
                            if (peakFrames >= 512) {
                                peaks += (peak / 32768f)
                                peak = 0f
                                peakFrames = 0
                            }
                            bytes[i * 2] = (s.toInt() and 0xff).toByte()
                            bytes[i * 2 + 1] = ((s.toInt() shr 8) and 0xff).toByte()
                        }
                        raf.write(bytes, 0, count * 2)
                        dataBytes += count.toLong() * 2
                        val now = System.currentTimeMillis()
                        if (now - lastUi > 160) {
                            lastUi = now
                            _state.value = RecorderState(
                                recording = true,
                                paused = false,
                                elapsedMs = dataBytes / 2 * 1000 / 44100
                            )
                        }
                    }
                }
            } catch (t: Throwable) {
                errorMessage = t.message ?: tr("Recording failed", "فشل التسجيل")
            } finally {
                active = false
                runCatching { record?.stop() }
                runCatching { record?.release() }
                if (dataBytes > 0 && raf != null) {
                    runCatching { patchHeader(raf, dataBytes) }
                }
                runCatching { raf?.close() }
                if (dataBytes <= 0) {
                    runCatching { file.delete() }
                }
                _state.value = RecorderState(
                    recording = false,
                    elapsedMs = dataBytes / 2 * 1000 / 44100,
                    error = errorMessage
                )
            }
        }
        return true
    }

    fun togglePause() {
        if (!active) return
        paused = !paused
        _state.value = _state.value.copy(paused = paused, recording = true)
    }

    fun stop() {
        active = false
        paused = false
    }

    fun release() {
        active = false
        paused = false
        val current = job
        if (current != null && current.isActive) {
            // Let the recording loop finish its WAV header before tearing down
            // the scope; this keeps a take playable when the user leaves Tracks.
            current.invokeOnCompletion { scope.coroutineContext[Job]?.cancel() }
        } else {
            scope.coroutineContext[Job]?.cancel()
        }
    }

    fun refresh(): List<RecordingItem> {
        return folder.listFiles()
            ?.filter { it.isFile && it.extension.lowercase() == "wav" }
            ?.sortedByDescending { it.lastModified() }
            ?.mapNotNull { file ->
                runCatching {
                    val bytes = file.length()
                    val duration = max(0L, (bytes - 44) / 2 * 1000 / 44100)
                    val stamp = SimpleDateFormat("d MMM · HH:mm", Locale.getDefault()).format(Date(file.lastModified()))
                    val base = file.nameWithoutExtension
                    val defaultName = base.startsWith("Qanun-") || base.startsWith("Take-")
                    RecordingItem(
                        file = file,
                        title = if (defaultName) tr("Take %s", "تسجيل %s", SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(file.lastModified()))) else base,
                        date = file.lastModified(),
                        durationMs = duration,
                        peaks = readPeaks(file)
                    )
                }.getOrNull()
            }
            ?: emptyList()
    }

    fun delete(item: RecordingItem): Boolean = runCatching { item.file.delete() }.getOrDefault(false)

    /** Rename a take; the file name (sanitised) becomes the displayed title. */
    fun rename(item: RecordingItem, newTitle: String): Boolean = runCatching {
        val clean = newTitle.trim().replace(Regex("[\\\\/:*?\"<>|\\x00-\\x1f]"), "_").take(60)
        if (clean.isBlank()) return false
        var target = File(folder, "$clean.wav")
        var n = 2
        while (target.exists() && target.absolutePath != item.file.absolutePath) {
            target = File(folder, "$clean ($n).wav"); n++
        }
        if (target.absolutePath == item.file.absolutePath) return true
        item.file.renameTo(target)
    }.getOrDefault(false)

    /** Trim a take in place between startMs and endMs. */
    fun trim(item: RecordingItem, startMs: Long, endMs: Long): Boolean = runCatching {
        val totalSamples = ((item.file.length() - 44L) / 2L).coerceAtLeast(0L)
        if (totalSamples <= 0L) return false
        val startSample = (startMs.coerceAtLeast(0L) * 44100L / 1000L).coerceIn(0L, totalSamples - 1L)
        val endSample = (endMs.coerceAtMost(item.durationMs.coerceAtLeast(1L)) * 44100L / 1000L)
            .coerceIn(startSample + 1L, totalSamples)
        if (endSample - startSample < 2205L) return false // at least 50 ms
        val temp = File(folder, item.file.name + ".trim")
        RandomAccessFile(item.file, "r").use { input ->
            RandomAccessFile(temp, "rw").use { out ->
                out.setLength(0)
                out.write(ByteArray(44))
                input.seek(44L + startSample * 2L)
                var remaining = (endSample - startSample) * 2L
                val buffer = ByteArray(16 * 1024)
                while (remaining > 0L) {
                    val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                    if (read <= 0) break
                    out.write(buffer, 0, read)
                    remaining -= read
                }
                patchHeader(out, (endSample - startSample) * 2L)
            }
        }
        item.file.delete()
        temp.renameTo(item.file)
    }.getOrDefault(false)

    private fun readPeaks(file: File): List<Float> {
        val target = 120
        val totalSamples = ((file.length() - 44) / 2).coerceAtLeast(0)
        if (totalSamples <= 0) return emptyList()
        val stride = max(1L, totalSamples / (target * 24)).toInt()
        val result = mutableListOf<Float>()
        java.io.RandomAccessFile(file, "r").use { raf ->
            raf.seek(44)
            val bucket = (totalSamples / target).coerceAtLeast(1)
            for (b in 0 until target) {
                var maxValue = 0
                var i = 0L
                while (i < bucket) {
                    val pos = b * bucket + i
                    if (pos + 1 >= totalSamples) break
                    raf.seek(44 + pos * 2)
                    val lo = raf.read()
                    val hi = raf.read()
                    if (lo < 0 || hi < 0) break
                    val sample = (lo or (hi shl 8)).toShort().toInt()
                    maxValue = max(maxValue, abs(sample))
                    i += stride
                }
                result += (maxValue / 32768f).coerceIn(0f, 1f)
            }
        }
        return result
    }

    private fun patchHeader(raf: RandomAccessFile, dataBytes: Long) {
        raf.seek(0)
        raf.write("RIFF".toByteArray())
        raf.write(intBytes((36 + dataBytes).toInt()))
        raf.write("WAVE".toByteArray())
        raf.write("fmt ".toByteArray())
        raf.write(intBytes(16))
        raf.write(shortBytes(1))
        raf.write(shortBytes(1))
        raf.write(intBytes(44100))
        raf.write(intBytes(44100 * 2))
        raf.write(shortBytes(2))
        raf.write(shortBytes(16))
        raf.write("data".toByteArray())
        raf.write(intBytes(dataBytes.toInt()))
    }

    private fun intBytes(value: Int): ByteArray = byteArrayOf(
        (value and 0xff).toByte(),
        ((value shr 8) and 0xff).toByte(),
        ((value shr 16) and 0xff).toByte(),
        ((value shr 24) and 0xff).toByte()
    )

    private fun shortBytes(value: Int): ByteArray = byteArrayOf(
        (value and 0xff).toByte(),
        ((value shr 8) and 0xff).toByte()
    )
}
