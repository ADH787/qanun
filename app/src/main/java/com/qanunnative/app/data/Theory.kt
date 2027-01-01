package com.qanunnative.app.data

import com.qanunnative.app.i18n.AppLang
import com.qanunnative.app.i18n.loc
import com.qanunnative.app.i18n.ltr
import com.qanunnative.app.i18n.tr
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Music theory, maqam, qanun, oud/guitar test data and library data for the native app.
 *
 * Maqam intervals, ajnas and the lever (mandal) model follow the
 * jins-driven Arabic-music model also used by the interactive qanun at
 * https://github.com/joetessy/qanun — a maqam is a lower jins on the
 * tonic plus an upper jins on the ghammāz, and every qanun course
 * reaches two quarter-tones either side of its natural (♭ · ½♭ · ♮ · ½♯ · ♯).
 * Absolute note names spell with flats, the Arabic convention.
 */
object Theory {
    val letterNames = listOf("C", "D", "E", "F", "G", "A", "B")
    val letterSemitones = listOf(0, 2, 4, 5, 7, 9, 11)
    val solfegeNamesEn = listOf("Do", "Ré", "Mi", "Fa", "Sol", "La", "Si")
    val solfegeNamesAr = listOf("دو", "ري", "مي", "فا", "صول", "لا", "سي")
    val solfegeNames: List<String>
        get() = if (AppLang.isArabic) solfegeNamesAr else solfegeNamesEn

    /** Flat-spelled absolute pitch classes — Arabic notation favours flats. */
    val allPitchNames = listOf("C", "D♭", "D", "E♭", "E", "F", "G♭", "G", "A♭", "A", "B♭", "B")

    data class ScaleDef(
        val id: String,
        val name: String,
        val arabic: String,
        val family: String,
        val familyAr: String,
        val mood: String,
        val moodAr: String,
        val description: String,
        val descriptionAr: String,
        val intervals: List<Double>,
        val jins: List<String> = emptyList(),
        val jinsAr: List<String> = emptyList(),
        val rootPc: Double = 0.0,
        val maqam: Boolean = true
    ) {
        val kind: String get() = if (maqam) "Arabic maqam" else "Western scale"
        fun displayName(): String = if (AppLang.isArabic) arabic.ifBlank { name } else name
        fun secondaryName(): String = if (AppLang.isArabic) "" else arabic
        fun localFamily(): String = loc(family, familyAr)
        fun localMood(): String = loc(mood, moodAr)
        fun localDescription(): String = loc(description, descriptionAr)
        fun localKind(): String = if (maqam) tr("Arabic maqam", "مقام عربي") else tr("Western scale", "سلّم غربي")
        fun localJins(): List<String> =
            if (AppLang.isArabic && jinsAr.size == jins.size) jinsAr else jins
    }

    data class ScaleNote(
        val degree: Int,
        val midi: Double,
        val letter: String,
        val alter: Double,
        val octave: Int,
        val name: String,
        val fullName: String,
        val frequency: Double
    )

    data class TunerReading(
        val valid: Boolean = false,
        val freq: Double = 0.0,
        val cents: Double = 0.0,
        val midi: Int = -1,
        val target: Double = 0.0,
        val label: String = "—",
        val octave: Int = 0,
        val letter: String = "C",
        val alter: Int = 0
    )

    data class QanunCourse(
        val index: Int,
        val midi: Int,
        val letter: String,
        val octave: Int,
        val name: String,
        val mandals: Int
    )

    data class MelodyNote(
        val letter: String,
        val alter: Double,
        val octave: Int,
        val beats: Double,
        val rest: Boolean = false,
        val midi: Double
    )

    data class ScoreDef(
        val id: String,
        val title: String,
        val titleAr: String,
        val composer: String,
        val composerAr: String,
        val category: String,
        val categoryAr: String,
        val region: String,
        val regionAr: String,
        val era: String,
        val eraAr: String,
        val difficulty: String,
        val difficultyAr: String,
        val license: String,
        val licenseAr: String,
        val time: Pair<Int, Int> = 4 to 4,
        val tempo: Int = 92,
        val description: String,
        val descriptionAr: String,
        val melody: String,
        val clef: String = "treble"
    ) {
        fun displayTitle(): String = loc(title, titleAr)
        fun displayComposer(): String = loc(composer, composerAr)
        fun displayCategory(): String = loc(category, categoryAr)
        fun displayRegion(): String = loc(region, regionAr)
        fun displayEra(): String = loc(era, eraAr)
        fun displayDifficulty(): String = loc(difficulty, difficultyAr)
        fun displayLicense(): String = loc(license, licenseAr)
        fun displayDescription(): String = loc(description, descriptionAr)
    }

    data class IntervalDef(
        val semitones: Int,
        val name: String,
        val nameAr: String,
        val short: String
    ) {
        fun displayName(): String = loc(name, nameAr)
    }

    data class ChordDef(
        val name: String,
        val nameAr: String,
        val symbol: String,
        val intervals: List<Int>
    ) {
        fun displayName(): String = loc(name, nameAr)
    }

