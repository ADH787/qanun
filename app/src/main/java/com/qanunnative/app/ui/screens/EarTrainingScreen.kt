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
    val rootMidi: Double = 60.0,
    val intervalSemitones: Int = 0,
    val chordIntervals: List<Int> = emptyList(),
    val scaleMidis: List<Double> = emptyList(),
    val singleMidi: Double = -1.0,
)

private fun modeLabel(mode: String): String = when (mode) {
    "Intervals" -> tr("Intervals", "المسافات")
    "Scales" -> tr("Scales", "السلالم")
    "Chords" -> tr("Chords", "الكوردات")
    else -> tr("Notes", "النغمات")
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
    var mode by remember { mutableStateOf("Intervals") }
    var quizSerial by remember { mutableIntStateOf(0) }
    val quiz = remember(mode, prefs.notation, AppLang.code, quizSerial) {
        buildQuiz(mode, prefs.notation)
    }
    var answered by remember { mutableStateOf(false) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var wasCorrect by remember { mutableStateOf<Boolean?>(null) }
    var streak by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    var correct by remember { mutableIntStateOf(0) }
    var autoPlay by remember { mutableStateOf(true) }
    var previewing by remember { mutableStateOf(false) }

    fun playQuiz() {
        tones.stop()
        when (quiz.mode) {
            "Intervals" -> tones.playChord(
                listOf(quiz.rootMidi, quiz.rootMidi + quiz.intervalSemitones), 1500, 0.27f
            )
            "Chords" -> tones.playChord(
                quiz.chordIntervals.map { quiz.rootMidi + it }, 1600, 0.24f
            )
            "Scales" -> tones.playScale(quiz.scaleMidis, bpm = 78)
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
        prefs.recordEarResult(isCorrect, streak)
        tones.stop()
        previewing = false
    }

    LaunchedEffect(quizSerial) {
        if (quizSerial > 0 && autoPlay) {
            delay(180)
            playQuiz()
        }
    }
    LaunchedEffect(previewing) {
        if (previewing) {
            val duration = when (quiz.mode) {
                "Scales" -> (quiz.scaleMidis.size * 640L + 500L)
                "Intervals", "Chords" -> 1700L
                else -> 1250L
            }
            delay(duration)
            previewing = false
        }
    }
    LaunchedEffect(stopSignal) {
        if (stopSignal > 0) {
            tones.stop()
            previewing = false
        }
    }
    DisposableEffect(Unit) { onDispose { tones.stop() } }

    val cs = MaterialTheme.colorScheme
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (showHeader) 6.dp else 4.dp, bottom = 36.dp),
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
                listOf("Intervals", "Scales", "Chords", "Notes").forEach { value ->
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
                            height = 54.dp,
                        )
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
                                height = 38.dp,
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
                            "Intervals use a harmonic pair; chords are played as a block; scales and maqams ascend across the octave. Use the sound rather than the options. Repeated questions are shuffled in difficulty as you go.",
                            "تُعزف المسافات زوجاً هارمونياً، والكوردات كتلةً واحدة، وتصعد السلالم والمقامات عبر الأوكتاف. اعتمد على الصوت لا على الخيارات. وتتنوّع الأسئلة المتكررة في صعوبتها تدريجياً."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun buildQuiz(mode: String, notation: String): EarQuiz {
    return when (mode) {
        "Intervals" -> {
            val root = (52 + Random.nextInt(15)).toDouble()
            val correct = Theory.intervals.random()
            val options = (Theory.intervals.shuffled().take(3) + correct)
                .distinctBy { it.short }
                .shuffled()
            EarQuiz(
                mode = mode,
                prompt = tr("Which interval do you hear?", "أي مسافة تسمع؟"),
                options = options.map { QuizOption(it.short, "${it.displayName()}  (${it.short})") },
                correctId = correct.short,
                details = tr(
                    "%s · %d semitones",
                    "%s · %d نصف تون",
                    correct.displayName(), correct.semitones,
                ),
                rootMidi = root,
                intervalSemitones = correct.semitones,
            )
        }
        "Scales" -> {
            val pool = (Theory.maqams + Theory.westernScales).shuffled()
            val correct = pool.first()
            val options = (pool.drop(1).take(3) + correct).shuffled()
            val notes = Theory.scaleNotes(correct, notation = notation)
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
                details = "${correct.displayName()} · ${Theory.scaleFormula(correct)}",
                scaleMidis = notes.map { it.midi },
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
                rootMidi = root,
                chordIntervals = correct.intervals,
            )
        }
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
                singleMidi = midi.toDouble(),
            )
        }
    }
}
