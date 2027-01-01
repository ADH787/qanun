package com.qanunnative.app.data

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import kotlin.math.roundToInt

/** Small MusicXML (.musicxml / .xml) importer for monophonic melodies. */
object MusicXml {
    data class Imported(val title: String, val melody: String, val tempo: Int, val noteCount: Int)

    fun parse(input: InputStream, fallbackTitle: String): Imported {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null)

        var title = ""
        var tempo = 92
        var divisions = 1
        val tokens = mutableListOf<String>()
        var inNote = false
        var isRest = false
        var step: String? = null
        var alter = 0.0
        var octave = 4
        var duration = 0.0
        var isChord = false
        var inMetronome = false
        var pendingPerMinute: Int? = null
        var lastTag = ""

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.substringAfter(':')
                    lastTag = tag
                    when (tag) {
                        "note" -> {
                            inNote = true; isRest = false; step = null; alter = 0.0
                            octave = 4; duration = 0.0; isChord = false
                        }
                        "rest" -> if (inNote) isRest = true
                        "chord" -> if (inNote) isChord = true
                        "metronome" -> inMetronome = true
                        "sound" -> {
                            val t = parser.getAttributeValue(null, "tempo")?.toDoubleOrNull()
                            if (t != null && t in 30.0..260.0) tempo = t.roundToInt()
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    val text = parser.text?.trim() ?: ""
                    if (text.isNotEmpty()) {
                        when (lastTag) {
                            "work-title", "movement-title" -> if (title.isBlank()) title = text
                            "divisions" -> if (!inNote) divisions = text.toIntOrNull()?.coerceAtLeast(1) ?: divisions
                            "per-minute" -> if (inMetronome) pendingPerMinute = text.toIntOrNull()
                            "duration" -> if (inNote) duration = text.toDoubleOrNull() ?: duration
                            "step" -> if (inNote) step = text.uppercase()
                            "alter" -> if (inNote) alter = text.toDoubleOrNull() ?: alter
                            "octave" -> if (inNote) octave = text.toIntOrNull() ?: octave
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.substringAfter(':')
                    when (tag) {
                        "metronome" -> {
                            inMetronome = false
                            pendingPerMinute?.let { if (it in 30..260) tempo = it }
                            pendingPerMinute = null
                        }
                        "note" -> {
                            if (inNote) {
                                val beats = (duration / divisions.coerceAtLeast(1)).coerceIn(0.25, 8.0)
                                if (isRest) {
                                    tokens += "R:${Theory.trimNumber(beats)}"
                                } else if (!isChord && step != null) {
                                    val acc = when {
                                        alter >= 0.75 -> "#"
                                        alter <= -0.75 -> "b"
                                        alter >= 0.25 -> "" // natural letter + 'h' => +0.5
                                        alter <= -0.25 -> ""
                                        else -> ""
                                    }
                                    val half = kotlin.math.abs(kotlin.math.abs(alter) - 0.5) < 0.25
                                    val token = if (half) {
                                        if (alter > 0) "${step}${octave}#h:${Theory.trimNumber(beats)}"
                                        else "${step}${octave}h:${Theory.trimNumber(beats)}"
                                    } else {
                                        "${step}${acc}${octave}:${Theory.trimNumber(beats)}"
                                    }
                                    tokens += token
                                }
                            }
                            inNote = false
                        }
                    }
                    lastTag = ""
                }
            }
            event = parser.next()
            if (tokens.size >= 512) break
        }
        return Imported(
            title = title.ifBlank { fallbackTitle },
            melody = tokens.joinToString(" "),
            tempo = tempo,
            noteCount = tokens.size,
        )
    }
}
