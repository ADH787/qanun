package com.qanunnative.app

import com.qanunnative.app.audio.AudioTranscriber
import com.qanunnative.app.audio.ScoreExport
import com.qanunnative.app.data.Extras
import com.qanunnative.app.data.Theory
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

class QanunCoreTest {
    @Test
    fun mandalPatternMatchesTheInstrument() {
        // A standard Arabic qanun: 26 courses, four mandals on each course.
        assertEquals(104, Theory.mandalCounts.sum())
        assertEquals(26, Theory.qanunStrings.size)
        assertEquals(104, Theory.mandalTotal)
        assertTrue(Theory.qanunStrings.all { it.mandals == 4 })
        // The C-major resting state: every course sits in the middle (2 of 4 pulled).
        val notes = Theory.scaleNotes(Theory.westernScales.first())
        val lifted = Theory.liftedMandals(notes)
        assertEquals(52, lifted.values.sum())
        assertEquals(52, Theory.mandalRestCount)
        assertTrue(lifted.values.all { it == 2 })
        // Rast lowers E and B by a quarter tone: one fewer mandal on every E/B course.
        val rast = Theory.maqams.first { it.id == "rast" }
        val rastLifted = Theory.liftedMandals(Theory.scaleNotes(rast))
        val eCourse = Theory.qanunStrings.first { it.letter == "E" && it.octave == 4 }
        assertEquals(1, rastLifted[eCourse.index])
        val cCourse = Theory.qanunStrings.first { it.letter == "C" && it.octave == 4 }
        assertEquals(2, rastLifted[cCourse.index])
    }

    @Test
    fun everyMaqamAndScaleReachesItsMandalPositions() {
        for (scale in Theory.allScales) {
            val notes = Theory.scaleNotes(scale)
            assertTrue(
                "${scale.id}: at least one alteration does not fit on its qanun course",
                Theory.mandalsReachAll(notes)
            )
            val lifted = Theory.liftedMandals(notes)
            for (course in Theory.qanunStrings) {
                val pulled = lifted[course.index] ?: -1
                assertTrue("${scale.id}: ${course.name} pulled=$pulled out of range", pulled in 0..course.mandals)
            }
        }
    }

    @Test
    fun jinsSayrIqaAndTuningsAreConsistent() {
        for (scale in Theory.maqams) {
            val notes = Theory.scaleNotes(scale)
            val lower = Extras.jinsNotes(scale, notes, upper = false)
            val upper = Extras.jinsNotes(scale, notes, upper = true)
            assertTrue("${scale.id}: lower jins empty", lower.size >= 3)
            assertTrue("${scale.id}: upper jins empty", upper.size >= 3)
            val sayr = Extras.sayrSequence(scale, notes)
            assertTrue("${scale.id}: sayr too short", sayr.size >= 4)
            assertTrue(sayr.all { it.first.isFinite() && it.second > 0.0 })
        }
        for (def in Extras.iqaAt) {
            assertTrue(def.id + ": bad pattern", def.pattern.isNotEmpty() && def.pattern.all { it in setOf("D", "T", "-") })
            assertTrue(def.id + ": no dum", def.pattern.contains("D"))
        }
        for (tuning in Extras.oudTunings + Extras.guitarTunings) {
            assertEquals(tuning.id + ": expected six strings", 6, tuning.strings.size)
        }
        assertTrue(Extras.microIntervals.all { it.semitones > 0.0 && it.nameAr.isNotBlank() })
        val rastStates = Theory.leverStatesFor(Theory.maqams.first { it.id == "rast" })
        val matches = Extras.matchScalesForLevers(rastStates)
        assertTrue(matches.any { it.id == "rast" })
        assertTrue(Extras.glossary.size >= 8)
        assertTrue(Extras.suggestedChords(Theory.scaleNotes(Theory.maqams.first())).size == 3)
    }

    @Test
    fun newArabicStudiesAndSayrExist() {
        assertTrue(Theory.builtInScores.size >= 21)
        for (id in listOf("saba-study", "kurd-study", "sikah-study", "hijazkar-study", "rast-sayr", "bayati-sayr")) {
            val score = Theory.builtInScores.firstOrNull { it.id == id }
            assertTrue("missing score $id", score != null)
            assertTrue("$id has notes", Theory.parseMelody(score!!.melody).isNotEmpty())
            assertTrue("$id has Arabic text", score.titleAr.isNotBlank() && score.descriptionAr.isNotBlank())
        }
    }

