@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.qanunnative.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qanunnative.app.audio.TonePlayer
import com.qanunnative.app.data.Extras
import com.qanunnative.app.data.QanunPrefs
import com.qanunnative.app.data.Theory
import com.qanunnative.app.i18n.AppLang
import com.qanunnative.app.i18n.tr
import com.qanunnative.app.ui.components.FilledPill
import com.qanunnative.app.ui.components.FilterPill
import com.qanunnative.app.ui.components.InfoCard
import com.qanunnative.app.ui.components.MetricTile
import com.qanunnative.app.ui.components.PageHeader
import com.qanunnative.app.ui.components.PillIconButton
import com.qanunnative.app.ui.components.SectionHeading
import com.qanunnative.app.ui.components.TagPill
import com.qanunnative.app.ui.components.TonalPill
import com.qanunnative.app.ui.theme.QType
import com.qanunnative.app.ui.theme.Symbol
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.random.Random

private data class QuizOption(val id: String, val label: String)

private data class EarQuiz(
    val mode: String,
    val prompt: String,
    val options: List<QuizOption>,
    val correctId: String,
    val details: String,
    val recordKey: String = "",
    val recordAnswer: Boolean = false,
    val rootMidi: Double = 60.0,
    val intervalSemitones: Double = 0.0,
    val chordIntervals: List<Int> = emptyList(),
    val scaleMidis: List<Double> = emptyList(),
    val phrase: List<Pair<Double, Double>> = emptyList(),
    val jinsIntervals: List<Double> = emptyList(),
    val singleMidi: Double = -1.0,
)

private fun modeLabel(mode: String): String = when (mode) {
    "Intervals" -> tr("Intervals", "المسافات")
    "Scales" -> tr("Scales", "السلالم")
    "Chords" -> tr("Chords", "الكوردات")
    "Notes" -> tr("Notes", "النغمات")
    "Ajnas" -> tr("Ajnas", "الأجناس")
    else -> tr("Dictation", "الإملاء")
}

private fun pickWeakAware(
    pool: List<Extras.MicroInterval>,
    stats: Map<String, Pair<Int, Int>>,
    keyOf: (Extras.MicroInterval) -> String,
): Extras.MicroInterval {
    val weak = pool.filter {
        val (ok, total) = stats[keyOf(it)] ?: (0 to 0)
        total >= 2 && ok.toFloat() / total < 0.7f
    }
    return if (weak.isNotEmpty() && Random.nextFloat() < 0.55f) weak.random() else pool.random()
}

