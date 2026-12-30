package com.qanunnative.app.audio

import com.qanunnative.app.data.Theory
import com.qanunnative.app.i18n.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class Transcription(
    val title: String,
    val sourceName: String,
    val notes: List<Theory.MelodyNote>,
    val tempo: Int = 92,
    val sampleRate: Int = 0,
    val durationSeconds: Double = 0.0
)

/**
 * Native monophonic transcription. This is intentionally conservative: it
 * focuses the strongest melodic voice, tracks it with YIN, and turns stable
 * pitch runs into note events. It works best with qanun, voice, flute or other
 * clearly pitched single-line audio.
 */
object AudioTranscriber {
    suspend fun transcribe(
        file: File,
        title: String,
        a4: Double = 440.0,
        tempo: Int = 92
    ): Transcription = withContext(Dispatchers.Default) {
        val wav = WavReader.read(file)
        val samples = wav.samples
        if (samples.size < 4096) throw IllegalArgumentException(tr("The audio file is too short.", "ملف الصوت قصير جداً."))
        val window = 2048
        val hop = if (samples.size > wav.sampleRate * 20) 2048 else 1024
        val frameCount = ((samples.size - window) / hop) + 1
        if (frameCount < 4) throw IllegalArgumentException(tr("The audio file is too short.", "ملف الصوت قصير جداً."))
        val pitches = IntArray(frameCount) { -1 }
        for (frame in 0 until frameCount) {
            val start = frame * hop
            val freq = detectFrequency(samples, start, window, wav.sampleRate)
            if (freq > 0.0) {
                val midi = (69.0 + 12.0 * log2(freq / a4)).roundToInt()
                if (midi in 28..96) pitches[frame] = midi
            }
        }
        // A short median pass removes isolated octave-hopping frames without
        // smearing genuine note changes.
        val smoothed = IntArray(frameCount) { i ->
            val around = (max(0, i - 1)..min(frameCount - 1, i + 1))
                .map { pitches[it] }
                .filter { it > 0 }
                .sorted()
            if (around.isEmpty()) -1 else around[around.size / 2]
        }
        val raw = mutableListOf<Triple<Int, Int, Int>>() // midi, start frame, end frame
        var current = -1
        var startFrame = 0
        var lastVoiced = -1
        fun close(endFrame: Int) {
            if (current > 0 && endFrame > startFrame) {
                val seconds = (endFrame - startFrame).toDouble() * hop / wav.sampleRate
                if (seconds >= 0.09) raw += Triple(current, startFrame, endFrame)
            }
        }
        for (i in 0 until frameCount) {
            val midi = smoothed[i]
            if (midi > 0) {
                if (current < 0) {
                    current = midi
                    startFrame = i
                } else if (midi != current) {
                    close(i)
                    current = midi
                    startFrame = i
                }
                lastVoiced = i
            } else if (current > 0 && i - lastVoiced >= 3) {
                close(lastVoiced + 1)
                current = -1
            }
        }
        if (current > 0) close(lastVoiced + 1)
        if (raw.isEmpty()) {
            throw IllegalArgumentException(tr("No stable melody was found. Try a clearer, single-line recording.", "لم يُعثر على لحن ثابت. جرّب تسجيلاً أوضح بخط لحني واحد."))
        }
        var cursor = 0.0
        val notes = mutableListOf<Theory.MelodyNote>()
        for ((midi, start, end) in raw.take(128)) {
            val seconds = (end - start).toDouble() * hop / wav.sampleRate
            val beats = (seconds * tempo / 60.0 * 4.0).roundToInt() / 4.0
            val safeBeats = beats.coerceIn(0.25, 8.0)
            val spelling = Theory.spellMidi(midi)
            notes += Theory.MelodyNote(
                letter = spelling.first,
                alter = spelling.second.toDouble(),
                octave = spelling.third,
                beats = safeBeats,
                midi = midi.toDouble()
            )
            cursor += seconds
        }
        Transcription(
            title = title,
            sourceName = file.name,
            notes = notes,
            tempo = tempo,
            sampleRate = wav.sampleRate,
            durationSeconds = samples.size.toDouble() / wav.sampleRate
        )
    }