    // ── Maqams ──────────────────────────────────────────────────────────
    // Each maqam is a lower jins on the tonic plus an upper jins on the
    // ghammāz (the pivot at the top of the lower jins). Roots are the
    // conventional Arabic starting pitches; intervals include 24-TET
    // quarter tones (0.5 semitone).
    val maqams = listOf(
        ScaleDef(
            id = "rast", name = "Rast", arabic = "راست",
            family = "Rast", familyAr = "راست",
            mood = "Pride, calm, soundness", moodAr = "اعتزاز، سكينة، رصانة",
            description = "The parent of the Rast family and one of the central maqams. Its half-flat third and seventh give the scale its open, dignified colour; Rast on the tonic is answered by Rast on the ghammāz.",
            descriptionAr = "أب عائلة الراست وأحد المقامات المركزية. تمنحه درجتاه الثالثة والسابعة نصف المنخفضتين لوناً مفتوحاً مهيباً؛ وراست على القرار يجيبه راست على الغمّاز.",
            intervals = listOf(0.0, 2.0, 3.5, 5.0, 7.0, 9.0, 10.5, 12.0),
            jins = listOf("Rast on C (C–G)", "Rast on G (G–C)"),
            jinsAr = listOf("راست على دو (دو–صول)", "راست على صول (صول–دو)"),
            rootPc = 0.0
        ),
        ScaleDef(
            id = "mahur", name = "Mahur", arabic = "ماهور",
            family = "Rast", familyAr = "راست",
            mood = "Majestic, bright, resolved", moodAr = "مهيب، مشرق، راسخ",
            description = "Rast with Ajam on the ghammāz, raising the seventh to a major leading tone. It is the closest Arabic relative of the Western major scale and carries a majestic, ceremonial air.",
            descriptionAr = "راست مع عجم على الغمّاز، فترتفع السابعة إلى حساسة كبرى. هو أقرب المقامات العربية إلى السلّم الكبير الغربي، ويحمل طابعاً مهيباً احتفالياً.",
            intervals = listOf(0.0, 2.0, 3.5, 5.0, 7.0, 9.0, 11.0, 12.0),
            jins = listOf("Rast on C (C–G)", "Ajam on G (G–C)"),
            jinsAr = listOf("راست على دو (دو–صول)", "عجم على صول (صول–دو)"),
            rootPc = 0.0
        ),
        ScaleDef(
            id = "suznak", name = "Suznak", arabic = "سوزناك",
            family = "Rast", familyAr = "راست",
            mood = "Longing under serenity", moodAr = "شوق تحت سكينة",
            description = "Rast's calm lower pentachord answered by Hijaz on the ghammāz. The mix of serenity and longing makes it a favourite closing maqam of the wasla suite.",
            descriptionAr = "خماسي راست الهادئ يجيبه حجاز على الغمّاز. يمازج السكون والشوق فيجعله مقاماً محبباً لختم وصلة الطرب.",
            intervals = listOf(0.0, 2.0, 3.5, 5.0, 7.0, 8.0, 11.0, 12.0),
            jins = listOf("Rast on C (C–G)", "Hijaz on G (G–C)"),
            jinsAr = listOf("راست على دو (دو–صول)", "حجاز على صول (صول–دو)"),
            rootPc = 0.0
        ),
        ScaleDef(
            id = "nairuz", name = "Nairuz", arabic = "نيروز",
            family = "Rast", familyAr = "راست",
            mood = "Gentle, wandering, tender", moodAr = "لطيف، متجوّل، رقيق",
            description = "Rast with Bayati on the ghammāz. The half-flat sixth softens the top of the scale and gives the maqam its gentle, wandering character.",
            descriptionAr = "راست مع بياتي على الغمّاز. تلطّف السادسة نصف المنخفضة أعلى السلّم وتمنح المقام طابعه الرقيق المتجوّل.",
            intervals = listOf(0.0, 2.0, 3.5, 5.0, 7.0, 8.5, 10.0, 12.0),
            jins = listOf("Rast on C (C–G)", "Bayati on G (G–C)"),
            jinsAr = listOf("راست على دو (دو–صول)", "بياتي على صول (صول–دو)"),
            rootPc = 0.0
        ),
        ScaleDef(
            id = "bayati", name = "Bayati", arabic = "بياتي",
            family = "Bayati", familyAr = "بياتي",
            mood = "Vitality, intimacy, joy", moodAr = "حيوية، حميمية، فرح",
            description = "A very common maqam in the Levant and in religious chant. The half-flat second is the signature; the upper jins is usually Nahawand or Rast on the ghammāz.",
            descriptionAr = "مقام شائع جداً في بلاد الشام وفي الإنشاد الديني. الثانية نصف المنخفضة هي بصمته، والجنيس العلوي عادةً نهاوند أو راست على الغمّاز.",
            intervals = listOf(0.0, 1.5, 3.0, 5.0, 7.0, 8.0, 10.0, 12.0),
            jins = listOf("Bayati on D (D–G)", "Nahawand on G (G–C)"),
            jinsAr = listOf("بياتي على ري (ري–صول)", "نهاوند على صول (صول–دو)"),
            rootPc = 2.0
        ),
        ScaleDef(
            id = "bayati-shuri", name = "Bayati Shuri", arabic = "بياتي شوري",
            family = "Bayati", familyAr = "بياتي",
            mood = "Restless, plaintive, charged", moodAr = "قلِق، شجٍ، مشحون",
            description = "Bayati with Hijaz on the ghammāz. The augmented second between the flat sixth and the natural seventh gives this variant its restless, plaintive edge.",
            descriptionAr = "بياتي مع حجاز على الغمّاز. الثانية الزائدة بين السادسة المنخفضة والسابعة الطبيعية تمنح هذه الصيغة حدّتها الشجية القلِقة.",
            intervals = listOf(0.0, 1.5, 3.0, 5.0, 6.0, 9.0, 10.0, 12.0),
            jins = listOf("Bayati on D (D–G)", "Hijaz on G (G–C)"),
            jinsAr = listOf("بياتي على ري (ري–صول)", "حجاز على صول (صول–دو)"),
            rootPc = 2.0
        ),
        ScaleDef(
            id = "hijaz", name = "Hijaz", arabic = "حجاز",
            family = "Hijaz", familyAr = "حجاز",
            mood = "Distant desert, longing, drama", moodAr = "صحراء نائية، شوق، دراما",
            description = "The augmented second between the second and third degrees is the unmistakable Hijaz colour, answered by Nahawand on the ghammāz. Close to the Western Phrygian dominant.",
            descriptionAr = "الثانية الزائدة بين الدرجتين الثانية والثالثة هي لون الحجاز الذي لا يُخطئه السمع، ويجيبه نهاوند على الغمّاز. قريب من السلّم الفريجي السائد الغربي.",
            intervals = listOf(0.0, 1.0, 4.0, 5.0, 7.0, 8.0, 10.0, 12.0),
            jins = listOf("Hijaz on D (D–G)", "Nahawand on G (G–C)"),
            jinsAr = listOf("حجاز على ري (ري–صول)", "نهاوند على صول (صول–دو)"),
            rootPc = 2.0
        ),
        ScaleDef(
            id = "hijazkar", name = "Hijazkar", arabic = "حجاز كار",
            family = "Hijaz", familyAr = "حجاز",
            mood = "Dramatic, ceremonial, intense", moodAr = "درامي، احتفالي، متوهّج",
            description = "Hijaz with Nikriz on the ghammāz. The raised fourth wraps under the home to become a raised leading tone on every degree-one course, sharpening Hijaz's drama into something ceremonial.",
            descriptionAr = "حجاز مع نكريز على الغمّاز. الرابعة المرفوعة تلتف تحت القرار فتصير حساسة مرفوعة في كل أوتار الدرجة الأولى، فتشتد درامية الحجاز إلى طابع احتفالي.",
            intervals = listOf(0.0, 1.0, 4.0, 5.0, 7.0, 8.0, 11.0, 12.0),
            jins = listOf("Hijaz on D (D–G)", "Nikriz on G (G–C♯)"),
            jinsAr = listOf("حجاز على ري (ري–صول)", "نكريز على صول (صول–دو♯)"),
            rootPc = 2.0
        ),
        ScaleDef(
            id = "zanjaran", name = "Zanjaran", arabic = "زنجران",
            family = "Hijaz", familyAr = "حجاز",
            mood = "Bright, dance-like, festive", moodAr = "مشرق، راقص، احتفالي",
            description = "Hijaz with Ajam on the ghammāz: B natural replaces Hijaz's B♭ and the upper tetrachord brightens into a major colour, giving a festive, dance-like maqam heard in processions.",
            descriptionAr = "حجاز مع عجم على الغمّاز: تحلّ السي الطبيعية محلّ السي المنخفضة في الحجاز، فيشرق الرباعي العلوي بلون كبير، ويمنح المقام طابعاً احتفالياً راقصاً يُسمع في المواكب.",
            intervals = listOf(0.0, 1.0, 4.0, 5.0, 7.0, 9.0, 10.0, 12.0),
            jins = listOf("Hijaz on D (D–G)", "Ajam on G (G–C)"),
            jinsAr = listOf("حجاز على ري (ري–صول)", "عجم على صول (صول–دو)"),
            rootPc = 2.0
        ),
        ScaleDef(
            id = "kurd", name = "Kurd", arabic = "كرد",
            family = "Kurd", familyAr = "كرد",
            mood = "Direct, austere, folk-like", moodAr = "مباشر، جاف، شعبي",
            description = "Kurd is the Arabic Phrygian: a lowered second over a minor third, answered by Nahawand on the ghammāz. It is common in folk songs that want an unadorned modal colour.",
            descriptionAr = "الكرد هو الفريجي العربي: ثانية منخفضة فوق ثالثة صغرى، ويجيبه نهاوند على الغمّاز. شائع في الأغاني الشعبية التي تريد لوناً مقامياً خالصاً بلا زخرفة.",
            intervals = listOf(0.0, 1.0, 3.0, 5.0, 7.0, 8.0, 10.0, 12.0),
            jins = listOf("Kurd on D (D–G)", "Nahawand on G (G–C)"),
            jinsAr = listOf("كرد على ري (ري–صول)", "نهاوند على صول (صول–دو)"),
            rootPc = 2.0
        ),
        ScaleDef(
            id = "hijazkar-kurd", name = "Hijazkar Kurd", arabic = "حجاز كار كرد",
            family = "Kurd", familyAr = "كرد",
            mood = "Tense, processional, dark", moodAr = "مشدود، موكبي، داكن",
            description = "Kurd with Nikriz on the ghammāz. The raised seventh sits under the tonic as well as above it, giving a tense, processional colour heard in zar and folk contexts.",
            descriptionAr = "كرد مع نكريز على الغمّاز. تستقر السابعة المرفوعة تحت القرار وفوقه معاً، فتمنح لوناً مشدوداً موكبياً يُسمع في مجالس الذكر والأجواء الشعبية.",
            intervals = listOf(0.0, 1.0, 3.0, 5.0, 7.0, 8.0, 11.0, 12.0),
            jins = listOf("Kurd on D (D–G)", "Nikriz on G (G–C♯)"),
            jinsAr = listOf("كرد على ري (ري–صول)", "نكريز على صول (صول–دو♯)"),
            rootPc = 2.0
        ),
        ScaleDef(
            id = "nahawand", name = "Nahawand", arabic = "نهاوند",
            family = "Nahawand", familyAr = "نهاوند",
            mood = "Tender, reflective, familiar", moodAr = "رقيق، متأمّل، مألوف",
            description = "The Arabic counterpart of the harmonic minor: Nahawand on the tonic answered by Hijaz on the ghammāz. In sayr the upper jins often falls to Kurd, giving the natural-minor shape.",
            descriptionAr = "النظير العربي للسلّم الصغير الهارموني: نهاوند على القرار يجيبه حجاز على الغمّاز. وكثيراً ما يهبط الجنيس العلوي في السير إلى كرد فيأخذ شكل السلّم الصغير الطبيعي.",
            intervals = listOf(0.0, 2.0, 3.0, 5.0, 7.0, 8.0, 11.0, 12.0),
            jins = listOf("Nahawand on C (C–G)", "Hijaz on G (G–C)"),
            jinsAr = listOf("نهاوند على دو (دو–صول)", "حجاز على صول (صول–دو)"),
            rootPc = 0.0
        ),
        ScaleDef(
            id = "ushaq-masri", name = "ʿUshaq Masri", arabic = "عشاق مصري",
            family = "Nahawand", familyAr = "نهاوند",
            mood = "Wistful, warm, songful", moodAr = "حنين، دفء، غنائية",
            description = "Nahawand with Bayati on the ghammāz: the sixth drops to a half-flat and warms the minor with a vocal, wistful quality. A staple of the Egyptian song repertoire.",
            descriptionAr = "نهاوند مع بياتي على الغمّاز: تهبط السادسة إلى نصف المنخفضة فتدفئ الصغرى بمسحة غنائية حانية. من أعمدة الأغنية المصرية.",
            intervals = listOf(0.0, 2.0, 3.0, 5.0, 7.0, 8.5, 10.0, 12.0),
            jins = listOf("Nahawand on C (C–G)", "Bayati on G (G–C)"),
            jinsAr = listOf("نهاوند على دو (دو–صول)", "بياتي على صول (صول–دو)"),
            rootPc = 0.0
        ),
        ScaleDef(
            id = "nikriz", name = "Nikriz", arabic = "نكريز",
            family = "Nawa Athar", familyAr = "نوى أثر",
            mood = "Cunning, bittersweet, ornamental", moodAr = "ماكر، حلو المرارة، مزدان",
            description = "Nikriz combines a minor third with a raised fourth, answered by Nahawand on the ghammāz. It is a favourite for instrumental taqasim and bittersweet modulations.",
            descriptionAr = "يجمع نكريز بين الثالثة الصغرى والرابعة المرفوعة، ويجيبه نهاوند على الغمّاز. محبب في التقاسيم الآلية والانتقالات الحلوة المرارة.",
            intervals = listOf(0.0, 2.0, 3.0, 6.0, 7.0, 9.0, 10.0, 12.0),
            jins = listOf("Nikriz on C (C–F♯)", "Nahawand on G (G–C)"),
            jinsAr = listOf("نكريز على دو (دو–فا♯)", "نهاوند على صول (صول–دو)"),
            rootPc = 0.0
        ),
        ScaleDef(
            id = "nawa-athar", name = "Nawa Athar", arabic = "نوى أثر",
            family = "Nawa Athar", familyAr = "نوى أثر",
            mood = "Mysterious, arching, dramatic", moodAr = "غامض، مقوّس، درامي",
            description = "The best-known maqam of its family: Nikriz on the tonic answered by Hijaz on the ghammāz. The raised fourth and major seventh create a wide, arching scale with a strong pull to the tonic.",
            descriptionAr = "أشهر مقامات عائلته: نكريز على القرار يجيبه حجاز على الغمّاز. تصنع الرابعة المرفوعة والسابعة الكبرى سلّماً واسعاً مقوّساً بشدّة قوية نحو القرار.",
            intervals = listOf(0.0, 2.0, 3.0, 6.0, 7.0, 8.0, 11.0, 12.0),
            jins = listOf("Nikriz on C (C–F♯)", "Hijaz on G (G–C)"),
            jinsAr = listOf("نكريز على دو (دو–فا♯)", "حجاز على صول (صول–دو)"),
            rootPc = 0.0
        ),
        ScaleDef(
            id = "ajam", name = "Ajam", arabic = "عجم",
            family = "Ajam", familyAr = "عجم",
            mood = "Bright, open, celebratory", moodAr = "مشرق، منفتح، احتفالي",
            description = "Ajam is the Arabic major scale, conventionally rendered on B♭. It is used for bright instrumental pieces and festive songs, with Ajam answering itself on the ghammāz.",
            descriptionAr = "عجم هو السلّم الكبير العربي، ويُعزف تقليدياً على السي المنخفضة. يُستخدم في القطع الآلية المشرقة والأغاني الاحتفالية، ويجيبه عجم على الغمّاز.",
            intervals = listOf(0.0, 2.0, 4.0, 5.0, 7.0, 9.0, 11.0, 12.0),
            jins = listOf("Ajam on B♭ (B♭–F)", "Ajam on F (F–B♭)"),
            jinsAr = listOf("عجم على سي♭ (سي♭–فا)", "عجم على فا (فا–سي♭)"),
            rootPc = 10.0
        ),
        ScaleDef(
            id = "jiharkah", name = "Jiharkah", arabic = "جهاركاه",
            family = "Ajam", familyAr = "عجم",
            mood = "Noble, warm, song-like", moodAr = "نبيل، دافئ، غنائي",
            description = "A major-type maqam with a lowered seventh, giving it a Mixolydian warmth. Ajam on the tonic is answered by Nahawand on the ghammāz; it is a favourite for songs.",
            descriptionAr = "مقام من نوع الكبير بسابعة منخفضة تمنحه دفء الميكسوليديان. عجم على القرار يجيبه نهاوند على الغمّاز، وهو محبب في الأغاني.",
            intervals = listOf(0.0, 2.0, 4.0, 5.0, 7.0, 9.0, 10.0, 12.0),
            jins = listOf("Ajam on F (F–C)", "Nahawand on C (C–F)"),
            jinsAr = listOf("عجم على فا (فا–دو)", "نهاوند على دو (دو–فا)"),
            rootPc = 5.0
        ),
        ScaleDef(
            id = "shawq-afza", name = "Shawq Afza", arabic = "شوق أفزا",
            family = "Ajam", familyAr = "عجم",
            mood = "Yearning, luminous, ornate", moodAr = "شوق، إشراق، زخرفة",
            description = "Ajam with Hijaz on the ghammāz. The augmented second between the flat sixth and the natural seventh gives a yearning, luminous colour often chosen for taqasim.",
            descriptionAr = "عجم مع حجاز على الغمّاز. الثانية الزائدة بين السادسة المنخفضة والسابعة الطبيعية تمنح لوناً مشرقاً مشتاقاً يُختار كثيراً في التقاسيم.",
            intervals = listOf(0.0, 2.0, 4.0, 5.0, 7.0, 8.0, 11.0, 12.0),
            jins = listOf("Ajam on C (C–G)", "Hijaz on G (G–C)"),
            jinsAr = listOf("عجم على دو (دو–صول)", "حجاز على صول (صول–دو)"),
            rootPc = 0.0
        ),
        ScaleDef(
            id = "saba", name = "Saba", arabic = "صبا",
            family = "Saba", familyAr = "صبا",
            mood = "Sadness, lament, sensitivity", moodAr = "حزن، نواح، رهافة",
            description = "Saba's lowered fourth is the heart of its lamenting quality. The neutral second and diminished fourth are meant to be played with expressive intonation, answered by Hijaz from the ghammāz.",
            descriptionAr = "الرابعة المنخفضة في صبا هي قلب نبرته النائحة. الثانية المحايدة والرابعة الناقصة يُقصد أداؤهما بتمويه تعبيري، ويجيبه حجاز من الغمّاز.",
            intervals = listOf(0.0, 1.5, 3.0, 4.0, 7.0, 8.0, 10.0, 12.0),
            jins = listOf("Saba on D (D–G♭)", "Hijaz on F (F–B♭)"),
            jinsAr = listOf("صبا على ري (ري–صول♭)", "حجاز على فا (فا–سي♭)"),
            rootPc = 2.0
        ),
        ScaleDef(
            id = "sikah", name = "Sikah", arabic = "سيكاه",
            family = "Sikah", familyAr = "سيكاه",
            mood = "Love, tenderness, intimacy", moodAr = "حب، حنان، حميمية",
            description = "Sikah is built on the neutral third of the Rast scale, treated as a tonic, with Rast answering on the ghammāz. Its colour is soft and vocal, often heard in the adhan and muwashshah.",
            descriptionAr = "يُبنى سيكاه على الثالثة المحايدة من سلّم الراست بوصفها قراراً، ويجيبه راست على الغمّاز. لونه ناعم غنائي يُسمع كثيراً في الأذان والموشّح.",
            intervals = listOf(0.0, 1.5, 3.5, 5.5, 7.0, 8.5, 10.5, 12.0),
            jins = listOf("Sikah on E½♭ (E½♭–G)", "Rast on G (G–C)"),
            jinsAr = listOf("سيكاه على مي نصف♭ (مي نصف♭–صول)", "راست على صول (صول–دو)"),
            rootPc = 3.5
        ),
        ScaleDef(
            id = "huzam", name = "Huzam", arabic = "هزام",
            family = "Sikah", familyAr = "سيكاه",
            mood = "Love, lyricism, yearning", moodAr = "حب، غنائية، شوق",
            description = "The most common maqam of the Sikah family: Sikah on the half-flat tonic answered by Hijaz on the third degree. Its lyrical, yearning character makes it a favourite for muwashshah and love songs.",
            descriptionAr = "أشهر مقامات عائلة السيكاه: سيكاه على قرار نصف منخفض يجيبه حجاز على الدرجة الثالثة. طابعه الغنائي المشتاق يجعله محبباً في الموشّحات وأغاني الحب.",
            intervals = listOf(0.0, 1.5, 3.5, 4.5, 7.5, 8.5, 10.5, 12.0),
            jins = listOf("Sikah on E½♭ (E½♭–G)", "Hijaz on G (G–C)"),
            jinsAr = listOf("سيكاه على مي نصف♭ (مي نصف♭–صول)", "حجاز على صول (صول–دو)"),
            rootPc = 3.5
        ),
        ScaleDef(
            id = "iraq", name = "ʿIraq", arabic = "عراق",
            family = "Sikah", familyAr = "سيكاه",
            mood = "Noble, wistful, floating", moodAr = "نبيل، حنين، عائم",
            description = "Sikah with Bayati on the third degree. The three-quarter step between the fifth and sixth is the maqam's signature; it is traditionally rendered a fourth lower, on B½♭.",
            descriptionAr = "سيكاه مع بياتي على الدرجة الثالثة. الخطوة ذات الأرباع الثلاثة بين الخامسة والسادسة هي بصمة المقام، ويُؤدّى تقليدياً أخفض بجواب الرابعة على السي نصف المنخفضة.",
            intervals = listOf(0.0, 1.5, 3.5, 5.0, 6.5, 8.5, 10.5, 12.0),
            jins = listOf("Sikah on E½♭ (E½♭–G)", "Bayati on G (G–C)"),
            jinsAr = listOf("سيكاه على مي نصف♭ (مي نصف♭–صول)", "بياتي على صول (صول–دو)"),
            rootPc = 3.5
        ),
        ScaleDef(
            id = "bastanikar", name = "Bastanikar", arabic = "بسطنيكار",
            family = "Sikah", familyAr = "سيكاه",
            mood = "Austere, mysterious, plaintive", moodAr = "متقشّف، غامض، شجٍ",
            description = "Sikah with Saba on the third degree. Saba's diminished colour over the half-flat tonic gives an austere, mysterious maqam reserved for plaintive taqasim.",
            descriptionAr = "سيكاه مع صبا على الدرجة الثالثة. لون صبا الناقص فوق القرار نصف المنخفض يمنح مقاماً متقشّفاً غامضاً يُحتفظ به للتقاسيم الشجية.",
            intervals = listOf(0.0, 1.5, 3.5, 5.0, 6.5, 7.5, 10.5, 12.0),
            jins = listOf("Sikah on E½♭ (E½♭–G)", "Saba on G (G–C♭)"),
            jinsAr = listOf("سيكاه على مي نصف♭ (مي نصف♭–صول)", "صبا على صول (صول–دو♭)"),
            rootPc = 3.5
        )
    )