@Composable
fun EarTrainingScreen(
    prefs: QanunPrefs,
    tones: TonePlayer,
    stopSignal: Int,
    onMessage: (String) -> Unit,
    showHeader: Boolean = true,
    onOpenSettings: (() -> Unit)? = null,
) {
    val modes = listOf("Intervals", "Scales", "Chords", "Notes", "Ajnas", "Dictation")
    var mode by remember { mutableStateOf("Intervals") }
    var quizSerial by remember { mutableIntStateOf(0) }
    var includeQuarter by remember { mutableStateOf(false) }
    val quiz = remember(mode, prefs.notation, AppLang.code, quizSerial, includeQuarter) {
        buildQuiz(mode, prefs.notation, includeQuarter, prefs)
    }
    var answered by remember { mutableStateOf(false) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var wasCorrect by remember { mutableStateOf<Boolean?>(null) }
    var streak by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    var correct by remember { mutableIntStateOf(0) }
    var autoPlay by remember { mutableStateOf(true) }
    var previewing by remember { mutableStateOf(false) }

    // Dictation state
    var dictLength by remember { mutableIntStateOf(4) }
    var dictTarget by remember { mutableStateOf<List<Int>>(emptyList()) }
    var dictInput by remember { mutableStateOf<List<String>>(emptyList()) }
    var dictChecked by remember { mutableStateOf(false) }
    var dictCorrect by remember { mutableStateOf(false) }
    var dictPlaying by remember { mutableStateOf(false) }

    fun scaleMidisForDictation(): List<Int> = listOf(60, 62, 64, 65, 67, 69, 71, 72)

    fun newDictation() {
        val scale = scaleMidisForDictation()
        val result = mutableListOf<Int>()
        var idx = Random.nextInt(2, scale.size - 2)
        repeat(dictLength) {
            result += scale[idx.coerceIn(0, scale.lastIndex)]
            idx = (idx + Random.nextInt(-2, 3)).coerceIn(0, scale.lastIndex)
        }
        dictTarget = result
        dictInput = emptyList()
        dictChecked = false
        dictCorrect = false
        dictPlaying = false
        tones.stop()
    }

    fun playDictation() {
        if (dictTarget.isEmpty()) return
        tones.stop()
        tones.playSequence(
            notes = dictTarget.map { it.toDouble() to 0.85 },
            bpm = 80,
            gapFactor = 0.94,
            volume = 0.26f,
        )
        dictPlaying = true
    }

    fun checkDictation() {
        if (dictChecked || dictInput.size != dictTarget.size) return
        val ok = dictTarget.indices.all { i ->
            Theory.spellMidi(dictTarget[i]).first == dictInput[i]
        }
        dictChecked = true
        dictCorrect = ok
        total++
        if (ok) {
            correct++
            streak++
        } else {
            streak = 0
        }
        prefs.recordEarResult(ok, streak, "dictation")
    }

    fun playQuiz() {
        tones.stop()
        when (quiz.mode) {
            "Intervals" -> tones.playChord(
                listOf(quiz.rootMidi, quiz.rootMidi + quiz.intervalSemitones), 1500, 0.27f
            )
            "Chords" -> tones.playChord(
                quiz.chordIntervals.map { quiz.rootMidi + it }, 1600, 0.24f
            )
            "Scales" -> tones.playSequence(quiz.phrase, bpm = 80, gapFactor = 0.94, volume = 0.25f)
            "Ajnas" -> tones.playSequence(
                quiz.jinsIntervals.mapIndexed { i, interval ->
                    (quiz.rootMidi + interval) to if (i == quiz.jinsIntervals.lastIndex) 1.5 else 0.75
                },
                bpm = 78,
                gapFactor = 0.94,
                volume = 0.25f,
            )
            else -> tones.playTone(quiz.singleMidi, 1150, 0.28f)
        }
        previewing = true
    }

    fun newQuiz(nextMode: String = mode) {
        mode = nextMode
        answered = false
        selectedId = null
        wasCorrect = null
        previewing = false
        tones.stop()
        quizSerial++
        if (nextMode == "Dictation") newDictation()
    }

    fun answer(id: String) {
        if (answered) return
        selectedId = id
        val isCorrect = id == quiz.correctId
        wasCorrect = isCorrect
        answered = true
        total++
        if (isCorrect) {
            correct++
            streak++
        } else {
            streak = 0
        }
        prefs.recordEarResult(isCorrect, streak, quiz.recordKey.ifBlank { null })
        tones.stop()
        previewing = false
    }

    LaunchedEffect(quizSerial) {
        if (quizSerial > 0 && autoPlay && mode != "Dictation") {
            delay(180)
            playQuiz()
        }
    }
    LaunchedEffect(mode) {
        if (mode == "Dictation" && dictTarget.isEmpty()) newDictation()
    }
    LaunchedEffect(previewing) {
        if (previewing) {
            val duration = when (quiz.mode) {
                "Scales" -> ((quiz.phrase.sumOf { it.second } * 750.0) + 500).toLong()
                "Ajnas" -> 2600L
                "Intervals", "Chords" -> 1700L
                else -> 1250L
            }
            delay(duration)
            previewing = false
        }
    }
    LaunchedEffect(dictPlaying) {
        if (dictPlaying) {
            delay(dictTarget.size * 700L + 500L)
            dictPlaying = false
        }
    }
    LaunchedEffect(stopSignal) {
        if (stopSignal > 0) {
            tones.stop()
            previewing = false
            dictPlaying = false
        }
    }
    DisposableEffect(Unit) { onDispose { tones.stop() } }

    val cs = MaterialTheme.colorScheme
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (showHeader) 6.dp else 4.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showHeader) {
            item {
                PageHeader(
                    title = tr("Ear training", "التدريب السمعي"),
                    actions = {
                        if (onOpenSettings != null) {
                            PillIconButton(
                                icon = "settings",
                                contentDescription = tr("Settings", "الإعدادات"),
                                onClick = onOpenSettings,
                            )
                        }
                    },
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                modes.forEach { value ->
                    FilterPill(
                        label = modeLabel(value),
                        selected = mode == value,
                        onClick = {
                            if (mode != value) newQuiz(value)
                        },
                    )
                }
            }
        }

        if (mode == "Dictation") {
            item {
                InfoCard {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TagPill(text = modeLabel(mode))
                            Spacer(Modifier.weight(1f))
                            Text(
                                tr("Streak %d", "تتابع %d", streak),
                                style = MaterialTheme.typography.labelLarge,
                                color = cs.primary,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            tr(
                                "Listen and name the notes you hear",
                                "أنصت وسمِّ النغمات التي تسمعها",
                            ),
                            style = QType.title(22.sp),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                tr("Notes", "عدد النغمات"),
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurfaceVariant,
                            )
                            listOf(3, 4, 5).forEach { length ->
                                FilterPill(
                                    label = "$length",
                                    selected = dictLength == length,
                                    onClick = {
                                        if (dictLength != length) {
                                            dictLength = length
                                            newDictation()
                                        }
                                    },
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            FilledPill(
                                text = if (dictPlaying) tr("Playing…", "جارٍ التشغيل…") else tr("Play phrase", "شغّل الجملة"),
                                onClick = { if (!dictPlaying) playDictation() },
                                icon = if (dictPlaying) "graphic_eq" else "play_arrow",
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        if (dictTarget.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                dictTarget.indices.forEach { i ->
                                    val entered = dictInput.getOrNull(i)
                                    val targetLetter = Theory.spellMidi(dictTarget[i]).first
                                    val slotCorrect = dictChecked && entered == targetLetter
                                    val slotWrong = dictChecked && entered != null && entered != targetLetter
                                    Column(
                                        modifier = Modifier
                                            .padding(vertical = 4.dp)
                                            .background(
                                                when {
                                                    slotCorrect -> cs.primaryContainer
                                                    slotWrong -> cs.errorContainer
                                                    else -> cs.surfaceContainerHigh
                                                },
                                                RoundedCornerShape(16.dp),
                                            )
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Text(
                                            text = entered?.let { Theory.noteLabel(it, 0.0, prefs.notation) } ?: "—",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = when {
                                                slotCorrect -> cs.onPrimaryContainer
                                                slotWrong -> cs.onErrorContainer
                                                else -> cs.onSurface
                                            },
                                        )
                                        if (dictChecked) {
                                            Text(
                                                text = Theory.noteLabel(targetLetter, 0.0, prefs.notation),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            if (!dictChecked) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Theory.letterNames.forEach { letter ->
                                        TonalPill(
                                            text = Theory.noteLabel(letter, 0.0, prefs.notation),
                                            onClick = {
                                                if (dictInput.size < dictTarget.size) {
                                                    dictInput = dictInput + letter
                                                }
                                            },
                                            container = cs.secondaryContainer,
                                            content = cs.onSecondaryContainer,
                                            height = 46.dp,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TonalPill(
                                        text = tr("Undo", "تراجع"),
                                        onClick = { dictInput = dictInput.dropLast(1) },
                                        icon = "arrow_back",
                                        container = cs.surfaceContainerHigh,
                                        content = cs.onSurface,
                                    )
                                    Spacer(Modifier.weight(1f))
                                    FilledPill(
                                        text = tr("Check", "تحقّق"),
                                        onClick = { checkDictation() },
                                        icon = "check",
                                        enabled = dictInput.size == dictTarget.size,
                                    )
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    TagPill(
                                        text = if (dictCorrect) tr("Correct", "صحيح") else tr("Not quite", "ليس تماماً"),
                                        container = if (dictCorrect) cs.primaryContainer else cs.errorContainer,
                                        content = if (dictCorrect) cs.onPrimaryContainer else cs.onErrorContainer,
                                    )
                                    Spacer(Modifier.weight(1f))
                                    TonalPill(
                                        text = tr("Retry", "إعادة"),
                                        onClick = {
                                            dictInput = emptyList()
                                            dictChecked = false
                                            dictCorrect = false
                                        },
                                        container = cs.surfaceContainerHigh,
                                        content = cs.onSurface,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    FilledPill(
                                        text = tr("Next", "التالي"),
                                        onClick = { newDictation() },
                                        icon = "arrow_forward",
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                tr("Auto-play next question", "تشغيل السؤال التالي تلقائياً"),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                            Spacer(Modifier.weight(1f))
                            Switch(checked = autoPlay, onCheckedChange = { autoPlay = it })
                        }
                    }
                }
            }
        } else {
            item {
                InfoCard {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TagPill(text = modeLabel(mode))
                            Spacer(Modifier.weight(1f))
                            Text(
                                tr("Streak %d", "تتابع %d", streak),
                                style = MaterialTheme.typography.labelLarge,
                                color = cs.primary,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            quiz.prompt,
                            style = QType.title(23.sp),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            FilledPill(
                                text = if (previewing) tr("Stop", "إيقاف") else tr("Play sound", "شغّل الصوت"),
                                onClick = {
                                    if (previewing) {
                                        tones.stop()
                                        previewing = false
                                    } else {
                                        playQuiz()
                                    }
                                },
                                icon = if (previewing) "pause" else "play_arrow",
                            )
                        }
                        if (mode == "Intervals" || mode == "Scales") {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (mode == "Intervals") {
                                    FilterPill(
                                        label = tr("Quarter tones", "أرباع الأصوات"),
                                        selected = includeQuarter,
                                        onClick = {
                                            includeQuarter = !includeQuarter
                                            newQuiz("Intervals")
                                        },
                                        icon = "music_note",
                                    )
                                }
                                if (mode == "Scales") {
                                    TagPill(
                                        text = tr("Phrase in a random key", "جملة في مفتاح عشوائي"),
                                        container = cs.tertiaryContainer,
                                        content = cs.onTertiaryContainer,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        quiz.options.forEach { option ->
                            val isCorrect = answered && option.id == quiz.correctId
                            val isWrong = answered && selectedId == option.id && wasCorrect == false
                            Button(
                                onClick = { answer(option.id) },
                                enabled = !answered,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).height(52.dp),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isCorrect) cs.primary else cs.secondaryContainer,
                                    contentColor = if (isCorrect) cs.onPrimary else cs.onSecondaryContainer,
                                    disabledContainerColor = when {
                                        isCorrect -> cs.primary
                                        isWrong -> cs.errorContainer
                                        else -> cs.surfaceContainerHighest
                                    },
                                    disabledContentColor = if (isCorrect) cs.onPrimary else cs.onSurface,
                                ),
                            ) {
                                Text(
                                    option.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Start,
                                )
                            }
                        }
                        if (answered) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (wasCorrect == true) cs.primaryContainer else cs.errorContainer,
                                        MaterialTheme.shapes.medium,
                                    )
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val bannerContent = if (wasCorrect == true) cs.onPrimaryContainer else cs.onErrorContainer
                                Symbol(
                                    if (wasCorrect == true) "check_circle" else "close",
                                    size = 21.dp,
                                    color = bannerContent,
                                    filled = wasCorrect == true,
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        if (wasCorrect == true) tr("Correct", "صحيح") else tr("Not quite", "ليس تماماً"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = bannerContent,
                                    )
                                    Text(
                                        quiz.details,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = bannerContent,
                                    )
                                }
                                TonalPill(
                                    text = tr("Next", "التالي"),
                                    onClick = { newQuiz() },
                                    container = bannerContent,
                                    content = if (wasCorrect == true) cs.primaryContainer else cs.errorContainer,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                tr("Auto-play next question", "تشغيل السؤال التالي تلقائياً"),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                            Spacer(Modifier.weight(1f))
                            Switch(checked = autoPlay, onCheckedChange = { autoPlay = it })
                        }
                    }
                }
            }
        }

        item {
            InfoCard {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TagPill(
                            text = tr("Streak & accuracy", "التتابع والدقة"),
                            container = cs.tertiaryContainer,
                            content = cs.onTertiaryContainer,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            tr("%d correct of %d this session", "%d صحيحة من %d في هذه الجلسة", correct, total),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    val sessionAccuracy = if (total > 0) correct * 100 / total else 0
                    val allAccuracy = if (prefs.earAnswered > 0) prefs.earCorrect * 100 / prefs.earAnswered else 0
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile(
                            value = "$streak",
                            label = tr("Current streak", "التتابع الحالي"),
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            value = "${prefs.bestEarStreak}",
                            label = tr("Best streak", "أفضل تتابع"),
                            modifier = Modifier.weight(1f),
                            accent = cs.tertiary,
                        )
                        MetricTile(
                            value = if (total > 0) "$sessionAccuracy%" else "—",
                            label = tr("Accuracy", "الدقة"),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        tr(
                            "All-time: %d / %d correct · %d%% accuracy.",
                            "الإجمالي: %d / %d صحيحة · دقة %d%%.",
                            prefs.earCorrect, prefs.earAnswered, allAccuracy,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                    )
                    val weak = prefs.earIntervalStats.entries
                        .filter { it.value.second >= 3 && it.value.first.toFloat() / it.value.second < 0.6f }
                        .sortedBy { it.value.first.toFloat() / it.value.second }
                        .take(3)
                    if (weak.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            tr(
                                "Weak areas get extra questions: %s",
                                "المواضيع الضعيفة تحصل على أسئلة إضافية: %s",
                                weak.joinToString(" · ") { entry ->
                                    val code = entry.key.removePrefix("interval:")
                                    when {
                                        code.startsWith("m:") -> Extras.microIntervals.firstOrNull { it.id == code.removePrefix("m:") }?.displayName() ?: code
                                        code.startsWith("i:") -> Theory.intervals.firstOrNull { it.short == code.removePrefix("i:") }?.displayName() ?: code
                                        else -> code
                                    }
                                },
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary,
                        )
                    }
                }
            }
        }

        item {
            InfoCard {
                Column {
                    SectionHeading(
                        title = tr("Listen closely", "أنصت جيداً"),
                        subtitle = tr("The answer is in the colour of the sound", "الجواب في لون الصوت"),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        tr(
                            "Intervals can include quarter tones; scales and maqams are played as short sayr phrases in random keys; ajnas are three- to five-note cells; dictation asks you to name the notes you hear. Weak areas are practised more often.",
                            "يمكن أن تشمل المسافات أرباع الأصوات؛ وتُعزف السلالم والمقامات كجمل سير قصيرة في مفاتيح عشوائية؛ والأجناس خلايا من ثلاث إلى خمس نغمات؛ والإملاء يطلب تسمية النغمات التي تسمعها. وتُمارس المواضيع الضعيفة أكثر.",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun buildQuiz(
    mode: String,
    notation: String,
    includeQuarter: Boolean,
    prefs: QanunPrefs,
): EarQuiz {
    return when (mode) {
        "Intervals" -> {
            val root = (52 + Random.nextInt(15)).toDouble()
            data class Iv(val key: String, val name: String, val semitones: Double, val short: String)
            val pool = buildList {
                Theory.intervals.forEach { add(Iv("i:${it.short}", it.displayName(), it.semitones.toDouble(), it.short)) }
                if (includeQuarter) {
                    Extras.microIntervals.forEach { add(Iv("m:${it.id}", it.displayName(), it.semitones, it.short)) }
                }
            }
            val correct = pickWeakAware(
                pool.map { Extras.MicroInterval(it.key, it.name, it.name, it.semitones, it.short) },
                prefs.earIntervalStats,
            ) { "interval:${it.id}" }.let { picked -> pool.first { it.key == picked.id } }
            val options = (pool.filter { it.key != correct.key }.shuffled().take(3) + correct).shuffled()
            EarQuiz(
                mode = mode,
                prompt = tr("Which interval do you hear?", "أي مسافة تسمع؟"),
                options = options.map { QuizOption(it.key, "${it.name}  (${it.short})") },
                correctId = correct.key,
                details = tr(
                    "%s · %s semitones",
                    "%s · %s نصف تون",
                    correct.name, Theory.trimNumber(correct.semitones),
                ),
                recordKey = "interval:${correct.key}",
                rootMidi = root,
                intervalSemitones = correct.semitones,
            )
        }
        "Scales" -> {
            val pool = (Theory.maqams + Theory.westernScales).shuffled()
            val correct = pool.first()
            val options = (pool.drop(1).take(3) + correct).shuffled()
            val rootChoices = listOf(0.0, 2.0, 3.5, 5.0, 7.0, 9.0, 10.0, 10.5)
            val root = rootChoices.random()
            val notes = Theory.scaleNotes(correct, rootPc = root, notation = notation)
            val phrase = Extras.sayrSequence(correct, notes)
            EarQuiz(
                mode = mode,
                prompt = tr("Which scale or maqam do you hear?", "أي سلّم أو مقام تسمع؟"),
                options = options.map { scale ->
                    QuizOption(
                        scale.id,
                        if (AppLang.isArabic) scale.arabic.ifBlank { scale.name }
                        else scale.name + if (scale.arabic.isNotBlank()) " · ${scale.arabic}" else "",
                    )
                },
                correctId = correct.id,
                details = "${correct.displayName()} · ${Theory.scaleFormula(correct)} · ${
                    tr("root", "القرار")
                } ${Extras.rootName(root, notation)}",
                recordKey = "scale:${correct.id}",
                scaleMidis = notes.map { it.midi },
                phrase = phrase,
            )
        }
        "Chords" -> {
            val root = (48 + Random.nextInt(16)).toDouble()
            val correct = Theory.chords.random()
            val options = (Theory.chords.shuffled().take(3) + correct)
                .distinctBy { it.name }
                .shuffled()
            EarQuiz(
                mode = mode,
                prompt = tr("Which chord quality do you hear?", "أي نوع كورد تسمع؟"),
                options = options.map { QuizOption(it.name, "${it.displayName()}  (${it.symbol})") },
                correctId = correct.name,
                details = tr(
                    "%s · %s root",
                    "%s · القرار %s",
                    correct.displayName(),
                    Theory.midiLabel(root.roundToInt(), notation),
                ),
                recordKey = "chord:${correct.name}",
                rootMidi = root,
                chordIntervals = correct.intervals,
            )
        }
        "Ajnas" -> {
            val correct = Extras.jinsDefs.random()
            val options = (Extras.jinsDefs.filter { it.id != correct.id }.shuffled().take(3) + correct).shuffled()
            val root = 60.0
            EarQuiz(
                mode = mode,
                prompt = tr("Which jins do you hear?", "أي جنس تسمع؟"),
                options = options.map { QuizOption(it.id, "${it.displayName()} (${it.size})") },
                correctId = correct.id,
                details = "${correct.displayName()} · ${correct.intervals.joinToString(" · ") { Theory.trimNumber(it) }}",
                recordKey = "jins:${correct.id}",
                rootMidi = root,
                jinsIntervals = correct.intervals,
            )
        }
        "Dictation" -> EarQuiz(
            mode = "Dictation",
            prompt = "",
            options = emptyList(),
            correctId = "",
            details = "",
        )
        else -> {
            val naturals = (48..72).filter { it % 12 in listOf(0, 2, 4, 5, 7, 9, 11) }
            val midi = naturals.random()
            val letter = Theory.spellMidi(midi).first
            val options = (
                Theory.letterNames.filter { it != letter }.shuffled().take(3) + letter
                ).shuffled()
            EarQuiz(
                mode = "Notes",
                prompt = tr("Which note do you hear?", "أي نغمة تسمع؟"),
                options = options.map {
                    QuizOption(it, Theory.noteLabel(it, 0.0, notation))
                },
                correctId = letter,
                details = "${Theory.midiLabel(midi, notation)} · ${Theory.formatHz(Theory.frequencyForMidi(midi.toDouble()))}",
                recordKey = "note:$letter",
                singleMidi = midi.toDouble(),
            )
        }
    }
}