    @Test
    fun maqamOfDayIsStable() {
        val day = java.time.LocalDate.of(2027, 1, 2)
        val first = Extras.maqamOfDay(day)
        val second = Extras.maqamOfDay(day)
        assertEquals(first.id, second.id)
        assertTrue(first in Theory.maqams)
    }

    @Test
    fun arabicContentIsComplete() {
        for (scale in Theory.allScales) {
            assertTrue("${scale.id}: Arabic name missing", scale.arabic.isNotBlank())
            assertTrue("${scale.id}: Arabic family missing", scale.familyAr.isNotBlank())
            assertTrue("${scale.id}: Arabic mood missing", scale.moodAr.isNotBlank())
            assertTrue("${scale.id}: Arabic description missing", scale.descriptionAr.isNotBlank())
            assertEquals("${scale.id}: Arabic jins count", scale.jins.size, scale.jinsAr.size)
            for (jins in scale.jinsAr) assertTrue("${scale.id}: empty Arabic jins", jins.isNotBlank())
        }
        for (score in Theory.builtInScores) {
            assertTrue("${score.id}: Arabic title missing", score.titleAr.isNotBlank())
            assertTrue("${score.id}: Arabic composer missing", score.composerAr.isNotBlank())
            assertTrue("${score.id}: Arabic category missing", score.categoryAr.isNotBlank())
            assertTrue("${score.id}: Arabic region missing", score.regionAr.isNotBlank())
            assertTrue("${score.id}: Arabic era missing", score.eraAr.isNotBlank())
            assertTrue("${score.id}: Arabic difficulty missing", score.difficultyAr.isNotBlank())
            assertTrue("${score.id}: Arabic licence missing", score.licenseAr.isNotBlank())
            assertTrue("${score.id}: Arabic description missing", score.descriptionAr.isNotBlank())
        }
        for (interval in Theory.intervals) assertTrue("${interval.short}: Arabic name missing", interval.nameAr.isNotBlank())
        for (chord in Theory.chords) assertTrue("${chord.name}: Arabic name missing", chord.nameAr.isNotBlank())
    }

    @Test
    fun arabicScaleFormulaAndMandalCaptionUseArabicWords() {
        com.qanunnative.app.i18n.AppLang.set("ar")
        try {
            val rast = Theory.maqams.first { it.id == "rast" }
            val states = Theory.leverStatesFor(rast)
            val caption = Theory.leverCaption(states)
            assertTrue(caption.contains("مي نصف بيمول"))
            assertTrue(caption.contains("سي نصف بيمول"))
            assertTrue(Theory.scaleFormula(rast).contains("ثلاثة أرباع"))
        } finally {
            com.qanunnative.app.i18n.AppLang.set("en")
        }
    }

    @Test
    fun zanjaranCallsTheUpperAjamCorrectly() {
        // Hijaz on D + Ajam on G = D E♭ F♯ G A B C D (C natural, not C♯).
        val zanjaran = Theory.scaleById("zanjaran")!!
        val notes = Theory.scaleNotes(zanjaran)
        assertEquals(listOf(0.0, 1.0, 4.0, 5.0, 7.0, 9.0, 10.0, 12.0), zanjaran.intervals)
        assertEquals("C", notes[6].letter)
        assertEquals(0.0, notes[6].alter, 0.01)
        val labels = notes.dropLast(1).map { it.name }
        assertEquals(listOf("D", "E♭", "F♯", "G", "A", "B", "C"), labels)
    }

    @Test
    fun everyMaqamStaysWithinLeverReach() {
        for (scale in Theory.maqams) {
            val states = Theory.leverStatesFor(scale)
            for ((letter, alter) in states) {
                assertTrue(
                    "${scale.id}: $letter altered by $alter is beyond ±1 semitone",
                    kotlin.math.abs(alter) <= 1.0
                )
            }
        }
    }