    // ── Western scales ──────────────────────────────────────────────────
    val westernScales = listOf(
        ScaleDef(
            id = "major", name = "Major (Ionian)", arabic = "الكبير (إيونيان)",
            family = "Diatonic", familyAr = "طبيعي", mood = "Bright, stable, resolved", moodAr = "مشرق، ثابت، راسخ",
            description = "The reference seven-note scale. Its pattern of whole and half steps is W–W–H–W–W–W–H.",
            descriptionAr = "السلّم المرجعي ذو الدرجات السبع. نمط خطواته: كامل–كامل–نصف–كامل–كامل–كامل–نصف.",
            intervals = listOf(0.0, 2.0, 4.0, 5.0, 7.0, 9.0, 11.0, 12.0), maqam = false
        ),
        ScaleDef(
            id = "natural-minor", name = "Natural minor (Aeolian)", arabic = "الصغير الطبيعي (إيوليان)",
            family = "Diatonic", familyAr = "طبيعي", mood = "Wistful, serious, open", moodAr = "حنين، جِدّية، انفتاح",
            description = "The relative minor of the major scale: lowered third, sixth and seventh. It is also the shape maqam Nahawand takes when its upper jins falls to Kurd.",
            descriptionAr = "الصغير النسبي للسلّم الكبير: ثالثة وسادسة وسابعة منخفضة. وهو أيضاً شكل مقام نهاوند حين يهبط جنيسه العلوي إلى كرد.",
            intervals = listOf(0.0, 2.0, 3.0, 5.0, 7.0, 8.0, 10.0, 12.0), maqam = false
        ),
        ScaleDef(
            id = "harmonic-minor", name = "Harmonic minor", arabic = "الصغير الهارموني",
            family = "Minor", familyAr = "صغير", mood = "Dramatic, tense, classical", moodAr = "درامي، مشدود، كلاسيكي",
            description = "A raised seventh gives the harmonic minor its leading tone and augmented second. Common in Baroque, metal and Middle Eastern-flavoured music.",
            descriptionAr = "السابعة المرفوعة تمنح الصغير الهارموني حساسيته وثانيته الزائدة. شائع في الباروك والميتال والموسيقى ذات النكهة الشرقية.",
            intervals = listOf(0.0, 2.0, 3.0, 5.0, 7.0, 8.0, 11.0, 12.0), maqam = false
        ),
        ScaleDef(
            id = "melodic-minor", name = "Melodic minor (ascending)", arabic = "الصغير اللحني (صاعداً)",
            family = "Minor", familyAr = "صغير", mood = "Restless, lyrical, jazz", moodAr = "قلِق، غنائي، جاز",
            description = "Ascending, the sixth and seventh are raised; descending it usually becomes natural minor. It is the basis of many jazz colours.",
            descriptionAr = "صعوداً ترتفع السادسة والسابعة، وهبوطاً يعود عادةً صغيراً طبيعياً. وهو أساس كثير من ألوان الجاز.",
            intervals = listOf(0.0, 2.0, 3.0, 5.0, 7.0, 9.0, 11.0, 12.0), maqam = false
        ),
        ScaleDef(
            id = "dorian", name = "Dorian", arabic = "دوريان",
            family = "Modes", familyAr = "أنماط", mood = "Hopeful, cool, Dorian", moodAr = "أمل، هدوء، دوريان",
            description = "A minor mode with a raised sixth. It sits between natural minor and minor pentatonic in feel and is common in modal jazz and folk music.",
            descriptionAr = "نمط صغير بسادسة مرفوعة. يقف في إحساسه بين الصغير الطبيعي والخماسي الصغير، وشائع في الجاز المقامي والموسيقى الشعبية.",
            intervals = listOf(0.0, 2.0, 3.0, 5.0, 7.0, 9.0, 10.0, 12.0), maqam = false
        ),
        ScaleDef(
            id = "phrygian", name = "Phrygian", arabic = "فريجيان",
            family = "Modes", familyAr = "أنماط", mood = "Dark, Spanish, austere", moodAr = "داكن، إسباني، متقشّف",
            description = "The lowered second is the Phrygian fingerprint. Maqam Kurd has the same pitch set in its common lower jins.",
            descriptionAr = "الثانية المنخفضة هي بصمة فريجيان. ولدى مقام كرد المجموعة الصوتية نفسها في جنيسه السفلي الشائع.",
            intervals = listOf(0.0, 1.0, 3.0, 5.0, 7.0, 8.0, 10.0, 12.0), maqam = false
        ),
        ScaleDef(
            id = "lydian", name = "Lydian", arabic = "ليدبان",
            family = "Modes", familyAr = "أنماط", mood = "Airy, floating, bright", moodAr = "خفيف، عائم، مشرق",
            description = "A major mode with a raised fourth. Film composers use its wide, unresolved brightness for wonder and flight.",
            descriptionAr = "نمط كبير برابعة مرفوعة. يستخدمه مؤلفو الأفلام لإشراقه الواسع غير المحسوم في مشاهد الدهشة والتحليق.",
            intervals = listOf(0.0, 2.0, 4.0, 6.0, 7.0, 9.0, 11.0, 12.0), maqam = false
        ),
        ScaleDef(
            id = "mixolydian", name = "Mixolydian", arabic = "ميكسوليديان",
            family = "Modes", familyAr = "أنماط", mood = "Warm, bluesy, resolved", moodAr = "دافئ، بلوزي، راسخ",
            description = "A major mode with a lowered seventh. It is the sound of folk, rock and many maqam Ajam-adjacent melodies.",
            descriptionAr = "نمط كبير بسابعة منخفضة. هو صوت الموسيقى الشعبية والروك وكثير من الألحان القريبة من مقام العجم.",
            intervals = listOf(0.0, 2.0, 4.0, 5.0, 7.0, 9.0, 10.0, 12.0), maqam = false
        ),
        ScaleDef(
            id = "locrian", name = "Locrian", arabic = "لوكريان",
            family = "Modes", familyAr = "أنماط", mood = "Unstable, diminished, tense", moodAr = "غير مستقر، ناقص، مشدود",
            description = "The darkest diatonic mode, with a lowered fifth. Its tonic triad is diminished, so it rarely settles.",
            descriptionAr = "أكثر الأنماط الطبيعية قتامةً بخامسة منخفضة. ثلاثيته القرارية ناقصة فلا يستقر إلا نادراً.",
            intervals = listOf(0.0, 1.0, 3.0, 5.0, 6.0, 8.0, 10.0, 12.0), maqam = false
        ),
        ScaleDef(
            id = "double-harmonic", name = "Double harmonic", arabic = "الهارموني المزدوج",
            family = "Synthetic", familyAr = "صناعي", mood = "Exotic, ceremonial, tense", moodAr = "غرائبي، احتفالي، مشدود",
            description = "Two augmented seconds create the 'gypsy major' or Byzantine sound. Maqam Hijazkar is its close relative.",
            descriptionAr = "ثانيتان زائدتان تصنعان صوت «الكبير الغجري» أو البيزنطي. ومقام حجازكار قريبه المباشر.",
            intervals = listOf(0.0, 1.0, 4.0, 5.0, 7.0, 8.0, 11.0, 12.0), maqam = false
        ),
        ScaleDef(
            id = "phrygian-dominant", name = "Phrygian dominant", arabic = "الفريجي السائد",
            family = "Synthetic", familyAr = "صناعي", mood = "Flamenco, desert, dramatic", moodAr = "فلامنكو، صحراء، دراما",
            description = "The fifth mode of harmonic minor and the Western name for maqam Hijaz. The augmented second sits between ♭2 and 3.",
            descriptionAr = "النمط الخامس للصغير الهارموني والاسم الغربي لمقام حجاز. الثانية الزائدة تقع بين الدرجتين الثانية المنخفضة والثالثة.",
            intervals = listOf(0.0, 1.0, 4.0, 5.0, 7.0, 8.0, 10.0, 12.0), maqam = false
        ),
        ScaleDef(
            id = "major-pentatonic", name = "Major pentatonic", arabic = "الخماسي الكبير",
            family = "Pentatonic", familyAr = "خماسي", mood = "Open, folk, hopeful", moodAr = "منفتح، شعبي، مفعم بالأمل",
            description = "Five notes with no semitones. It is forgiving over major harmony and common in folk melodies worldwide.",
            descriptionAr = "خمس نوتات بلا أنصاف، تنسجم بسهولة مع الانسجام الكبير وتشيع في ألحان الشعوب.",
            intervals = listOf(0.0, 2.0, 4.0, 7.0, 9.0, 12.0), maqam = false
        ),
        ScaleDef(
            id = "minor-pentatonic", name = "Minor pentatonic", arabic = "الخماسي الصغير",
            family = "Pentatonic", familyAr = "خماسي", mood = "Earthy, direct, bluesy", moodAr = "أرضي، مباشر، بلوزي",
            description = "The five-note minor scale behind countless riffs and folk tunes. Adding a ♭5 produces the blues scale.",
            descriptionAr = "السلّم الصغير الخماسي وراء عدد لا يُحصى من الجمل الشعبية والريفيّات. وإضافة الخامسة المنخفضة تنتج سلّم البلوز.",
            intervals = listOf(0.0, 3.0, 5.0, 7.0, 10.0, 12.0), maqam = false
        ),
        ScaleDef(
            id = "blues", name = "Blues", arabic = "البلوز",
            family = "Pentatonic", familyAr = "خماسي", mood = "Gritty, vocal, expressive", moodAr = "خشن، غنائي، معبّر",
            description = "The minor pentatonic plus a blue note between the fourth and fifth. The blue note is often bent rather than fixed.",
            descriptionAr = "الخماسي الصغير مضافاً إليه نوتة بلوز بين الرابعة والخامسة. وكثيراً ما تُلوى نوتة البلوز بدل تثبيتها.",
            intervals = listOf(0.0, 3.0, 5.0, 6.0, 7.0, 10.0, 12.0), maqam = false
        ),
        ScaleDef(
            id = "whole-tone", name = "Whole tone", arabic = "السلّم الكامل",
            family = "Synthetic", familyAr = "صناعي", mood = "Dreamlike, weightless, ambiguous", moodAr = "حالم، بلا ثقل، ملتبس",
            description = "Only whole steps, so every note is the same distance apart and no tonic triad is stable. A favourite of Debussy and film fantasy.",
            descriptionAr = "خطوات كاملة فقط، فكل نغمة على المسافة نفسها ولا تستقر ثلاثية قرارية. محبب عند ديبوسي وفي فانتازيا الأفلام.",
            intervals = listOf(0.0, 2.0, 4.0, 6.0, 8.0, 10.0, 12.0), maqam = false
        )
    )

