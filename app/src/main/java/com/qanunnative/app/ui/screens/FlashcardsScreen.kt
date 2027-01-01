@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.qanunnative.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.qanunnative.app.audio.TonePlayer
import com.qanunnative.app.audio.TunerEngine
import com.qanunnative.app.data.QanunPrefs
import com.qanunnative.app.data.Theory
import com.qanunnative.app.i18n.ltr
import com.qanunnative.app.i18n.tr
import com.qanunnative.app.ui.components.FilterPill
import com.qanunnative.app.ui.components.InfoCard
import com.qanunnative.app.ui.components.MetricTile
import com.qanunnative.app.ui.components.PageHeader
import com.qanunnative.app.ui.components.PillIconButton
import com.qanunnative.app.ui.components.SectionHeading
import com.qanunnative.app.ui.components.StaffView
import com.qanunnative.app.ui.components.TagPill
import com.qanunnative.app.ui.components.TonalPill
import com.qanunnative.app.ui.theme.QType
import com.qanunnative.app.ui.theme.Symbol
import kotlinx.coroutines.delay
import kotlin.random.Random

private fun answerClarityGate(prefs: QanunPrefs): Double =
    0.30 + (1.0 - prefs.micSensitivity / 100.0) * 0.50

private fun answerLevelGate(prefs: QanunPrefs): Double =
    0.0013 + (1.0 - prefs.micSensitivity / 100.0) * 0.0064

private fun answerHoldMs(prefs: QanunPrefs): Long =
    (600.0 + (1.0 - prefs.micSensitivity / 100.0) * 1200.0).toLong().coerceIn(600L, 1800L)

