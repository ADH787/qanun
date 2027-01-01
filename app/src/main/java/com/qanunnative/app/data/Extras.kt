package com.qanunnative.app.data

import com.qanunnative.app.i18n.AppLang
import java.time.LocalDate
import kotlin.math.abs

/** Extra music data and helpers: jins playback, sayr phrases, iqaʿat, tunings, glossary. */
object Extras {
    // ── Quarter-tone / microtonal intervals ─────────────────────────────
    data class MicroInterval(
        val id: String,
        val name: String,
        val nameAr: String,
        val semitones: Double,
        val short: String,
    ) {
        fun displayName(): String = if (AppLang.isArabic) nameAr else name
    }

    val microIntervals = listOf(
        MicroInterval("q1", "Quarter tone", "ربع تون", 0.5, "¼t"),
        MicroInterval("q3", "Neutral second", "ثانية محايدة", 1.5, "¾t"),
        MicroInterval("q5", "2½ semitones", "تون ونصف", 2.5, "2½"),
        MicroInterval("q7", "Neutral third", "ثالثة محايدة", 3.5, "3½"),
        MicroInterval("q9", "4½ semitones", "أربعة أنصاف ونصف", 4.5, "4½"),
        MicroInterval("q13", "Neutral fifth", "خامسة محايدة", 6.5, "6½"),
    )

    // ── Ajnas ───────────────────────────────────────────────────────────
    data class JinsDef(
        val id: String,
        val name: String,
        val nameAr: String,
        val intervals: List<Double>,
        val size: Int,
    ) {
        fun displayName(): String = if (AppLang.isArabic) nameAr else name
    }

    val jinsDefs = listOf(
        JinsDef("rast", "Rast", "راست", listOf(0.0, 2.0, 3.5, 5.0, 7.0), 5),
        JinsDef("nahawand", "Nahawand", "نهاوند", listOf(0.0, 2.0, 3.0, 5.0, 7.0), 5),
        JinsDef("ajam", "Ajam", "عجم", listOf(0.0, 2.0, 4.0, 5.0, 7.0), 5),
        JinsDef("nikriz", "Nikriz", "نكريز", listOf(0.0, 2.0, 3.0, 6.0), 4),
        JinsDef("bayati", "Bayati", "بياتي", listOf(0.0, 1.5, 3.0, 5.0), 4),
        JinsDef("kurd", "Kurd", "كرد", listOf(0.0, 1.0, 3.0, 5.0), 4),
        JinsDef("hijaz", "Hijaz", "حجاز", listOf(0.0, 1.0, 4.0, 5.0), 4),
        JinsDef("saba", "Saba", "صبا", listOf(0.0, 1.5, 3.0, 4.0), 4),
        JinsDef("sikah", "Sikah", "سيكاه", listOf(0.0, 1.5, 3.5), 3),
    )

    fun jinsDef(label: String): JinsDef? {
        val name = label.substringBefore(" on ").trim().lowercase()
        return jinsDefs.firstOrNull { it.name.lowercase() == name }
    }

    fun lowerJinsCount(scale: Theory.ScaleDef): Int =
        jinsDef(scale.jins.firstOrNull() ?: "")?.size ?: 4

    fun upperJinsStart(scale: Theory.ScaleDef, notes: List<Theory.ScaleNote>): Int {
        val label = scale.jins.getOrNull(1) ?: return (lowerJinsCount(scale) - 1).coerceAtLeast(0)
        val root = Regex("on ([A-G])").find(label)?.groupValues?.getOrNull(1) ?: return 3
        val found = notes.indexOfFirst { it.letter.equals(root, ignoreCase = true) && it.degree <= 7 }
        return if (found >= 0) found else 3
    }

    /** The exact slice of [notes] that makes the lower (0) or upper (1) jins. */
    fun jinsNotes(scale: Theory.ScaleDef, notes: List<Theory.ScaleNote>, upper: Boolean): List<Theory.ScaleNote> {
        if (notes.isEmpty()) return emptyList()
        return if (!upper) {
            notes.take(lowerJinsCount(scale).coerceAtMost(notes.size))
        } else {
            val start = upperJinsStart(scale, notes)
            notes.drop(start).take(4).ifEmpty { notes.takeLast(4) }
        }
    }