    val allScales = maqams + westernScales

    // ── Qanun ───────────────────────────────────────────────────────────
    // A standard Arabic qanun: 26 courses from G2 at the bottom to D6 at
    // the top, four mandals on every course (104 in all, as on the
    // instrument). Each course reaches two quarter-tones either side of
    // its natural: the natural is two mandals pulled, and every
    // quarter-tone alteration of a letter moves one mandal. Pulled levers
    // light from the outer end in — the far-left mandal is always last.
    val mandalCounts = List(26) { 4 }

    /// 26 courses, G2 at the bottom to D6 at the top, diatonically tuned.
    val qanunStrings: List<QanunCourse> = buildList {
        val steps = listOf(2, 2, 1, 2, 2, 1, 2)
        var midi = 43 // G2
        for (i in 0 until 26) {
            val pc = midi % 12
            val letterIndex = letterSemitones.indexOf(pc)
            val safeLetter = if (letterIndex >= 0) letterIndex else 0
            val octave = midi / 12 - 1
            add(
                QanunCourse(
                    index = i,
                    midi = midi,
                    letter = letterNames[safeLetter],
                    octave = octave,
                    name = letterNames[safeLetter] + octave,
                    mandals = mandalCounts[i]
                )
            )
            midi += steps[i % 7]
        }
    }