    suspend fun download(url: String, target: File): File = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://") && !url.startsWith("http://")) {
            throw IllegalArgumentException(tr("Enter a direct http(s) audio link.", "أدخل رابط صوت مباشراً (http أو https)."))
        }
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 25_000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", "QanunNative/1.0")
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalArgumentException(tr("The link returned HTTP %d.", "أعاد الرابط رمز HTTP %d.", code))
            val length = connection.contentLengthLong
            if (length > 80L * 1024 * 1024) throw IllegalArgumentException(tr("The audio file is too large.", "ملف الصوت أكبر من المسموح."))
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > 80L * 1024 * 1024) {
                            throw IllegalArgumentException(tr("The audio file is too large.", "ملف الصوت أكبر من المسموح."))
                        }
                        output.write(buffer, 0, read)
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
        if (target.length() <= 0L) throw IllegalArgumentException(tr("The link did not return audio.", "لم يُرجع الرابط أي صوت."))
        target
    }

    private fun detectFrequency(samples: FloatArray, offset: Int, window: Int, sampleRate: Int): Double {
        if (offset + window > samples.size) return 0.0
        var rms = 0.0
        for (i in 0 until window) {
            val v = samples[offset + i].toDouble()
            rms += v * v
        }
        rms = sqrt(rms / window)
        if (rms < 0.006) return 0.0
        val minLag = max(2, sampleRate / 1400)
        val maxLag = min(sampleRate / 55, window / 2)
        if (maxLag <= minLag + 2) return 0.0
        val difference = DoubleArray(maxLag + 1)
        for (lag in 1..maxLag) {
            var total = 0.0
            val limit = window - lag
            var i = 0
            while (i < limit) {
                val d = samples[offset + i] - samples[offset + i + lag]
                total += d * d
                i++
            }
            difference[lag] = total
        }
        val cmnd = DoubleArray(maxLag + 1)
        cmnd[0] = 1.0
        var running = 0.0
        for (lag in 1..maxLag) {
            running += difference[lag]
            cmnd[lag] = if (running <= 1e-12) 1.0 else difference[lag] * lag / running
        }
        var tau = -1
        for (lag in minLag..maxLag) {
            if (cmnd[lag] < 0.16) {
                tau = lag
                while (tau + 1 <= maxLag && cmnd[tau + 1] < cmnd[tau]) tau++
                break
            }
        }
        if (tau < 0) {
            var best = minLag
            for (lag in minLag..maxLag) if (cmnd[lag] < cmnd[best]) best = lag
            if (cmnd[best] > 0.34) return 0.0
            tau = best
        }
        if (tau <= 1 || tau >= maxLag) return 0.0
        val s0 = cmnd[tau - 1]
        val s1 = cmnd[tau]
        val s2 = cmnd[tau + 1]
        val denominator = 2.0 * (2.0 * s1 - s0 - s2)
        val shift = if (abs(denominator) < 1e-9) 0.0 else (s2 - s0) / denominator
        val refined = tau + shift.coerceIn(-1.0, 1.0)
        val frequency = sampleRate / refined
        return if (frequency.isFinite() && frequency in 50.0..1400.0) frequency else 0.0
    }
}

private data class WavAudio(val sampleRate: Int, val samples: FloatArray)

private object WavReader {
    fun read(file: File): WavAudio {
        if (file.length() > 40L * 1024 * 1024) {
            throw IllegalArgumentException(tr("Keep the WAV under 40 MB (monophonic, 16-bit).", "اجعل ملف WAV أقل من 40 ميغابايت (أحادي، 16-بت)."))
        }
        val bytes = file.readBytes()
        if (bytes.size < 44) throw IllegalArgumentException(tr("The file is not a valid WAV.", "الملف ليس WAV صالحاً."))
        if (String(bytes, 0, 4) != "RIFF" || String(bytes, 8, 4) != "WAVE") {
            throw IllegalArgumentException(tr("Please use a WAV file (16-bit PCM). MP3/M4A decoding is not enabled in this build.", "استخدم ملف WAV (PCM 16-بت). فك ترميز MP3/M4A غير مفعّل في هذا الإصدار."))
        }
        var offset = 12
        var sampleRate = 0
        var channels = 0
        var bits = 0
        var format = 0
        var dataStart = -1
        var dataSize = 0
        while (offset + 8 <= bytes.size) {
            val id = String(bytes, offset, 4)
            val size = le32(bytes, offset + 4)
            val start = offset + 8
            if (size < 0 || start + size > bytes.size) break
            when (id) {
                "fmt " -> {
                    if (size >= 16) {
                        format = le16(bytes, start)
                        channels = le16(bytes, start + 2)
                        sampleRate = le32(bytes, start + 4)
                        bits = le16(bytes, start + 14)
                    }
                }
                "data" -> {
                    dataStart = start
                    dataSize = size
                }
            }
            offset = start + size + (size % 2)
        }
        if (format != 1 || bits != 16 || channels !in 1..2 || sampleRate <= 0 || dataStart < 0) {
            throw IllegalArgumentException(tr("Only uncompressed 16-bit PCM WAV files are supported.", "تُدعم فقط ملفات WAV غير المضغوطة بنمط PCM 16-بت."))
        }
        val frameBytes = channels * 2
        val frames = min(dataSize / frameBytes, sampleRate * 60)
        val samples = FloatArray(frames)
        var p = dataStart
        for (i in 0 until frames) {
            var value = 0.0
            for (ch in 0 until channels) {
                val lo = bytes[p].toInt() and 0xff
                val hi = bytes[p + 1].toInt() and 0xff
                val sample = (lo or (hi shl 8)).toShort().toInt()
                value += sample / 32768.0
                p += 2
            }
            samples[i] = (value / channels).toFloat()
        }
        return WavAudio(sampleRate, samples)
    }

    private fun le16(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xff) or ((bytes[offset + 1].toInt() and 0xff) shl 8)

    private fun le32(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xff) or
            ((bytes[offset + 1].toInt() and 0xff) shl 8) or
            ((bytes[offset + 2].toInt() and 0xff) shl 16) or
            ((bytes[offset + 3].toInt() and 0xff) shl 24)
}
