package com.qanunnative.app.audio

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.qanunnative.app.data.Theory
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

data class ExportResult(val files: List<String>, val publicDownloads: Boolean)

/** Minimal MusicXML 3.1 and Standard MIDI writers for monophonic phrases. */
object ScoreExport {
    fun musicXml(title: String, notes: List<Theory.MelodyNote>, tempo: Int = 92): String {
        val safeTitle = xmlEscape(title)
        val builder = StringBuilder()
        builder.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        builder.append("<!DOCTYPE score-partwise PUBLIC \"-//Recordare//DTD MusicXML 3.1 Partwise//EN\" \"http://www.musicxml.org/dtds/partwise.dtd\">\n")
        builder.append("<score-partwise version=\"3.1\">\n")
        builder.append("  <work><work-title>$safeTitle</work-title></work>\n")
        builder.append("  <identification><encoding><software>Qanun Native</software></encoding></identification>\n")
        builder.append("  <part-list><score-part id=\"P1\"><part-name>Qanun</part-name></score-part></part-list>\n")
        builder.append("  <part id=\"P1\">\n")
        builder.append("    <measure number=\"1\">\n")
        builder.append("      <attributes>\n")
        builder.append("        <divisions>4</divisions>\n")
        builder.append("        <key><fifths>0</fifths></key>\n")
        builder.append("        <time><beats>4</beats><beat-type>4</beat-type></time>\n")
        builder.append("        <clef><sign>G</sign><line>2</line></clef>\n")
        builder.append("      </attributes>\n")
        builder.append("      <direction placement=\"above\"><direction-type><metronome><beat-unit>quarter</beat-unit><per-minute>$tempo</per-minute></metronome></direction-type><sound tempo=\"$tempo\"/></direction>\n")
        var totalBeats = 0.0
        for (note in notes) {
            val duration = max(1, (note.beats * 4).roundToInt())
            val type: String
            val dotted: Boolean
            when {
                note.beats >= 6.0 -> { type = "whole"; dotted = true }
                note.beats >= 4.0 -> { type = "whole"; dotted = false }
                note.beats >= 3.0 -> { type = "half"; dotted = true }
                note.beats >= 2.0 -> { type = "half"; dotted = false }
                note.beats >= 1.5 -> { type = "quarter"; dotted = true }
                note.beats >= 1.0 -> { type = "quarter"; dotted = false }
                note.beats >= 0.75 -> { type = "eighth"; dotted = true }
                note.beats >= 0.5 -> { type = "eighth"; dotted = false }
                note.beats >= 0.375 -> { type = "16th"; dotted = true }
                else -> { type = "16th"; dotted = false }
            }
            builder.append("      <note>\n")
            if (note.rest) {
                builder.append("        <rest/>\n")
            } else {
                builder.append("        <pitch><step>${note.letter}</step>")
                if (note.alter != 0.0) builder.append("<alter>${Theory.trimNumber(note.alter)}</alter>")
                builder.append("<octave>${note.octave}</octave></pitch>\n")
            }
            builder.append("        <duration>$duration</duration>\n")
            builder.append("        <type>$type</type>\n")
            if (dotted) builder.append("        <dot/>\n")
            builder.append("      </note>\n")
            totalBeats += note.beats
            if (totalBeats >= 4.0 && note !== notes.last()) {
                builder.append("    </measure>\n    <measure number=\"${(totalBeats / 4).toInt() + 1}\">\n")
                totalBeats %= 4.0
            }
        }
        builder.append("    </measure>\n")
        builder.append("  </part>\n")
        builder.append("</score-partwise>\n")
        return builder.toString()
    }

    fun midi(title: String, notes: List<Theory.MelodyNote>, tempo: Int = 92): ByteArray {
        val ticksPerQuarter = 480
        val track = java.io.ByteArrayOutputStream()
        fun event(vararg bytes: Int) {
            for (b in bytes) track.write(b and 0xff)
        }
        fun variable(value: Int) {
            var v = value
            val buffer = IntArray(4)
            var count = 0
            buffer[count++] = v and 0x7f
            while (v ushr 7 != 0) {
                v = v ushr 7
                buffer[count++] = (v and 0x7f) or 0x80
            }
            for (i in count - 1 downTo 0) track.write(buffer[i])
        }
        // Tempo meta event.
        variable(0)
        event(0xff, 0x51, 0x03)
        val micros = 60_000_000 / tempo.coerceIn(20, 300)
        event((micros shr 16) and 0xff, (micros shr 8) and 0xff, micros and 0xff)
        // Track name.
        variable(0)
        event(0xff, 0x03, title.length.coerceAtMost(127))
        for (ch in title.take(127)) track.write(ch.code and 0x7f)
        // Program change to plucked strings.
        variable(0)
        event(0xc0, 105)
        var lastTick = 0
        for (note in notes) {
            if (note.rest || note.midi < 0) continue
            val start = lastTick
            val end = start + (note.beats * ticksPerQuarter).roundToInt().coerceAtLeast(1)
            val pitch = note.midi.roundToInt().coerceIn(0, 127)
            variable(start - lastTick)
            event(0x90, pitch, 88)
            lastTick = start
            variable(end - lastTick)
            event(0x80, pitch, 48)
            lastTick = end
        }
        variable(0)
        event(0xff, 0x2f, 0x00)
        val trackBytes = track.toByteArray()
        val out = java.io.ByteArrayOutputStream()
        fun writeInt(value: Int) {
            out.write((value ushr 24) and 0xff)
            out.write((value ushr 16) and 0xff)
            out.write((value ushr 8) and 0xff)
            out.write(value and 0xff)
        }
        fun writeShort(value: Int) {
            out.write((value ushr 8) and 0xff)
            out.write(value and 0xff)
        }
        out.write("MThd".toByteArray())
        writeInt(6)
        writeShort(0)
        writeShort(1)
        writeShort(ticksPerQuarter)
        out.write("MTrk".toByteArray())
        writeInt(trackBytes.size)
        out.write(trackBytes)
        return out.toByteArray()
    }

    fun export(
        context: Context,
        transcription: Transcription
    ): ExportResult {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val base = sanitize(transcription.title).ifBlank { "transcription" } + "-" + stamp
        val xmlName = "$base.musicxml"
        val midiName = "$base.mid"
        val xmlBytes = musicXml(transcription.title, transcription.notes, transcription.tempo).toByteArray()
        val midiBytes = midi(transcription.title, transcription.notes, transcription.tempo)
        val files = mutableListOf<String>()
        var publicDownloads = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val xml = writeMediaStore(context, xmlName, "application/vnd.recordare.musicxml+xml", xmlBytes)
            val mid = writeMediaStore(context, midiName, "audio/midi", midiBytes)
            if (xml != null && mid != null) {
                files += "Downloads/Qanun Conversions/$xmlName"
                files += "Downloads/Qanun Conversions/$midiName"
                publicDownloads = true
            }
        }
        if (files.isEmpty()) {
            val dir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS),
                "Qanun Conversions"
            ).apply { mkdirs() }
            File(dir, xmlName).writeBytes(xmlBytes)
            File(dir, midiName).writeBytes(midiBytes)
            files += File(dir, xmlName).absolutePath
            files += File(dir, midiName).absolutePath
        }
        return ExportResult(files, publicDownloads)
    }

    private fun writeMediaStore(
        context: Context,
        name: String,
        mime: String,
        bytes: ByteArray
    ): android.net.Uri? {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Qanun Conversions")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        return try {
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } catch (_: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }

    private fun sanitize(value: String): String =
        value.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().replace(" ", "-").take(48)

    private fun xmlEscape(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