    val mandalTotal: Int = mandalCounts.sum()

    /** Mandals pulled for a natural (unaltered) letter: the centre of the four-mandal course. */
    const val NATURAL_PULLED = 2

    /** Mandals pulled per course at the C-major resting state (all naturals). */
    val mandalRestCount: Int = NATURAL_PULLED * qanunStrings.size

    /** Octave-global lever state for a spelled scale: letter → alteration. */
    fun leverStates(notes: List<ScaleNote>): Map<String, Double> = buildMap {
        for (note in notes) put(note.letter.uppercase(), note.alter)
    }

    fun leverStatesFor(
        scale: ScaleDef,
        rootPc: Double = scale.rootPc,
        notation: String = "letters",
        a4: Double = 440.0
    ): Map<String, Double> = leverStates(scaleNotes(scale, rootPc, notation, a4))

    /** The pitch a course sounds once its letter's lever is set. */
    fun soundingMidi(course: QanunCourse, states: Map<String, Double>): Double =
        course.midi + (states[course.letter.uppercase()] ?: 0.0)

    /**
     * Pulled mandals per course: the natural centre (2 of 4) plus the
     * scale's quarter-tone alterations, one mandal per quarter step.
     */
    fun liftedMandals(notes: List<ScaleNote>): Map<Int, Int> {
        val alterations = mutableMapOf<String, Double>()
        for (note in notes) alterations[note.letter.uppercase()] = note.alter
        val result = mutableMapOf<Int, Int>()
        for (course in qanunStrings) {
            val count = course.mandals
            if (count <= 0) continue
            val base = when {
                count >= 4 -> NATURAL_PULLED
                else -> count / 2
            }
            val delta = (Math.round((alterations[course.letter] ?: 0.0) * 2.0)).toInt()
            result[course.index] = (base + delta).coerceIn(0, count)
        }
        return result
    }

    /** True when every scale degree's alteration fits inside the mandal reach on every course. */
    fun mandalsReachAll(notes: List<ScaleNote>): Boolean {
        val alterations = mutableMapOf<String, Double>()
        for (note in notes) alterations[note.letter.uppercase()] = note.alter
        for (course in qanunStrings) {
            val count = course.mandals
            val base = if (count >= 4) NATURAL_PULLED else count / 2
            val raw = base + (Math.round((alterations[course.letter] ?: 0.0) * 2.0)).toInt()
            if (raw < 0 || raw > count) return false
        }
        return true
    }

    /** Compact human summary of a lever state, e.g. "E ½♭ · B ½♭" / "مي نصف بيمول · سي نصف بيمول". */
    fun leverCaption(states: Map<String, Double>): String {
        val altered = letterNames.filter { letter -> abs((states[letter] ?: 0.0)) > 0.01 }
        if (AppLang.isArabic) {
            return altered.joinToString(" · ") { letter ->
                val arName = when (letter) {
                    "C" -> "دو"
                    "D" -> "ري"
                    "E" -> "مي"
                    "F" -> "فا"
                    "G" -> "صول"
                    "A" -> "لا"
                    "B" -> "سي"
                    else -> letter
                }
                val alter = states[letter] ?: 0.0
                val arAlter = when {
                    abs(alter + 0.5) < 0.01 -> "نصف بيمول"
                    abs(alter - 0.5) < 0.01 -> "نصف دييز"
                    abs(alter + 1.0) < 0.01 -> "بيمول"
                    abs(alter - 1.0) < 0.01 -> "دييز"
                    else -> accidentalText(alter)
                }
                "$arName $arAlter"
            }.ifBlank { "كل المندلات على الطبيعي" }
        }
        return altered.joinToString(" · ") { letter ->
            "$letter ${accidentalText(states[letter] ?: 0.0)}"
        }.ifBlank { "all levers at ♮" }
    }

    // ── Instruments (oud & guitar are the test addition) ────────────────
    enum class Instrument(val key: String) {
        QANUN("qanun"),
        OUD("oud"),
        GUITAR("guitar");

        val isTest: Boolean get() = this != QANUN

        fun displayName(): String = when (this) {
            QANUN -> tr("Qanun", "قانون")
            OUD -> tr("Oud", "عود")
            GUITAR -> tr("Guitar", "جيتار")
        }

        companion object {
            fun fromKey(key: String?): Instrument =
                entries.firstOrNull { it.key == key } ?: QANUN
        }
    }

    data class OpenString(val midi: Int, val name: String)

    val oudOpenStrings = listOf(
        OpenString(36, "C2"), OpenString(41, "F2"), OpenString(45, "A2"),
        OpenString(50, "D3"), OpenString(55, "G3"), OpenString(60, "C4")
    )

    val guitarOpenStrings = listOf(
        OpenString(40, "E2"), OpenString(45, "A2"), OpenString(50, "D3"),
        OpenString(55, "G3"), OpenString(59, "B3"), OpenString(64, "E4")
    )

    fun openStrings(instrument: Instrument): List<OpenString> = when (instrument) {
        Instrument.QANUN -> qanunStrings.map { OpenString(it.midi, it.name) }
        Instrument.OUD -> oudOpenStrings
        Instrument.GUITAR -> guitarOpenStrings
    }