    fun jinsSequence(scale: Theory.ScaleDef, notes: List<Theory.ScaleNote>, upper: Boolean): List<Pair<Double, Double>> {
        val slice = jinsNotes(scale, notes, upper)
        if (slice.isEmpty()) return emptyList()
        return slice.mapIndexed { i, n -> n.midi to if (i == slice.lastIndex) 1.6 else 0.7 }
    }

    /** A short sayr phrase: climb through lower + upper jins, then return home. */
    fun sayrSequence(scale: Theory.ScaleDef, notes: List<Theory.ScaleNote>): List<Pair<Double, Double>> {
        if (notes.isEmpty()) return emptyList()
        val lower = lowerJinsCount(scale)
        val start = upperJinsStart(scale, notes)
        val top = maxOf(lower - 1, start + 3).coerceIn(0, notes.lastIndex)
        val up = (0..top).map { notes[it] }
        val down = (top - 1 downTo 0).map { notes[it] }
        val idxPeak = up.size - 1
        return (up + down).mapIndexed { i, n ->
            val beats = when (i) {
                idxPeak -> 1.2
                0 -> 0.9
                else -> 0.55
            }
            n.midi to beats
        }
    }

    // ── Root choices ────────────────────────────────────────────────────
    val rootOptions: List<Double> = listOf(
        0.0, 1.0, 2.0, 3.0, 3.5, 4.0, 5.0, 6.0, 7.0, 8.0, 9.0, 10.0, 10.5, 11.0,
    )

    fun rootName(rootPc: Double, notation: String): String {
        val (letter, alter, _) = Theory.rootSpelling(rootPc)
        return Theory.noteLabel(letter, alter, notation)
    }

    // ── Maqam of the day ────────────────────────────────────────────────
    fun maqamOfDay(date: LocalDate = LocalDate.now()): Theory.ScaleDef {
        val index = Math.floorMod(date.toEpochDay(), Theory.maqams.size.toLong()).toInt()
        return Theory.maqams[index]
    }

    // ── Suggested chords from a scale ───────────────────────────────────
    data class ChordIdea(val label: String, val midis: List<Double>)

    fun suggestedChords(notes: List<Theory.ScaleNote>): List<ChordIdea> {
        val seven = notes.dropLast(1)
        if (seven.size < 7) return emptyList()
        return listOf(0, 3, 4).map { start ->
            val triad = listOf(0, 2, 4).map { seven[(start + it) % 7] }
            val label = triad.joinToString(" · ") { it.name }
            ChordIdea(label, triad.map { it.midi })
        }
    }

    // ── Lever matching for the mandal lab ───────────────────────────────
    fun matchScalesForLevers(states: Map<String, Double>): List<Theory.ScaleDef> =
        Theory.allScales.filter { scale ->
            val target = Theory.leverStatesFor(scale)
            Theory.letterNames.all { l ->
                abs((target[l] ?: 0.0) - (states[l] ?: 0.0)) < 0.01
            }
        }

    // ── Iqaʿat (metronome patterns) ─────────────────────────────────────
    data class IqaDef(
        val id: String,
        val name: String,
        val nameAr: String,
        val pattern: List<String>, // D = dum, T = tak, - = rest
    ) {
        fun displayName(): String = if (AppLang.isArabic) nameAr else name
        fun patternText(): String = pattern.joinToString(" ") {
            when (it) {
                "D" -> if (AppLang.isArabic) "دُم" else "D"
                "T" -> if (AppLang.isArabic) "تَك" else "T"
                else -> "·"
            }
        }
    }