    @Test
    fun huzamIsSikahAnsweredByHijaz() {
        val huzam = Theory.maqams.first { it.id == "huzam" }
        val states = Theory.leverStatesFor(huzam)
        // E½♭ F G A♭ B C D: E half-flat, A flat, B natural.
        assertEquals(-0.5, states["E"]!!, 0.01)
        assertEquals(-1.0, states["A"]!!, 0.01)
        assertEquals(0.0, states["B"]!!, 0.01)
        val notes = Theory.scaleNotes(huzam)
        val fromRoot = notes.map { it.midi - notes.first().midi }
        assertEquals(listOf(0.0, 1.5, 3.5, 4.5, 7.5, 8.5, 10.5, 12.0), fromRoot)
    }

    @Test
    fun absoluteNamesSpellAsFlats() {
        assertEquals("D♭4", Theory.midiLabel(61))
        assertEquals("E♭3", Theory.midiLabel(51))
        assertEquals("G♭3", Theory.midiLabel(54))
        assertEquals("A♭4", Theory.midiLabel(68))
        assertEquals("B♭2", Theory.midiLabel(46))
        val spelling = Theory.rootSpelling(6.0)
        assertEquals("G", spelling.first)
        assertEquals(-1.0, spelling.second, 0.01)
    }

    @Test
    fun everyBuiltInScoreParses() {
        for (score in Theory.builtInScores) {
            val notes = Theory.parseMelody(score.melody)
            assertTrue("${score.title} should parse notes", notes.isNotEmpty())
        }
        val hijaz = Theory.builtInScores.first { it.id == "hijaz-study" }
        val notes = Theory.parseMelody(hijaz.melody)
        assertTrue("Hijaz exercise should include accidentals", notes.any { it.alter != 0.0 })
    }

    @Test
    fun musicXmlAndMidiAreGenerated() {
        val notes = Theory.parseMelody(Theory.builtInScores.first().melody)
        val xml = ScoreExport.musicXml("Ode", notes, 100)
        assertTrue(xml.contains("<score-partwise"))
        assertTrue(xml.contains("<pitch>"))
        val midi = ScoreExport.midi("Ode", notes, 100)
        assertEquals('M'.code.toByte(), midi[0])
        assertEquals('T'.code.toByte(), midi[1])
        assertEquals('h'.code.toByte(), midi[2])
        assertEquals('d'.code.toByte(), midi[3])
        assertTrue(midi.size > 40)
    }

    @Test
    fun transcribesGeneratedTone(): Unit = runBlocking {
        val file = File.createTempFile("qanun-tone", ".wav")
        writeTone(file, 440.0, 1.4)
        val result = AudioTranscriber.transcribe(file, "Test tone", a4 = 440.0, tempo = 92)
        assertTrue("Expected at least one note", result.notes.isNotEmpty())
        val midi = result.notes.first().midi.toInt()
        assertTrue("Expected a pitch near A4, got $midi", midi in 68..70)
        file.delete()
    }

    private fun writeTone(file: File, frequency: Double, seconds: Double) {
        val sampleRate = 44100
        val count = (sampleRate * seconds).toInt()
        val data = ByteArray(count * 2)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val envelope = minOf(1.0, t / 0.01) * kotlin.math.exp(-2.2 * t / seconds)
            val value = (0.35 * envelope * (sin(2 * PI * frequency * t) + 0.25 * sin(4 * PI * frequency * t)) * Short.MAX_VALUE).toInt()
            data[i * 2] = (value and 0xff).toByte()
            data[i * 2 + 1] = ((value shr 8) and 0xff).toByte()
        }
        val buffer = ByteBuffer.allocate(44 + data.size).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".toByteArray())
        buffer.putInt(36 + data.size)
        buffer.put("WAVE".toByteArray())
        buffer.put("fmt ".toByteArray())
        buffer.putInt(16)
        buffer.putShort(1)
        buffer.putShort(1)
        buffer.putInt(sampleRate)
        buffer.putInt(sampleRate * 2)
        buffer.putShort(2)
        buffer.putShort(16)
        buffer.put("data".toByteArray())
        buffer.putInt(data.size)
        buffer.put(data)
        file.writeBytes(buffer.array())
    }
}