    // ── Library ──────────────────────────────────────────────────────────
    val builtInScores = listOf(
        ScoreDef(
            id = "ode-to-joy", title = "Ode to Joy", titleAr = "نشيد الفرح",
            composer = "Ludwig van Beethoven", composerAr = "لودفيغ فان بيتهوفن",
            category = "Western", categoryAr = "غربي", region = "Europe", regionAr = "أوروبا",
            era = "Classical", eraAr = "كلاسيكي", difficulty = "Beginner", difficultyAr = "مبتدئ",
            license = "Public domain", licenseAr = "ملك عام",
            time = 4 to 4, tempo = 100,
            description = "The main theme from the final movement of Beethoven's Ninth Symphony, reduced to its first phrase.",
            descriptionAr = "اللحن الرئيسي من الحركة الأخيرة في السمفونية التاسعة لبيتهوفن، مختصراً إلى جمله الأولى.",
            melody = "E4:1 E4:1 F4:1 G4:1 G4:1 F4:1 E4:1 D4:1 C4:1 C4:1 D4:1 E4:1 E4:1 D4:1 D4:2 E4:1 E4:1 F4:1 G4:1 G4:1 F4:1 E4:1 D4:1 C4:1 C4:1 D4:1 E4:1 D4:1 C4:1 C4:2"
        ),
        ScoreDef(
            id = "twinkle", title = "Twinkle, Twinkle, Little Star", titleAr = "لمعي لمعي يا نجمة صغيرة",
            composer = "Traditional", composerAr = "تقليدي",
            category = "Western", categoryAr = "غربي", region = "Europe", regionAr = "أوروبا",
            era = "Traditional", eraAr = "تراثي", difficulty = "Beginner", difficultyAr = "مبتدئ",
            license = "Public domain", licenseAr = "ملك عام",
            time = 4 to 4, tempo = 96,
            description = "The French melody 'Ah! vous dirai-je, maman', heard in countless children's songs.",
            descriptionAr = "اللحن الفرنسي «آه! فو ديريه جو، ماما»، يُسمع في عدد لا يُحصى من أغاني الأطفال.",
            melody = "C4:1 C4:1 G4:1 G4:1 A4:1 A4:1 G4:2 F4:1 F4:1 E4:1 E4:1 D4:1 D4:1 C4:2 G4:1 G4:1 F4:1 F4:1 E4:1 E4:1 D4:2 G4:1 G4:1 F4:1 F4:1 E4:1 E4:1 D4:2"
        ),
        ScoreDef(
            id = "happy-birthday", title = "Happy Birthday to You", titleAr = "عيد ميلاد سعيد",
            composer = "Patty & Mildred Hill", composerAr = "باتي وميلدرد هيل",
            category = "Western", categoryAr = "غربي", region = "North America", regionAr = "أمريكا الشمالية",
            era = "Traditional", eraAr = "تراثي", difficulty = "Beginner", difficultyAr = "مبتدئ",
            license = "Public domain", licenseAr = "ملك عام",
            time = 3 to 4, tempo = 120,
            description = "The four-phrase birthday song, in C major. A good first sight-reading exercise for dotted rhythms.",
            descriptionAr = "أغنية عيد الميلاد ذات الجمل الأربع، على دو الكبير. تمرين جيد أول للقراءة من النوتة على الإيقاعات المنقّطة.",
            melody = "G4:0.75 G4:0.25 A4:1 G4:1 C5:1 B4:2 G4:0.75 G4:0.25 A4:1 G4:1 D5:1 C5:2 G4:0.75 G4:0.25 G5:1 E5:1 C5:1 B4:1 A4:2 F5:0.75 F5:0.25 E5:1 C5:1 D5:1 C5:2"
        ),
        ScoreDef(
            id = "frere-jacques", title = "Frère Jacques", titleAr = "الأخ جاك",
            composer = "Traditional", composerAr = "تقليدي",
            category = "Western", categoryAr = "غربي", region = "Europe", regionAr = "أوروبا",
            era = "Traditional", eraAr = "تراثي", difficulty = "Beginner", difficultyAr = "مبتدئ",
            license = "Public domain", licenseAr = "ملك عام",
            time = 4 to 4, tempo = 104,
            description = "A round in C major. The melody rises stepwise and returns, ideal for reading intervals.",
            descriptionAr = "أغنية جماعية على دو الكبير. يصعد اللحن درجياً ثم يعود، فهو مثالي لقراءة المسافات.",
            melody = "C4:1 D4:1 E4:1 C4:1 C4:1 D4:1 E4:1 C4:1 E4:1 F4:1 G4:2 E4:1 F4:1 G4:2 G4:0.5 A4:0.5 G4:0.5 F4:0.5 E4:1 C4:1 G4:0.5 A4:0.5 G4:0.5 F4:0.5 E4:1 C4:1 C4:1 G4:1 C4:2 C4:1 G4:1 C4:2"
        ),
        ScoreDef(
            id = "au-clair", title = "Au clair de la lune", titleAr = "على ضوء القمر",
            composer = "Traditional", composerAr = "تقليدي",
            category = "Western", categoryAr = "غربي", region = "France", regionAr = "فرنسا",
            era = "Traditional", eraAr = "تراثي", difficulty = "Beginner", difficultyAr = "مبتدئ",
            license = "Public domain", licenseAr = "ملك عام",
            time = 4 to 4, tempo = 92,
            description = "An old French folk song in C major, with a simple call-and-answer shape.",
            descriptionAr = "أغنية شعبية فرنسية قديمة على دو الكبير، ذات بنية نداء وجواب بسيطة.",
            melody = "C4:1 C4:1 C4:1 D4:1 E4:2 D4:2 C4:1 E4:1 D4:1 D4:1 C4:2 C4:1 C4:1 C4:1 D4:1 E4:2 D4:2 C4:1 E4:1 D4:1 D4:1 C4:2"
        ),
        ScoreDef(
            id = "amazing-grace", title = "Amazing Grace", titleAr = "نعمة عجيبة",
            composer = "John Newton", composerAr = "جون نيوتن",
            category = "Western", categoryAr = "غربي", region = "Atlantic", regionAr = "الأطلسي",
            era = "Traditional", eraAr = "تراثي", difficulty = "Beginner", difficultyAr = "مبتدئ",
            license = "Public domain", licenseAr = "ملك عام",
            time = 3 to 4, tempo = 76,
            description = "The pentatonic hymn tune 'New Britain'. The melody outlines a G major pentatonic scale.",
            descriptionAr = "لحن الترنيمة الخماسي «نيو بريتن». يرسم اللحن سلّماً خماسياً كبيراً على صول.",
            melody = "G4:2 C5:1 E5:3 C5:1 E5:2 D5:1 C5:3 A4:1 G4:2 A4:1 C5:1 G4:3 E4:1 G4:2 C5:1 E5:3 C5:1 E5:2 D5:1 C5:3 A4:1 G4:2 A4:1 C5:1 G4:3"
        ),
        ScoreDef(
            id = "scarborough", title = "Scarborough Fair", titleAr = "سوق سكاربورو",
            composer = "Traditional", composerAr = "تقليدي",
            category = "Western", categoryAr = "غربي", region = "England", regionAr = "إنجلترا",
            era = "Traditional", eraAr = "تراثي", difficulty = "Intermediate", difficultyAr = "متوسط",
            license = "Public domain", licenseAr = "ملك عام",
            time = 3 to 4, tempo = 80,
            description = "An English ballad in Dorian colour, with the raised sixth that defines the mode.",
            descriptionAr = "قصيدة إنجليزية بلون دوريان، بسادستها المرفوعة التي تعرّف النمط.",
            melody = "A4:2 A4:1 E5:2 E5:1 B4:2 C5:1 B4:2 A4:1 G4:2 A4:1 B4:2 C5:1 A4:2 A4:1 G4:2 A4:1 B4:2 E5:1 D5:2 B4:1 A4:2 A4:1 G4:2 A4:1 B4:2 C5:1 A4:3"
        ),
        ScoreDef(
            id = "sakura", title = "Sakura Sakura", titleAr = "ساكورا ساكورا",
            composer = "Traditional", composerAr = "تقليدي",
            category = "Western", categoryAr = "غربي", region = "Japan", regionAr = "اليابان",
            era = "Traditional", eraAr = "تراثي", difficulty = "Beginner", difficultyAr = "مبتدئ",
            license = "Public domain", licenseAr = "ملك عام",
            time = 4 to 4, tempo = 72,
            description = "A Japanese folk melody in the miyako-bushi (hirajoshi) scale. The flat second and raised fourth carry the colour.",
            descriptionAr = "لحن شعبي ياباني على سلّم ميياكو-بوشي (هيراجوشي). تحمل الثانية المنخفضة والرابعة المرفوعة لونه.",
            melody = "A4:1 A4:1 B4:2 A4:1 A4:1 B4:2 A4:1 B4:1 C5:1 B4:1 A4:2 F4:1 E4:1 F4:1 A4:1 B4:1 A4:1 F4:1 E4:2"
        ),
        ScoreDef(
            id = "rast-study", title = "Rast — Qanun study", titleAr = "راست — دراسة على القانون",
            composer = "Qanun", composerAr = "قانون",
            category = "Arabic", categoryAr = "عربي", region = "Levant", regionAr = "بلاد الشام",
            era = "Contemporary", eraAr = "معاصر", difficulty = "Beginner", difficultyAr = "مبتدئ",
            license = "Original exercise", licenseAr = "تمرين أصلي",
            time = 4 to 4, tempo = 84,
            description = "An ascending and descending Rast exercise in C, written with the half-flat third and seventh. Listen for the neutral intervals rather than treating them as E♭ and B♭.",
            descriptionAr = "تمرين صاعد وهابط على مقام راست في دو، مكتوب بالثالثة والسابعة نصف المنخفضتين. أنصت للنغمات المحايدة بدل معاملتها كأنها مي منخفضة وسي منخفضة.",
            melody = "C4:1 D4:1 E4h:1 F4:1 G4:1 A4:1 B4h:1 C5:1 C5:1 B4h:1 A4:1 G4:1 F4:1 E4h:1 D4:1 C4:1"
        ),
        ScoreDef(
            id = "hijaz-study", title = "Hijaz — Qanun study", titleAr = "حجاز — دراسة على القانون",
            composer = "Qanun", composerAr = "قانون",
            category = "Arabic", categoryAr = "عربي", region = "Levant", regionAr = "بلاد الشام",
            era = "Contemporary", eraAr = "معاصر", difficulty = "Beginner", difficultyAr = "مبتدئ",
            license = "Original exercise", licenseAr = "تمرين أصلي",
            time = 4 to 4, tempo = 84,
            description = "A Hijaz exercise on D. The E♭ to F♯ augmented second is the scale's defining gesture; keep the fourth and fifth open underneath it.",
            descriptionAr = "تمرين حجاز على ري. الثانية الزائدة من مي المنخفضة إلى فا المرفوعة هي إيماءة السلّم المميزة؛ أبقِ الرابعة والخامسة مفتوحتين تحتها.",
            melody = "D4:1 E4b:1 F4#:1 G4:1 A4:1 B4b:1 C5:1 D5:1 D5:1 C5:1 B4b:1 A4:1 G4:1 F4#:1 E4b:1 D4:1"
        ),
        ScoreDef(
            id = "bayati-study", title = "Bayati — Qanun study", titleAr = "بياتي — دراسة على القانون",
            composer = "Qanun", composerAr = "قانون",
            category = "Arabic", categoryAr = "عربي", region = "Levant", regionAr = "بلاد الشام",
            era = "Contemporary", eraAr = "معاصر", difficulty = "Intermediate", difficultyAr = "متوسط",
            license = "Original exercise", licenseAr = "تمرين أصلي",
            time = 4 to 4, tempo = 80,
            description = "A Bayati phrase on D with the characteristic half-flat E. The second phrase answers the first a fourth above.",
            descriptionAr = "جملة بياتي على ري بالمي نصف المنخفضة المميزة. تجيب الجملة الثانية الأولى جواباً على مسافة الرابعة صعوداً.",
            melody = "D4:1 E4h:1 F4:1 G4:2 A4:1 G4:1 F4:1 E4h:1 D4:2 G4:1 A4:1 B4b:1 C5:1 D5:2 C5:1 B4b:1 A4:1 G4:1 F4:1 E4h:1 D4:2"
        ),
        ScoreDef(
            id = "nahawand-song", title = "Nahawand — lyric phrase", titleAr = "نهاوند — جملة غنائية",
            composer = "Qanun", composerAr = "قانون",
            category = "Arabic", categoryAr = "عربي", region = "Levant", regionAr = "بلاد الشام",
            era = "Contemporary", eraAr = "معاصر", difficulty = "Beginner", difficultyAr = "مبتدئ",
            license = "Original exercise", licenseAr = "تمرين أصلي",
            time = 4 to 4, tempo = 76,
            description = "A short Nahawand melody that leans on the minor sixth. It can be played with the Nahawand scale on D or transposed.",
            descriptionAr = "لحن قصير على نهاوند يستند إلى السادسة الصغرى. يمكن أداؤه على سلّم نهاوند في ري أو منقولاً.",
            melody = "D4:1 F4:1 A4:1 G4:1 F4:2 E4:1 D4:1 E4:1 F4:2 G4:1 F4:1 E4:1 D4:1 C4:1 D4:3"
        ),
        ScoreDef(
            id = "saba-study", title = "Saba — Qanun study", titleAr = "صبا — دراسة على القانون",
            composer = "Qanun", composerAr = "قانون",
            category = "Arabic", categoryAr = "عربي", region = "Levant", regionAr = "بلاد الشام",
            era = "Contemporary", eraAr = "معاصر", difficulty = "Intermediate", difficultyAr = "متوسط",
            license = "Original exercise", licenseAr = "تمرين أصلي",
            time = 4 to 4, tempo = 80,
            description = "A Saba exercise on D built around the lowered fourth and neutral second. Listen for the diminished colour between G-flat and A.",
            descriptionAr = "تمرين صبا على ري مبني على الرابعة المنخفضة والثانية المحايدة. أنصت للون الناقص بين صول المنخفضة ولا.",
            melody = "D4:1 E4h:1 F4:1 G4b:1 A4:1.5 G4b:0.5 F4:1 E4h:1 D4:2 D4:0.5 E4h:0.5 F4:1 G4b:1 A4:1 B4b:1 A4:1 G4b:1 F4:1 E4h:1 D4:2"
        ),
        ScoreDef(
            id = "kurd-study", title = "Kurd — Qanun study", titleAr = "كرد — دراسة على القانون",
            composer = "Qanun", composerAr = "قانون",
            category = "Arabic", categoryAr = "عربي", region = "Levant", regionAr = "بلاد الشام",
            era = "Contemporary", eraAr = "معاصر", difficulty = "Beginner", difficultyAr = "مبتدئ",
            license = "Original exercise", licenseAr = "تمرين أصلي",
            time = 4 to 4, tempo = 82,
            description = "A plain Kurdish-coloured study on D: lowered second, minor third and a calm return to the tonic.",
            descriptionAr = "دراسة بسيطة بلون كرد على ري: ثانية منخفضة وثالثة صغرى وعودة هادئة إلى القرار.",
            melody = "D4:1 E4b:1 F4:1 G4:1.5 A4:0.5 G4:0.5 F4:0.5 E4b:0.5 D4:2 A4:1 G4:1 F4:1 E4b:1 D4:3"
        ),
        ScoreDef(
            id = "sikah-study", title = "Sikah — Qanun study", titleAr = "سيكاه — دراسة على القانون",
            composer = "Qanun", composerAr = "قانون",
            category = "Arabic", categoryAr = "عربي", region = "Levant", regionAr = "بلاد الشام",
            era = "Contemporary", eraAr = "معاصر", difficulty = "Intermediate", difficultyAr = "متوسط",
            license = "Original exercise", licenseAr = "تمرين أصلي",
            time = 4 to 4, tempo = 78,
            description = "A Sikah study on E half-flat showing the neutral third and the second half-flat of the Rast collection.",
            descriptionAr = "دراسة سيكاه على مي نصف المنخفضة تُظهر الثالثة المحايدة والسي نصف المنخفضة من مجموعة الراست.",
            melody = "E4h:1 F4:1 G4:1.5 A4:0.5 B4h:1 C5:1 D5:1 E5h:2 D5:0.5 C5:0.5 B4h:1 A4:1 G4:1 F4:1 E4h:2"
        ),
        ScoreDef(
            id = "hijazkar-study", title = "Hijazkar — Qanun study", titleAr = "حجاز كار — دراسة على القانون",
            composer = "Qanun", composerAr = "قانون",
            category = "Arabic", categoryAr = "عربي", region = "Levant", regionAr = "بلاد الشام",
            era = "Contemporary", eraAr = "معاصر", difficulty = "Intermediate", difficultyAr = "متوسط",
            license = "Original exercise", licenseAr = "تمرين أصلي",
            time = 4 to 4, tempo = 84,
            description = "A Hijazkar study on D with the raised leading tone C-sharp under the tonic, giving the ceremonial colour.",
            descriptionAr = "دراسة حجاز كار على ري بالحساسة المرفوعة دو دييز تحت القرار، فتمنح اللون الاحتفالي.",
            melody = "D4:1 E4b:1 F4#:1 G4:1 A4:1 B4b:1 C5#:1 D5:1.5 C5#:0.5 B4b:1 A4:1 G4:1 F4#:1 E4b:1 D4:2"
        ),
        ScoreDef(
            id = "jins-sikah", title = "Jins Sikah — three notes", titleAr = "جنس سيكاه — ثلاث نغمات",
            composer = "Qanun", composerAr = "قانون",
            category = "Arabic", categoryAr = "عربي", region = "Levant", regionAr = "بلاد الشام",
            era = "Contemporary", eraAr = "معاصر", difficulty = "Beginner", difficultyAr = "مبتدئ",
            license = "Original exercise", licenseAr = "تمرين أصلي",
            time = 4 to 4, tempo = 72,
            description = "The three-note Sikah jins on E half-flat: E half-flat, F and G, repeated up and down.",
            descriptionAr = "جنس السيكاه الثلاثي على مي نصف المنخفضة: مي نصف منخفضة، فا، صول، صعوداً وهبوطاً.",
            melody = "E4h:1.5 F4:1 G4:2 G4:1 F4:1 E4h:2 E4h:1 F4:1 G4:1.5 A4:0.5 G4:1 F4:1 E4h:2"
        ),
        ScoreDef(
            id = "rast-sayr", title = "Rast — sayr phrase", titleAr = "راست — جملة سير",
            composer = "Qanun", composerAr = "قانون",
            category = "Arabic", categoryAr = "عربي", region = "Levant", regionAr = "بلاد الشام",
            era = "Contemporary", eraAr = "معاصر", difficulty = "Beginner", difficultyAr = "مبتدئ",
            license = "Original exercise", licenseAr = "تمرين أصلي",
            time = 4 to 4, tempo = 76,
            description = "A short sayr phrase for Rast: opens on the tonic, touches the ghammaz G and settles back on C.",
            descriptionAr = "جملة سير قصيرة لمقام راست: تبدأ من القرار وتلمس الغمّاز صول ثم تستقر على دو.",
            melody = "C4:1 D4:0.5 E4h:1 F4:0.5 G4:1.5 A4:0.5 G4:0.5 F4:0.5 E4h:0.5 D4:0.5 C4:2"
        ),
        ScoreDef(
            id = "bayati-sayr", title = "Bayati — sayr phrase", titleAr = "بياتي — جملة سير",
            composer = "Qanun", composerAr = "قانون",
            category = "Arabic", categoryAr = "عربي", region = "Levant", regionAr = "بلاد الشام",
            era = "Contemporary", eraAr = "معاصر", difficulty = "Beginner", difficultyAr = "مبتدئ",
            license = "Original exercise", licenseAr = "تمرين أصلي",
            time = 4 to 4, tempo = 74,
            description = "A Bayati sayr phrase on D with the characteristic half-flat E and a gentle return.",
            descriptionAr = "جملة سير بياتي على ري بالمي نصف المنخفضة المميزة وعودة لطيفة إلى القرار.",
            melody = "D4:1 E4h:0.5 F4:1 G4:1.5 A4:0.5 G4:0.5 F4:0.5 E4h:0.5 D4:2 G4:0.5 F4:0.5 E4h:0.5 D4:2.5"
        ),
        ScoreDef(
            id = "saba-sayr", title = "Saba — sayr phrase", titleAr = "صبا — جملة سير",
            composer = "Qanun", composerAr = "قانون",
            category = "Arabic", categoryAr = "عربي", region = "Levant", regionAr = "بلاد الشام",
            era = "Contemporary", eraAr = "معاصر", difficulty = "Beginner", difficultyAr = "مبتدئ",
            license = "Original exercise", licenseAr = "تمرين أصلي",
            time = 4 to 4, tempo = 70,
            description = "A Saba sayr phrase on D emphasising the diminished fourth G-flat and the sighing return.",
            descriptionAr = "جملة سير صبا على ري تُبرز الرابعة الناقصة صول المنخفضة والعودة المتنهّدة إلى القرار.",
            melody = "D4:1 E4h:0.5 F4:1 G4b:1.5 A4:0.5 G4b:0.5 F4:0.5 E4h:0.5 D4:2.5"
        ),
        ScoreDef(
            id = "ajam-sayr", title = "Ajam — sayr phrase", titleAr = "عجم — جملة سير",
            composer = "Qanun", composerAr = "قانون",
            category = "Arabic", categoryAr = "عربي", region = "Levant", regionAr = "بلاد الشام",
            era = "Contemporary", eraAr = "معاصر", difficulty = "Beginner", difficultyAr = "مبتدئ",
            license = "Original exercise", licenseAr = "تمرين أصلي",
            time = 4 to 4, tempo = 80,
            description = "A bright Ajam phrase on B-flat: a major pentachord rising to F and coming home.",
            descriptionAr = "جملة عجم مشرقة على سي المنخفضة: خماسي كبير يصعد إلى فا ثم يعود إلى القرار.",
            melody = "B4b:1 C5:0.5 D5:1 E5b:0.5 F5:1.5 G5:0.5 F5:0.5 E5b:0.5 D5:0.5 C5:0.5 B4b:2"
        )
    )