    val iqaAt = listOf(
        IqaDef("maqsum", "Maqsum", "مقسوم", listOf("D", "T", "-", "T", "D", "-", "T", "-")),
        IqaDef("baladi", "Baladi", "بلدي", listOf("D", "D", "-", "T", "D", "-", "T", "-")),
        IqaDef("saidi", "Saidi", "صعيدي", listOf("D", "-", "T", "-", "D", "-", "T", "-")),
        IqaDef("masmudi", "Masmudi", "مسمودي", listOf("D", "D", "T", "T", "D", "-", "T", "-")),
        IqaDef("ayyub", "Ayyub", "أيوب", listOf("D", "-", "-", "T", "D", "-", "T", "-")),
        IqaDef("wahda", "Wahda", "وحدة", listOf("D", "-", "T", "-")),
    )

    // ── Tunings for oud and guitar (test instruments) ───────────────────
    data class TuningPreset(
        val id: String,
        val name: String,
        val nameAr: String,
        val strings: List<Theory.OpenString>,
    ) {
        fun displayName(): String = if (AppLang.isArabic) nameAr else name
    }

    private fun str(midi: Int, name: String) = Theory.OpenString(midi, name)

    val oudTunings = listOf(
        TuningPreset(
            "arabic", "Arabic standard", "عربي قياسي",
            listOf(str(36, "C2"), str(41, "F2"), str(45, "A2"), str(50, "D3"), str(55, "G3"), str(60, "C4")),
        ),
        TuningPreset(
            "older-arabic", "Older Arabic", "عربي قديم",
            listOf(str(38, "D2"), str(43, "G2"), str(45, "A2"), str(50, "D3"), str(55, "G3"), str(60, "C4")),
        ),
        TuningPreset(
            "high-arabic", "Higher Arabic", "عربي مرتفع",
            listOf(str(41, "F2"), str(45, "A2"), str(50, "D3"), str(55, "G3"), str(60, "C4"), str(65, "F4")),
        ),
        TuningPreset(
            "turkish", "Turkish", "تركي",
            listOf(str(37, "C♯2"), str(42, "F♯2"), str(47, "B2"), str(52, "E3"), str(57, "A3"), str(62, "D4")),
        ),
    )

    val guitarTunings = listOf(
        TuningPreset(
            "standard", "Standard (E A D G B E)", "قياسي (E A D G B E)",
            listOf(str(40, "E2"), str(45, "A2"), str(50, "D3"), str(55, "G3"), str(59, "B3"), str(64, "E4")),
        ),
        TuningPreset(
            "drop-d", "Drop D (D A D G B E)", "درُب D (D A D G B E)",
            listOf(str(38, "D2"), str(45, "A2"), str(50, "D3"), str(55, "G3"), str(59, "B3"), str(64, "E4")),
        ),
        TuningPreset(
            "half-step", "Half-step down", "نصف تون أخفض",
            listOf(str(39, "E♭2"), str(44, "A♭2"), str(49, "D♭3"), str(54, "G♭3"), str(58, "B♭3"), str(63, "E♭4")),
        ),
        TuningPreset(
            "dadgad", "DADGAD", "DADGAD",
            listOf(str(38, "D2"), str(45, "A2"), str(50, "D3"), str(55, "G3"), str(57, "A3"), str(62, "D4")),
        ),
        TuningPreset(
            "open-g", "Open G (D G D G B D)", "صول مفتوح (D G D G B D)",
            listOf(str(38, "D2"), str(43, "G2"), str(50, "D3"), str(55, "G3"), str(59, "B3"), str(62, "D4")),
        ),
    )

    fun tuning(list: List<TuningPreset>, id: String): TuningPreset =
        list.firstOrNull { it.id == id } ?: list.first()

    fun guitarStrings(prefs: QanunPrefs): List<Theory.OpenString> =
        tuning(guitarTunings, prefs.guitarTuning).strings

    fun oudStrings(prefs: QanunPrefs): List<Theory.OpenString> =
        tuning(oudTunings, prefs.oudTuning).strings