@Composable
fun FlashcardsScreen(
    prefs: QanunPrefs,
    tones: TonePlayer,
    stopSignal: Int,
    onMessage: (String) -> Unit,
    showHeader: Boolean = true,
    onOpenSettings: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var clef by remember { mutableStateOf("treble") }
    var answerMode by remember { mutableStateOf("Play answer") }
    var questionMidi by remember { mutableIntStateOf(randomNaturalMidi("treble")) }
    var answered by remember { mutableStateOf(false) }
    var wasCorrect by remember { mutableStateOf<Boolean?>(null) }
    var pickedLetter by remember { mutableStateOf<String?>(null) }
    var streak by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    var correct by remember { mutableIntStateOf(0) }
    var micListening by remember { mutableStateOf(false) }
    var micMidi by remember { mutableStateOf<Int?>(null) }
    var micFreq by remember { mutableStateOf(0.0) }
    var micCandidatePc by remember { mutableIntStateOf(-1) }
    var micCandidateSince by remember { mutableLongStateOf(0L) }
    var micProgress by remember { mutableFloatStateOf(0f) }
    var micMissFrames by remember { mutableIntStateOf(0) }
    var denied by remember { mutableStateOf(false) }
    var permissionInFlight by remember { mutableStateOf(false) }

    val correctLetter = Theory.spellMidi(questionMidi).first
    val options = remember(questionMidi) {
        val others = Theory.letterNames.filter { it != correctLetter }.shuffled().take(3)
        (others + correctLetter).shuffled()
    }
    fun clearMicReading() {
        micMidi = null
        micFreq = 0.0
        micCandidatePc = -1
        micCandidateSince = 0L
        micProgress = 0f
        micMissFrames = 0
    }

    val micEngine = remember {
        TunerEngine { frame ->
            if (micListening) {
                // "Play answer" only listens to a clear, confident pitch; quiet
                // room noise and short transients are ignored.
                val usable = frame.frequency > 0.0 &&
                    frame.clarity >= answerClarityGate(prefs) &&
                    frame.level >= answerLevelGate(prefs)
                if (usable) {
                    val reading = Theory.tunerReading(frame.frequency, prefs.a4.toDouble(), prefs.notation)
                    if (reading.valid) {
                        micMissFrames = 0
                        val pc = ((reading.midi % 12) + 12) % 12
                        val now = System.currentTimeMillis()
                        if (pc != micCandidatePc) {
                            micCandidatePc = pc
                            micCandidateSince = now
                            micProgress = 0f
                        } else {
                            val held = (now - micCandidateSince).coerceAtLeast(0L)
                            micProgress = (held.toFloat() / answerHoldMs(prefs).toFloat()).coerceIn(0f, 1f)
                        }
                        micMidi = reading.midi
                        micFreq = reading.freq
                    } else {
                        micMissFrames++
                        if (micMissFrames >= 3) clearMicReading()
                    }
                } else {
                    micMissFrames++
                    if (micMissFrames >= 2) {
                        clearMicReading()
                    } else if (frame.level < 0.0015) {
                        micMidi = null
                        micFreq = 0.0
                    }
                }
            }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionInFlight = false
        if (granted) {
            denied = false
            if (micEngine.start()) micListening = true
        } else {
            denied = true
        }
    }

    fun startMic() {
        if (denied) return
        val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (!allowed) {
            if (!permissionInFlight) {
                permissionInFlight = true
                permission.launch(Manifest.permission.RECORD_AUDIO)
            }
            return
        }
        if (micEngine.start()) {
            clearMicReading()
            micListening = true
            denied = false
        }
    }

    fun stopMic() {
        micEngine.stop()
        micListening = false
        clearMicReading()
    }

    fun grade(pickedPc: Int) {
        if (answered) return
        val correctPc = questionMidi % 12
        val isCorrect = pickedPc == correctPc
        wasCorrect = isCorrect
        answered = true
        total++
        if (isCorrect) {
            correct++
            streak++
        } else {
            streak = 0
        }
        prefs.recordFlashResult(isCorrect, streak, correctLetter)
        stopMic()
        tones.stop()
    }

    fun gradeLetter(letter: String) {
        if (answered) return
        pickedLetter = letter
        val letterIndex = Theory.letterNames.indexOf(letter)
        if (letterIndex >= 0) grade(Theory.letterSemitones[letterIndex])
    }

    fun nextMidi(): Int {
        val all = naturalMidis(clef)
        val weak = Theory.letterNames.filter { letter ->
            val (ok, total) = prefs.flashLetterStats[letter] ?: (0 to 0)
            total >= 2 && ok.toFloat() / total < 0.7f
        }
        if (weak.isNotEmpty() && Random.nextFloat() < 0.55f) {
            val candidates = all.filter { Theory.spellMidi(it).first in weak }
            if (candidates.isNotEmpty()) return candidates.random()
        }
        return all.random()
    }

    fun nextQuestion() {
        questionMidi = nextMidi()
        answered = false
        wasCorrect = null
        pickedLetter = null
        clearMicReading()
        tones.stop()
    }

    // The answer only counts after a clear pitch is held steadily for
    // ANSWER_HOLD_MS; changing notes or silence cancels the timer.
    LaunchedEffect(micCandidatePc, micCandidateSince, answerMode, micListening, answered, prefs.micSensitivity) {
        val pc = micCandidatePc
        if (answerMode == "Play answer" && micListening && !answered && pc >= 0) {
            val elapsed = System.currentTimeMillis() - micCandidateSince
            val remaining = (answerHoldMs(prefs) - elapsed).coerceAtLeast(0L)
            if (remaining > 0) delay(remaining)
            if (!answered && micListening && answerMode == "Play answer" && micCandidatePc == pc) {
                grade(pc)
            }
        }
    }
    LaunchedEffect(answerMode, answered) {
        if (answerMode == "Play answer" && !answered) {
            delay(260)
            if (!answered) startMic()
        } else if (answerMode != "Play answer") {
            stopMic()
        }
    }
    LaunchedEffect(answered, wasCorrect) {
        if (answered && wasCorrect == true) {
            delay(680)
            nextQuestion()
        }
    }
    LaunchedEffect(stopSignal) {
        if (stopSignal > 0) tones.stop()
    }
    DisposableEffect(Unit) { onDispose { micEngine.stop(); tones.stop() } }
    val lifecycleOwner = LocalLifecycleOwner.current
    val liveAnswerMode by rememberUpdatedState(answerMode)
    val liveAnswered by rememberUpdatedState(answered)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                micEngine.stop()
                micListening = false
                clearMicReading()
                tones.stop()
            } else if (event == Lifecycle.Event.ON_START && liveAnswerMode == "Play answer" && !liveAnswered) {
                startMic()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val staffNote = remember(questionMidi, clef) {
        val (letter, alter, octave) = Theory.spellMidi(questionMidi)
        Theory.MelodyNote(letter, alter.toDouble(), octave, 4.0, false, questionMidi.toDouble())
    }
    val cs = MaterialTheme.colorScheme

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (showHeader) 6.dp else 4.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showHeader) {
            item {
                PageHeader(
                    title = tr("Flashcards", "البطاقات التعليمية"),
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
                listOf("treble", "bass").forEach { value ->
                    FilterPill(
                        label = if (value == "treble") tr("Treble clef", "مفتاح صول") else tr("Bass clef", "مفتاح فا"),
                        selected = clef == value,
                        onClick = {
                            if (clef != value) {
                                clef = value
                                questionMidi = randomNaturalMidi(value)
                                answered = false
                                wasCorrect = null
                                pickedLetter = null
                                stopMic()
                            }
                        },
                    )
                }
                listOf("Tap answer", "Play answer").forEach { value ->
                    FilterPill(
                        label = if (value == "Tap answer") tr("Tap answer", "اختر الجواب") else tr("Play answer", "اعزف الجواب"),
                        selected = answerMode == value,
                        onClick = {
                            answerMode = value
                            stopMic()
                        },
                        icon = if (value == "Play answer") "graphic_eq" else "check_circle",
                    )
                }
            }
        }

        item {
            InfoCard {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TagPill(
                            text = if (clef == "treble") tr("Treble", "صول") else tr("Bass", "فا"),
                        )
                        Spacer(Modifier.width(8.dp))
                        TagPill(
                            text = if (answerMode == "Tap answer") tr("Name it", "سمِّها") else tr("Play it", "اعزفها"),
                            container = cs.tertiaryContainer,
                            content = cs.onTertiaryContainer,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            tr("Streak %d", "تتابع %d", streak),
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.primary,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    StaffView(
                        notes = listOf(staffNote),
                        clef = clef,
                        height = 180.dp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (answerMode == "Tap answer") {
                            tr("Which note is written on the staff?", "ما النوتة المكتوبة على المدرج؟")
                        } else {
                            tr("Play the note you see on your instrument or sing it.", "اعزف النوتة التي تراها على آلتك أو غنِّها.")
                        },
                        style = QType.title(18.sp),
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    if (answerMode == "Tap answer") {
                        val rows = options.chunked(2)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            rows.forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    row.forEach { letter ->
                                        val selected = pickedLetter == letter
                                        val isRight = answered && letter == correctLetter
                                        val isWrong = answered && selected && wasCorrect == false
                                        Button(
                                            onClick = { gradeLetter(letter) },
                                            enabled = !answered,
                                            modifier = Modifier.weight(1f).height(54.dp),
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = when {
                                                    isRight -> cs.primary
                                                    else -> cs.secondaryContainer
                                                },
                                                contentColor = if (isRight) cs.onPrimary else cs.onSecondaryContainer,
                                                disabledContainerColor = when {
                                                    isRight -> cs.primary
                                                    isWrong -> cs.errorContainer
                                                    else -> cs.surfaceContainerHighest
                                                },
                                                disabledContentColor = if (isRight) cs.onPrimary else cs.onSurface,
                                            ),
                                        ) {
                                            Text(
                                                Theory.noteLabel(letter, 0.0, prefs.notation),
                                                style = MaterialTheme.typography.titleMedium,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            if (denied) {
                                Text(
                                    tr(
                                        "Microphone permission is needed for automatic listening.",
                                        "إذن الميكروفون مطلوب للاستماع التلقائي."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.error,
                                )
                                Spacer(Modifier.height(8.dp))
                                TonalPill(
                                    text = tr("Allow microphone", "السماح بالميكروفون"),
                                    onClick = {
                                        denied = false
                                        permissionInFlight = false
                                        startMic()
                                    },
                                    icon = "mic",
                                    container = cs.primary,
                                    content = cs.onPrimary,
                                )
                            } else {
                                val reading = if (micFreq > 0) Theory.tunerReading(
                                    micFreq, prefs.a4.toDouble(), prefs.notation
                                ) else Theory.TunerReading()
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            Modifier
                                                .size(8.dp)
                                                .background(
                                                    if (micListening) cs.primary else cs.outline,
                                                    CircleShape,
                                                ),
                                        )
                                        Spacer(Modifier.width(7.dp))
                                        Text(
                                            if (reading.valid && micCandidatePc >= 0) {
                                                tr(
                                                    "Hearing %s%s · hold to answer…",
                                                    "أسمع %s%s · ثبّت النغمة للجواب…",
                                                    reading.label, reading.octave.toString(),
                                                )
                                            } else if (reading.valid) {
                                                tr(
                                                    "Hearing %s%s · %s",
                                                    "أسمع %s%s · %s",
                                                    reading.label, reading.octave.toString(), Theory.formatHz(reading.freq),
                                                )
                                            } else if (micListening) {
                                                tr("Mic live — play a steady note", "الميكروفون يعمل — اعزف نغمة ثابتة")
                                            } else {
                                                tr("Preparing the microphone…", "جارٍ تجهيز الميكروفون…")
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = cs.primary,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                    if (micListening && micCandidatePc >= 0 && !answered) {
                                        Spacer(Modifier.height(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 24.dp)
                                                .height(6.dp)
                                                .background(cs.surfaceContainerHigh, CircleShape),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(micProgress.coerceIn(0f, 1f))
                                                    .height(6.dp)
                                                    .background(cs.primary, CircleShape),
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            tr("Hold a clear note for about a second", "اثبت على نغمة واضحة نحو ثانية"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (answered) {
                        Spacer(Modifier.height(12.dp))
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
                                size = 22.dp,
                                color = bannerContent,
                                filled = wasCorrect == true,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (wasCorrect == true) tr("Correct", "صحيح") else tr("Not quite", "ليس تماماً"),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = bannerContent,
                                )
                                Text(
                                    tr(
                                        "The note is %s.",
                                        "النوتة هي %s.",
                                        ltr(Theory.noteLabel(correctLetter, 0.0, prefs.notation) + (questionMidi / 12 - 1))
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = bannerContent,
                                )
                            }
                            TextButton(onClick = { tones.playTone(questionMidi.toDouble(), 900) }) {
                                Text(tr("Hear", "استمع"), color = bannerContent)
                            }
                            if (wasCorrect == false) {
                                TonalPill(
                                    text = tr("Next", "التالي"),
                                    onClick = { nextQuestion() },
                                    container = bannerContent,
                                    content = if (wasCorrect == true) cs.primaryContainer else cs.errorContainer,
                                )
                            }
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
                    val allAccuracy = if (prefs.flashAnswered > 0) prefs.flashCorrect * 100 / prefs.flashAnswered else 0
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile(
                            value = "$streak",
                            label = tr("Current streak", "التتابع الحالي"),
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            value = "${prefs.bestFlashStreak}",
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
                            "All-time: %d / %d correct · %d%% accuracy. A correct card advances automatically.",
                            "الإجمالي: %d / %d صحيحة · دقة %d%%. البطاقة الصحيحة تنتقل تلقائياً.",
                            prefs.flashCorrect, prefs.flashAnswered, allAccuracy,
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
                        title = tr("How it works", "كيف يعمل"),
                        subtitle = tr("Tap answer or play answer", "اختر الجواب أو اعزفه"),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        tr(
                            "The detector compares the pitch class, not the octave, so any comfortable octave is accepted. Switch to bass clef to practise the lower staff; the microphone is only opened while you are listening.",
                            "يقارن الكاشف صنف الطبقة لا الأوكتاف، لذا تُقبل أي طبقة مريحة. بدّل إلى مفتاح فا لتتمرّن على المدرج السفلي؛ ولا يُفتح الميكروفون إلا أثناء الاستماع."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun naturalMidis(clef: String): List<Int> {
    val range = if (clef == "bass") 40..60 else 60..81
    return range.filter { midi -> midi % 12 in listOf(0, 2, 4, 5, 7, 9, 11) }
}

private fun randomNaturalMidi(clef: String): Int {
    val naturals = naturalMidis(clef)
    return naturals[Random.nextInt(naturals.size)]
}