    // ── Ear training ─────────────────────────────────────────────────────
    val intervals = listOf(
        IntervalDef(1, "Minor 2nd", "ثانية صغرى", "m2"),
        IntervalDef(2, "Major 2nd", "ثانية كبرى", "M2"),
        IntervalDef(3, "Minor 3rd", "ثالثة صغرى", "m3"),
        IntervalDef(4, "Major 3rd", "ثالثة كبرى", "M3"),
        IntervalDef(5, "Perfect 4th", "رابعة تامة", "P4"),
        IntervalDef(6, "Tritone", "ثلاثية ناقصة", "TT"),
        IntervalDef(7, "Perfect 5th", "خامسة تامة", "P5"),
        IntervalDef(8, "Minor 6th", "سادسة صغرى", "m6"),
        IntervalDef(9, "Major 6th", "سادسة كبرى", "M6"),
        IntervalDef(10, "Minor 7th", "سابعة صغرى", "m7"),
        IntervalDef(11, "Major 7th", "سابعة كبرى", "M7"),
        IntervalDef(12, "Octave", "جواب", "P8")
    )

    val chords = listOf(
        ChordDef("Major", "كبير", "maj", listOf(0, 4, 7)),
        ChordDef("Minor", "صغير", "min", listOf(0, 3, 7)),
        ChordDef("Diminished", "ناقص", "dim", listOf(0, 3, 6)),
        ChordDef("Augmented", "زائد", "aug", listOf(0, 4, 8)),
        ChordDef("Sus2", "معلّق 2", "sus2", listOf(0, 2, 7)),
        ChordDef("Sus4", "معلّق 4", "sus4", listOf(0, 5, 7)),
        ChordDef("Major 7th", "كبير سابع", "maj7", listOf(0, 4, 7, 11)),
        ChordDef("Minor 7th", "صغير سابع", "min7", listOf(0, 3, 7, 10)),
        ChordDef("Dominant 7th", "سائد سابع", "7", listOf(0, 4, 7, 10)),
        ChordDef("Half-diminished", "نصف ناقص", "ø7", listOf(0, 3, 6, 10))
    )