    /** Open strings for the tuner, taking the selected oud/guitar tuning and capo into account. */
    fun openStrings(prefs: QanunPrefs): List<Theory.OpenString> = when (prefs.instrument) {
        Theory.Instrument.QANUN -> Theory.qanunStrings.map { Theory.OpenString(it.midi, it.name) }
        Theory.Instrument.OUD -> oudStrings(prefs)
        Theory.Instrument.GUITAR -> guitarStrings(prefs).map {
            Theory.OpenString(it.midi + prefs.guitarCapo, it.name)
        }
    }

    // ── Glossary ────────────────────────────────────────────────────────
    data class GlossaryTerm(val term: String, val termAr: String, val def: String, val defAr: String)

    val glossary = listOf(
        GlossaryTerm(
            "Maqam", "مقام",
            "A modal system: a scale with characteristic melodic behaviour, starting note and routes of development.",
            "نظام مقامي: سلّم ذو سلوك لحني مميز وقرار ومسارات تطوير خاصة به.",
        ),
        GlossaryTerm(
            "Jins", "جنس",
            "A small melodic cell of three to five notes (such as Rast, Bayati or Hijaz). A maqam is usually a lower jins plus an upper jins.",
            "خلية لحنية صغيرة من ثلاث إلى خمس نغمات (مثل راست وبياتي وحجاز). يُبنى المقام عادةً من جنس سفلي وجنس علوي.",
        ),
        GlossaryTerm(
            "Ghammaz", "غمّاز",
            "The pivot note at the top of the lower jins where the upper jins begins.",
            "النغمة المحورية في أعلى الجنس السفلي حيث يبدأ الجنس العلوي.",
        ),
        GlossaryTerm(
            "Sayr", "سير",
            "The melodic course of a maqam: how it opens, rises to the ghammaz, explores the upper jins and returns home.",
            "المسار اللحني للمقام: كيف يبدأ ويصعد إلى الغمّاز ويستكشف الجنس العلوي ثم يعود إلى القرار.",
        ),
        GlossaryTerm(
            "Qarar", "قرار",
            "The tonic or home note of a maqam.",
            "النغمة الأساسية التي يستقر عليها المقام.",
        ),
        GlossaryTerm(
            "Ajnas", "أجناس",
            "Plural of jins — the building blocks from which maqamat are assembled.",
            "جمع جنس — اللبنات التي تُركّب منها المقامات.",
        ),
        GlossaryTerm(
            "Mandal", "مندل",
            "A small lever on the qanun that raises a course by a quarter tone. Pulling a lever shortens the string's speaking length.",
            "ذراع صغير في القانون يرفع صوت المجموعة الوترية ربع تون. سحب المندل يقصّر الطول المهتز للوتر.",
        ),
        GlossaryTerm(
            "ʿUrab", "عُرب",
            "The Arabic name for the qanun's pitch-changing levers (mandals).",
            "الاسم العربي لمناديل القانون التي تغيّر الطبقة.",
        ),
        GlossaryTerm(
            "Iqaʿ", "إيقاع",
            "A rhythmic cycle in Arabic music, built from dum (deep) and tak (bright) strokes.",
            "دورة إيقاعية في الموسيقى العربية تُبنى من ضربتَي دُم (غليظة) وتَك (حادّة).",
        ),
        GlossaryTerm(
            "Quarter tone", "ربع تون",
            "Half a semitone (50 cents); the basic microtonal step in Arabic scales such as Rast and Bayati.",
            "نصف نصف التون (50 سنتاً)؛ الخطوة الدقيقة الأساسية في السلالم العربية كالراست والبياتي.",
        ),
        GlossaryTerm(
            "Jins Saba", "جنس صبا",
            "A four-note jins with a lowered fourth degree, giving its distinctive lamenting colour.",
            "جنس من أربع نغمات برابعة منخفضة يمنحه لونه النائح المميز.",
        ),
        GlossaryTerm(
            "Nahawand", "نهاوند",
            "A maqam family close to the Western minor scale, often paired with Hijaz or Kurd on the ghammaz.",
            "عائلة مقامية قريبة من السلّم الصغير الغربي، وكثيراً ما تُقرن بالحجاز أو الكرد على الغمّاز.",
        ),
    )
}