    // ── Note math ────────────────────────────────────────────────────────
    fun frequencyForMidi(midi: Double, a4: Double = 440.0): Double =
        a4 * 2.0.pow((midi - 69.0) / 12.0)

    fun midiForFrequency(freq: Double, a4: Double = 440.0): Double =
        if (freq <= 0.0) -1.0 else 69.0 + 12.0 * log2(freq / a4)

    fun centsOff(freq: Double, target: Double): Double =
        if (freq <= 0.0 || target <= 0.0) 0.0 else 1200.0 * log2(freq / target)

    fun accidentalText(alter: Double): String {
        val value = alter
        if (abs(value) < 0.01) return ""
        if (abs(value - 0.5) < 0.01) return "½♯"
        if (abs(value + 0.5) < 0.01) return "½♭"
        if (abs(value - 1.0) < 0.01) return "♯"
        if (abs(value + 1.0) < 0.01) return "♭"
        if (abs(value - 2.0) < 0.01) return "𝄪"
        if (abs(value + 2.0) < 0.01) return "𝄫"
        return (if (value > 0) "+" else "") + trimNumber(value)
    }

    fun noteLabel(letter: String, alter: Double, notation: String = "letters"): String {
        val index = letterNames.indexOf(letter.uppercase())
        if (index < 0) return letter
        val accidental = accidentalText(alter)
        return when (notation) {
            "solfege" -> solfegeNames[index] + accidental
            "both" -> letterNames[index] + accidental + " · " + solfegeNames[index] + accidental
            else -> letterNames[index] + accidental
        }
    }

    /**
     * Absolute spelling of a MIDI pitch. Defaults to flats, the Arabic
     * convention: the black keys read D♭ E♭ G♭ A♭ B♭.
     */
    fun spellMidi(midi: Int, preferFlats: Boolean = true, notation: String = "letters"): Triple<String, Int, Int> {
        val safe = midi.coerceIn(0, 127)
        val pc = safe % 12
        val octave = safe / 12 - 1
        val naturalIndex = letterSemitones.indexOf(pc)
        if (naturalIndex >= 0) return Triple(letterNames[naturalIndex], 0, octave)
        val letter = when (pc) {
            1 -> if (preferFlats) "D" else "C"
            3 -> if (preferFlats) "E" else "D"
            6 -> if (preferFlats) "G" else "F"
            8 -> if (preferFlats) "A" else "G"
            else -> if (preferFlats) "B" else "A"
        }
        return Triple(letter, if (preferFlats) -1 else 1, octave)
    }

    fun midiLabel(midi: Int, notation: String = "letters", preferFlats: Boolean = true): String {
        val (letter, alter, octave) = spellMidi(midi, preferFlats, notation)
        return ltr(noteLabel(letter, alter.toDouble(), notation) + octave)
    }

    fun noteNameWithoutOctave(midi: Int, notation: String = "letters"): String {
        val (letter, alter, _) = spellMidi(midi, notation = notation)
        return noteLabel(letter, alter.toDouble(), notation)
    }

    fun tunerReading(freq: Double, a4: Double = 440.0, notation: String = "letters"): TunerReading {
        if (freq <= 0.0 || !freq.isFinite()) return TunerReading()
        val exact = midiForFrequency(freq, a4)
        val nearest = exact.roundToInt()
        val target = frequencyForMidi(nearest.toDouble(), a4)
        val (letter, alter, octave) = spellMidi(nearest, notation = notation)
        return TunerReading(
            valid = true,
            freq = freq,
            cents = centsOff(freq, target),
            midi = nearest,
            target = target,
            label = noteLabel(letter, alter.toDouble(), notation),
            octave = octave,
            letter = letter,
            alter = alter
        )
    }

    /** Root spelling follows the natural letters above a quarter-tone root. */
    fun rootSpelling(pc: Double): Triple<String, Double, Double> {
        val value = ((pc % 12.0) + 12.0) % 12.0
        val whole = value.toInt()
        val half = abs(value - whole) > 0.01
        if (half) {
            for (i in letterSemitones.indices) {
                if (letterSemitones[i] > value) {
                    return Triple(letterNames[i], value - letterSemitones[i], value)
                }
            }
            return Triple("C", value - 12.0, value)
        }
        // Flat-spelled roots, matching the absolute naming above.
        val spelling = listOf(
            "C" to 0, "D" to -1, "D" to 0, "E" to -1, "E" to 0, "F" to 0,
            "G" to -1, "G" to 0, "A" to -1, "A" to 0, "B" to -1, "B" to 0
        )[whole % 12]
        return Triple(spelling.first, spelling.second.toDouble(), value)
    }

    fun scaleNotes(scale: ScaleDef, rootPc: Double = scale.rootPc, notation: String = "letters", a4: Double = 440.0): List<ScaleNote> {
        val rootInfo = rootSpelling(rootPc)
        val rootLetterIndex = letterNames.indexOf(rootInfo.first)
        val degrees = mutableListOf<ScaleNote>()
        val stepwiseLetters = scale.intervals.size == 8
        for (i in scale.intervals.indices) {
            val interval = scale.intervals[i]
            val targetMidi = 60.0 + rootPc + interval
            val octave: Int
            val letter: String
            var alter: Double
            if (stepwiseLetters) {
                octave = targetMidi.toInt() / 12 - 1
                letter = letterNames[(rootLetterIndex + i) % 7]
                val naturalMidi = ((octave + 1) * 12 + letterSemitones[letterNames.indexOf(letter)]).toDouble()
                alter = targetMidi - naturalMidi
                if (alter > 6) alter -= 12
                if (alter < -6) alter += 12
                if (alter > 2) alter -= 12
                if (alter < -2) alter += 12
            } else {
                // Pentatonic / blues: six or seven notes, spells with flats (C D E G A / C E♭ F G♭ G B♭).
                val spelled = spellMidi(targetMidi.roundToInt(), preferFlats = true)
                letter = spelled.first
                alter = spelled.second.toDouble()
                octave = spelled.third
            }
            degrees += ScaleNote(
                degree = i + 1,
                midi = targetMidi,
                letter = letter,
                alter = alter,
                octave = octave,
                name = noteLabel(letter, alter, notation),
                fullName = noteLabel(letter, alter, notation) + octave,
                frequency = frequencyForMidi(targetMidi, a4)
            )
        }
        return degrees
    }

    fun scaleFormula(scale: ScaleDef): String {
        val labels = mutableListOf<String>()
        val arabic = AppLang.isArabic
        for (i in 1 until scale.intervals.size) {
            val step = scale.intervals[i] - scale.intervals[i - 1]
            labels += when {
                abs(step - 2.0) < 0.01 -> if (arabic) "كامل" else "W"
                abs(step - 1.0) < 0.01 -> if (arabic) "نصف" else "H"
                abs(step - 1.5) < 0.01 -> if (arabic) "ثلاثة أرباع" else "¾"
                abs(step - 0.5) < 0.01 -> if (arabic) "ربع" else "¼"
                abs(step - 3.0) < 0.01 -> if (arabic) "زائدة" else "A2"
                else -> trimNumber(step)
            }
        }
        return labels.joinToString(" · ")
    }

    /** Quarter-tone aware pitch classes of a scale (fractional, e.g. 3.5). */
    fun highlightPitchClasses(notes: List<ScaleNote>): Set<Double> =
        notes.map { ((it.midi % 12.0) + 12.0) % 12.0 }.toSet()

    /** Whether a sounding pitch belongs to the highlighted set (±⅛ tone). */
    fun isPitchHighlighted(soundingMidi: Double, highlighted: Set<Double>): Boolean {
        val pc = ((soundingMidi % 12.0) + 12.0) % 12.0
        return highlighted.any { abs(it - pc) < 0.125 }
    }

    fun parseMelody(spec: String): List<MelodyNote> {
        val result = mutableListOf<MelodyNote>()
        for (token in spec.trim().split(Regex("\\s+"))) {
            if (token.isBlank()) continue
            val parts = token.split(":")
            val pitch = parts[0]
            val beats = (parts.getOrNull(1)?.toDoubleOrNull() ?: 1.0).coerceAtLeast(0.05)
            if (pitch == "R" || pitch == "r") {
                result += MelodyNote("B", 0.0, 4, beats, true, -1.0)
                continue
            }
            val match = Regex("^([A-Ga-g])([#b]?)(\\d)([#b]?)(h?)$").find(pitch) ?: continue
            val letter = match.groupValues[1].uppercase()
            val accidental = match.groupValues[2].ifBlank { match.groupValues[4] }
            var alter = when (accidental) {
                "#" -> 1.0
                "b" -> -1.0
                else -> 0.0
            }
            if (match.groupValues[5] == "h") alter -= 0.5
            val octave = match.groupValues[3].toInt()
            val letterIndex = letterNames.indexOf(letter)
            val midi = (octave + 1) * 12 + letterSemitones[letterIndex] + alter
            result += MelodyNote(letter, alter, octave, beats, false, midi)
        }
        return result
    }

    fun scaleById(id: String): ScaleDef? = allScales.firstOrNull { it.id == id }

    fun trimNumber(value: Double): String {
        return if (abs(value - value.roundToInt()) < 0.01) {
            value.roundToInt().toString()
        } else {
            String.format(Locale.US, "%.1f", value)
        }
    }

    fun formatHz(freq: Double): String = ltr(String.format(Locale.US, "%.1f Hz", freq))
    fun formatCents(cents: Double): String {
        val v = cents.roundToInt()
        return ltr(if (v > 0) "+$v¢" else "$v¢")
    }
}
