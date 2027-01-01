@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.qanunnative.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.qanunnative.app.audio.PitchFrame
import com.qanunnative.app.audio.TonePlayer
import com.qanunnative.app.audio.TunerEngine
import com.qanunnative.app.data.Extras
import com.qanunnative.app.data.QanunPrefs
import com.qanunnative.app.data.Theory
import com.qanunnative.app.i18n.AppLang
import com.qanunnative.app.i18n.ltr
import com.qanunnative.app.i18n.tr
import com.qanunnative.app.ui.components.ExpressiveCard
import com.qanunnative.app.ui.components.FilledPill
import com.qanunnative.app.ui.components.FilterPill
import com.qanunnative.app.ui.components.InfoCard
import com.qanunnative.app.ui.components.Ornament
import com.qanunnative.app.ui.components.PageHeader
import com.qanunnative.app.ui.components.PillIconButton
import com.qanunnative.app.ui.components.SectionHeading
import com.qanunnative.app.ui.components.TagPill
import com.qanunnative.app.ui.components.TonalPill
import com.qanunnative.app.ui.theme.QType
import com.qanunnative.app.ui.theme.Symbol
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
fun TunerScreen(
    prefs: QanunPrefs,
    tones: TonePlayer,
    stopSignal: Int,
    onMessage: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    var reading by remember { mutableStateOf(Theory.TunerReading()) }
    var inputLevel by remember { mutableFloatStateOf(0f) }
    var history by remember { mutableStateOf<List<Float>>(emptyList()) }
    var listening by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    var audioError by remember { mutableStateOf<String?>(null) }
    var invalidFrames by remember { mutableIntStateOf(0) }
    var candidateMidi by remember { mutableIntStateOf(-1) }
    var candidateFrames by remember { mutableIntStateOf(0) }
    val recentFrequencies = remember { ArrayDeque<Double>() }
    val micOpenError = tr(
        "Microphone could not be opened. Another app may be using it.",
        "تعذّر فتح الميكروفون. ربما يستخدمه تطبيق آخر."
    )
    val micStoppedError = tr(
        "Microphone stopped. It will retry when you return.",
        "توقّف الميكروفون. ستُعاد المحاولة عند العودة."
    )

    fun processFrame(frame: PitchFrame) {
        inputLevel = frame.level.toFloat()
        val usable = frame.frequency > 0.0 && frame.clarity >= 0.38 && frame.level >= 0.0022
        if (!usable) {
            invalidFrames++
            if (invalidFrames >= 10 && reading.valid) {
                reading = Theory.TunerReading()
                candidateMidi = -1
                candidateFrames = 0
                recentFrequencies.clear()
            }
            return
        }
        invalidFrames = 0
        recentFrequencies.addLast(frame.frequency)
        while (recentFrequencies.size > 5) recentFrequencies.removeFirst()
        val sorted = recentFrequencies.sorted()
        val median = sorted[sorted.size / 2]
        val candidate = Theory.tunerReading(median, prefs.a4.toDouble(), prefs.notation)

        if (!reading.valid) {
            if (candidateMidi != candidate.midi) {
                candidateMidi = candidate.midi
                candidateFrames = 1
            } else {
                candidateFrames++
            }
            if (candidateFrames < 2) return
        }

        if (reading.valid && reading.midi != candidate.midi) {
            if (candidateMidi == candidate.midi) {
                candidateFrames++
            } else {
                candidateMidi = candidate.midi
                candidateFrames = 1
            }
            if (candidateFrames < 3) {
                // Hold the old note through a plucked attack or a transient.
                val target = Theory.frequencyForMidi(reading.midi.toDouble(), prefs.a4.toDouble())
                val deviation = Theory.centsOff(median, target)
                if (abs(deviation) <= 60.0) {
                    val smoothed = reading.cents * 0.7 + deviation * 0.3
                    val smoothedFreq = target * 2.0.pow(smoothed / 1200.0)
                    reading = reading.copy(freq = smoothedFreq, cents = smoothed, target = target)
                }
                return
            }
        } else {
            candidateMidi = candidate.midi
            candidateFrames = 0
        }

        val previousMidi = if (reading.valid) reading.midi else -1
        val smoothedCents = if (previousMidi == candidate.midi) {
            reading.cents * 0.62 + candidate.cents * 0.38
        } else {
            candidate.cents
        }
        val target = Theory.frequencyForMidi(candidate.midi.toDouble(), prefs.a4.toDouble())
        val smoothedFreq = target * 2.0.pow(smoothedCents / 1200.0)
        reading = candidate.copy(freq = smoothedFreq, cents = smoothedCents, target = target)
        history = (history + smoothedCents.toFloat()).takeLast(120)
    }

    val engine = remember { TunerEngine { frame -> processFrame(frame) } }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            denied = false
            if (engine.start()) {
                listening = true
                audioError = null
            } else {
                audioError = micOpenError
            }
        } else {
            denied = true
        }
    }

    fun begin() {
        val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (!allowed) {
            permission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        if (engine.start()) {
            listening = true
            audioError = null
            denied = false
            history = emptyList()
            reading = Theory.TunerReading()
            invalidFrames = 0
            candidateMidi = -1
            candidateFrames = 0
            recentFrequencies.clear()
        } else {
            audioError = micOpenError
        }
    }

    DisposableEffect(Unit) {
        onDispose { engine.stop() }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    engine.stop()
                    listening = false
                    inputLevel = 0f
                }
                Lifecycle.Event.ON_START -> {
                    val allowed = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (allowed && !engine.isRunning) begin()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) { begin() }
    LaunchedEffect(Unit) {
        while (true) {
            delay(750)
            if (listening && !engine.isRunning) {
                if (engine.start()) {
                    audioError = null
                } else {
                    listening = false
                    audioError = micStoppedError
                }
            }
        }
    }
    val instrument = prefs.instrument

    var droneOn by remember { mutableStateOf(false) }
    var droneRootPc by remember { mutableFloatStateOf(0f) }
    var droneFifth by remember { mutableStateOf(true) }
    var wizardActive by remember { mutableStateOf(false) }
    var wizardIndex by remember { mutableIntStateOf(0) }
    var wizardDone by remember { mutableStateOf(setOf<Int>()) }
    var wizardMaqamId by remember { mutableStateOf<String?>(null) }
    val wizardMaqam = wizardMaqamId?.let { Theory.scaleById(it) }
    val wizardTargets = remember(
        instrument, prefs.oudTuning, prefs.guitarTuning, prefs.guitarCapo, prefs.notation,
        AppLang.code, wizardMaqamId,
    ) {
        if (instrument == Theory.Instrument.QANUN) {
            val states = wizardMaqam?.let { Theory.leverStatesFor(it) }
            Theory.qanunStrings.map { c ->
                val alter = states?.get(c.letter.uppercase()) ?: 0.0
                val midi = c.midi + alter
                (Theory.noteLabel(c.letter, alter, prefs.notation) + c.octave) to midi
            }
        } else {
            Extras.openStrings(prefs).map { Theory.midiLabel(it.midi, prefs.notation) to it.midi.toDouble() }
        }
    }
    val safeWizardIndex = wizardIndex.coerceIn(0, (wizardTargets.size - 1).coerceAtLeast(0))
    val currentTarget = wizardTargets.getOrNull(safeWizardIndex)
    val wizardTunedNow = wizardActive && currentTarget != null && reading.valid &&
        abs(Theory.centsOff(reading.freq, Theory.frequencyForMidi(currentTarget.second, prefs.a4.toDouble()))) <= 6.0
    LaunchedEffect(wizardActive, safeWizardIndex, wizardTunedNow, wizardTargets.size) {
        if (wizardActive && wizardTunedNow) {
            delay(280)
            wizardDone = wizardDone + safeWizardIndex
        }
    }
    LaunchedEffect(instrument, prefs.oudTuning, prefs.guitarTuning, prefs.guitarCapo) {
        wizardActive = false
        wizardIndex = 0
        wizardDone = emptySet()
        wizardMaqamId = null
    }
    LaunchedEffect(wizardMaqamId) {
        wizardIndex = 0
        wizardDone = emptySet()
    }
    LaunchedEffect(droneOn, droneRootPc, droneFifth, prefs.droneLevel) {
        if (droneOn) tones.startDrone(48.0 + droneRootPc.toDouble(), droneFifth, prefs.droneLevel)
        else tones.stopDrone()
    }
    DisposableEffect(Unit) { onDispose { tones.stopDrone() } }


    LaunchedEffect(stopSignal) {
        if (stopSignal > 0) {
            tones.stopAll()
            droneOn = false
            wizardActive = false
        }
    }

    val centered = reading.valid && abs(reading.cents) <= 4.5
    val cardColor by animateColorAsState(
        targetValue = if (centered) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = tween(420),
        label = "tuner card",
    )
    val cardContent by animateColorAsState(
        targetValue = if (centered) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(420),
        label = "tuner card content",
    )
    val smoothCents by animateFloatAsState(
        targetValue = if (reading.valid) reading.cents.toFloat() else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 220f),
        label = "cents needle",
    )
    val noteScale by animateFloatAsState(
        targetValue = if (centered) 1.045f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 260f),
        label = "note pulse",
    )
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            PageHeader(
                title = tr("Tuner", "الدوزان"),
                actions = {
                    PillIconButton(
                        icon = "settings",
                        contentDescription = tr("Settings", "الإعدادات"),
                        onClick = onOpenSettings,
                    )
                },
            )
        }

        item {
            ExpressiveCard(
                color = cardColor,
                contentColor = cardContent,
                radius = 32.dp,
            ) {
                Ornament(
                    shape = MaterialShapes.Cookie12Sided,
                    size = 300.dp,
                    color = cardContent,
                    alignment = Alignment.TopEnd,
                    x = 90.dp,
                    y = (-110).dp,
                    alpha = 0.06f,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .background(
                                    if (listening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    CircleShape,
                                ),
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = when {
                                listening -> tr("AUTO-LISTENING", "استماع تلقائي")
                                denied -> tr("MICROPHONE OFF", "الميكروفون متوقف")
                                else -> tr("STARTING", "جارٍ البدء")
                            },
                            style = QType.caption,
                            color = cardContent.copy(alpha = 0.78f),
                        )
                    }
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(top = 2.dp)) {
                        TunerHalo(
                            active = listening,
                            centered = centered,
                            modifier = Modifier.size(210.dp),
                        )
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                modifier = Modifier.scale(noteScale),
                            ) {
                                Text(
                                    text = if (reading.valid) reading.label else "—",
                                    style = QType.digits(if (reading.valid && reading.label.length > 3) 50.sp else 76.sp),
                                    color = cardContent,
                                )
                                if (reading.valid) {
                                    Text(
                                        text = reading.octave.toString(),
                                        style = MaterialTheme.typography.titleLarge,
                                        modifier = Modifier.padding(bottom = 14.dp, start = 3.dp),
                                        color = cardContent.copy(alpha = 0.7f),
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = if (reading.valid) {
                            tr(
                                "%s  ·  target %s",
                                "%s  ·  الهدف %s",
                                Theory.formatHz(reading.freq),
                                Theory.formatHz(reading.target),
                            )
                        } else if (listening) {
                            tr(
                                "Play or sing a steady note — the mic is already live",
                                "اعزف أو غنِّ نغمة ثابتة — الميكروفون جاهز"
                            )
                        } else {
                            tr("Preparing the microphone…", "جارٍ تجهيز الميكروفون…")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = cardContent.copy(alpha = 0.8f),
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            tr("SIGNAL", "الإشارة"),
                            style = QType.caption,
                            color = cardContent.copy(alpha = 0.7f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .background(cardContent.copy(alpha = 0.14f), CircleShape),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(inputLevel.coerceIn(0f, 1f))
                                    .height(6.dp)
                                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${(inputLevel * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    CentsGauge(cents = smoothCents.toDouble(), listening = listening)
                    Text(
                        text = if (reading.valid) Theory.formatCents(reading.cents) else "—",
                        style = QType.title(20.sp),
                        color = if (centered) MaterialTheme.colorScheme.primary else cardContent,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (listening) tr("Mic live · no start needed", "الميكروفون يعمل · لا حاجة للبدء")
                            else tr("Mic waiting for permission", "الميكروفون بانتظار الإذن"),
                            style = MaterialTheme.typography.labelMedium,
                            color = cardContent.copy(alpha = 0.78f),
                            modifier = Modifier.weight(1f),
                        )
                        TonalPill(
                            text = "A${prefs.a4.roundToInt()}",
                            onClick = {
                                val referenceMidi = 69.0 + 12.0 * (kotlin.math.ln(prefs.a4 / 440.0) / kotlin.math.ln(2.0))
                                tones.playTone(referenceMidi, 1400, 0.28f)
                                onMessage(tr("Reference A%s", "مرجع A%s", prefs.a4.roundToInt().toString()))
                            },
                            icon = "volume_up",
                            container = if (centered) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.primaryContainer,
                            content = if (centered) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    if (denied) {
                        TonalPill(
                            text = tr("Allow microphone", "السماح بالميكروفون"),
                            onClick = { begin() },
                            icon = "mic",
                            container = MaterialTheme.colorScheme.primary,
                            content = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                    audioError?.let {
                        Text(
                            it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        if (!listening) {
                            TonalPill(
                                text = tr("Retry microphone", "إعادة محاولة الميكروفون"),
                                onClick = { begin() },
                                container = MaterialTheme.colorScheme.surfaceContainerHighest,
                                content = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                }
            }
        }

        // Open strings for the selected instrument (Qanun / Oud test / Guitar test)
        item {
            InfoCard {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            SectionHeading(
                                title = tr(
                                    "Open strings · %s",
                                    "الأوتار المفتوحة · %s",
                                    instrument.displayName()
                                ),
                                subtitle = when (instrument) {
                                    Theory.Instrument.QANUN -> tr(
                                        "26 courses · tap a course to hear its reference pitch",
                                        "26 مجموعة · اضغط على مجموعة لسماع طبقتها المرجعية"
                                    )
                                    Theory.Instrument.OUD -> Extras.tuning(Extras.oudTunings, prefs.oudTuning).displayName() +
                                        " · " + tr("tap a string to hear it", "اضغط على وتر لسماعه")
                                    Theory.Instrument.GUITAR -> Extras.tuning(Extras.guitarTunings, prefs.guitarTuning).displayName() +
                                        (if (prefs.guitarCapo > 0) " · " + tr("Capo", "كابو") + " " + prefs.guitarCapo else "") +
                                        " · " + tr("tap a string to hear it", "اضغط على وتر لسماعه")
                                },
                            )
                        }
                        if (instrument.isTest) {
                            TagPill(
                                text = tr("Test", "تجريبي"),
                                container = MaterialTheme.colorScheme.tertiaryContainer,
                                content = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Extras.openStrings(prefs).forEach { string ->
                            val label = Theory.midiLabel(string.midi, prefs.notation)
                            TonalPill(
                                text = label,
                                onClick = {
                                    tones.playTone(string.midi.toDouble(), 1200, 0.28f)
                                    onMessage(
                                        "$label · ${Theory.formatHz(Theory.frequencyForMidi(string.midi.toDouble(), prefs.a4.toDouble()))}"
                                    )
                                },
                                container = MaterialTheme.colorScheme.surfaceContainerHigh,
                                content = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        // Tuning wizard: walk through every open string / course
        item {
            InfoCard {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            SectionHeading(
                                title = tr("Tuning wizard", "معالج الدوزان"),
                                subtitle = tr(
                                    "Step through each string and tune it in turn",
                                    "تنقّل بين الأوتار ودوّز كل وتر على حدة",
                                ),
                            )
                        }
                        TagPill(
                            text = "${wizardDone.size}/${wizardTargets.size}",
                            container = MaterialTheme.colorScheme.tertiaryContainer,
                            content = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                    if (instrument == Theory.Instrument.QANUN) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterPill(
                                label = tr("Chromatic", "كروماتيك"),
                                selected = wizardMaqamId == null,
                                onClick = { wizardMaqamId = null },
                            )
                            Theory.maqams.forEach { m ->
                                FilterPill(
                                    label = m.displayName(),
                                    selected = wizardMaqamId == m.id,
                                    onClick = { wizardMaqamId = m.id },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (!wizardActive) {
                        FilledPill(
                            text = tr("Start tuning", "ابدأ الدوزان"),
                            onClick = {
                                wizardIndex = 0
                                wizardDone = emptySet()
                                wizardActive = true
                            },
                            icon = "tune",
                        )
                    } else if (currentTarget != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = tr(
                                        "String %d of %d",
                                        "الوتر %d من %d",
                                        safeWizardIndex + 1, wizardTargets.size,
                                    ),
                                    style = QType.caption,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = currentTarget.first,
                                    style = QType.xwide(34.sp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = tr(
                                        "Target %s",
                                        "الهدف %s",
                                        Theory.formatHz(Theory.frequencyForMidi(currentTarget.second, prefs.a4.toDouble())),
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TagPill(
                                text = if (wizardTunedNow || safeWizardIndex in wizardDone) {
                                    tr("In tune", "مضبوط")
                                } else tr("Listening…", "جارٍ الاستماع…"),
                                container = if (wizardTunedNow || safeWizardIndex in wizardDone) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else MaterialTheme.colorScheme.surfaceContainerHigh,
                                content = if (wizardTunedNow || safeWizardIndex in wizardDone) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TonalPill(
                                text = tr("Back", "السابق"),
                                onClick = {
                                    if (safeWizardIndex > 0) wizardIndex = safeWizardIndex - 1
                                },
                                container = MaterialTheme.colorScheme.surfaceContainerHigh,
                                content = MaterialTheme.colorScheme.onSurface,
                            )
                            TonalPill(
                                text = tr("Hear", "استمع"),
                                onClick = {
                                    tones.playTone(currentTarget.second, 1200, 0.28f)
                                    onMessage(
                                        "${
                                            currentTarget.first
                                        } · ${Theory.formatHz(Theory.frequencyForMidi(currentTarget.second, prefs.a4.toDouble()))}"
                                    )
                                },
                                icon = "volume_up",
                                container = MaterialTheme.colorScheme.surfaceContainerHigh,
                                content = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.weight(1f))
                            FilledPill(
                                text = if (safeWizardIndex >= wizardTargets.lastIndex) {
                                    tr("Finish", "إنهاء")
                                } else tr("Next", "التالي"),
                                onClick = {
                                    if (safeWizardIndex >= wizardTargets.lastIndex) {
                                        wizardActive = false
                                    } else {
                                        wizardIndex = safeWizardIndex + 1
                                    }
                                },
                                icon = "arrow_forward",
                            )
                        }
                    }
                }
            }
        }

        // Drone: sustained root + fifth reference tone
        item {
            InfoCard {
                Column {
                    SectionHeading(
                        title = tr("Drone", "الدرون"),
                        subtitle = tr(
                            "Sustained root and fifth to practise against",
                            "قرار وخامسة مستمران للتدريب عليهما",
                        ),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Extras.rootOptions.forEach { root ->
                            val label = Extras.rootName(root, prefs.notation)
                            FilterPill(
                                label = label,
                                selected = abs(droneRootPc - root.toFloat()) < 0.01f,
                                onClick = { droneRootPc = root.toFloat() },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledPill(
                            text = if (droneOn) tr("Stop drone", "أوقف الدرون") else tr("Start drone", "شغّل الدرون"),
                            onClick = { droneOn = !droneOn },
                            icon = if (droneOn) "stop" else "play_arrow",
                        )
                        FilterPill(
                            label = if (droneFifth) tr("Root + fifth", "قرار + خامسة") else tr("Root only", "قرار فقط"),
                            selected = droneFifth,
                            onClick = { droneFifth = !droneFifth },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        tr(
                            "Drone volume · %d%%",
                            "مستوى الدرون · %d%%",
                            (prefs.droneLevel * 100).roundToInt(),
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = prefs.droneLevel,
                        onValueChange = { prefs.updateDroneLevel(it) },
                        valueRange = 0f..1f,
                    )
                }
            }
        }

        item {
            InfoCard {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            tr("Cents graph", "مخطط السنتات"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            if (reading.valid) Theory.formatCents(reading.cents) else "—",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        tr("A stable rolling trace while you tune", "أثر متدرّج ثابت أثناء الدوزان"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    CentsGraph(history)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(ltr("-50¢"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(tr("in tune", "مضبوط"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(ltr("+50¢"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item {
            InfoCard {
                Column {
                    SectionHeading(
                        title = tr("Notation", "التدوين"),
                        subtitle = tr(
                            "Choose how note names appear across Qanun",
                            "اختر طريقة عرض أسماء النغمات في كل التطبيق",
                        ),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            Triple("letters", "C D E", tr("Letters", "حروف")),
                            Triple("solfege", "Do Ré Mi", tr("Solfege", "صولفيج")),
                            Triple("both", "C · Do", tr("Both", "معاً")),
                        ).forEach { (value, example, label) ->
                            FilterPill(
                                label = "$label  $example",
                                selected = prefs.notation == value,
                                onClick = { prefs.updateNotation(value) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        tr(
                            "A4 reference: %s   ·   input level %s",
                            "مرجع A4: %s   ·   مستوى الدخل %s",
                            ltr("${prefs.a4.roundToInt()} Hz"),
                            ltr("${(inputLevel * 100).roundToInt()}%"),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun TunerHalo(active: Boolean, centered: Boolean, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val ring = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val transition = rememberInfiniteTransition(label = "tuner halo")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing)),
        label = "halo angle",
    )
    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f
        drawCircle(ring, radius = radius, style = Stroke(1.dp.toPx()))
        drawCircle(ring.copy(alpha = 0.55f), radius = radius * 0.80f, style = Stroke(1.dp.toPx()))
        for (i in 0 until 24) {
            val a = Math.toRadians((i * 15.0) - 90.0)
            val inner = radius * 0.91f
            val outer = radius * if (i % 6 == 0) 0.98f else 0.95f
            drawLine(
                color = if (centered) primary.copy(alpha = 0.7f) else ring,
                start = Offset(
                    center.x + kotlin.math.cos(a).toFloat() * inner,
                    center.y + kotlin.math.sin(a).toFloat() * inner,
                ),
                end = Offset(
                    center.x + kotlin.math.cos(a).toFloat() * outer,
                    center.y + kotlin.math.sin(a).toFloat() * outer,
                ),
                strokeWidth = 1.dp.toPx(),
            )
        }
        if (active) {
            rotate(angle) {
                drawArc(
                    color = if (centered) primary else tertiary,
                    startAngle = -82f,
                    sweepAngle = 70f,
                    useCenter = false,
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
        if (centered) {
            drawCircle(primary.copy(alpha = 0.09f), radius = radius * 0.70f)
        }
    }
}

@Composable
private fun CentsGauge(cents: Double, listening: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val tick = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    Canvas(modifier = Modifier.fillMaxWidth().height(74.dp)) {
        val w = size.width
        val h = size.height
        val center = w / 2
        val y = h * 0.56f
        val half = w * 0.40f
        drawLine(track, Offset(center - half, y), Offset(center + half, y), 5.dp.toPx(), StrokeCap.Round)
        drawLine(primary.copy(alpha = 0.65f), Offset(center, y - 13.dp.toPx()), Offset(center, y + 13.dp.toPx()), 1.5.dp.toPx())
        for (i in -5..5) {
            val x = center + half * (i / 5f)
            val tall = i == 0
            drawLine(
                if (tall) primary else tick,
                Offset(x, y - if (tall) 10.dp.toPx() else 5.dp.toPx()),
                Offset(x, y + if (tall) 10.dp.toPx() else 5.dp.toPx()),
                if (tall) 2.dp.toPx() else 1.dp.toPx(),
            )
        }
        val clamped = cents.coerceIn(-50.0, 50.0)
        val x = center + half * (clamped / 50.0).toFloat()
        if (listening) {
            drawLine(
                color = if (abs(cents) <= 4.5) primary else tertiary,
                start = Offset(x, y - 19.dp.toPx()),
                end = Offset(x, y + 19.dp.toPx()),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun CentsGraph(history: List<Float>) {
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    Canvas(modifier = Modifier.fillMaxWidth().height(116.dp)) {
        val mid = size.height / 2
        drawLine(grid, Offset(0f, mid), Offset(size.width, mid), 1.dp.toPx())
        drawLine(grid.copy(alpha = 0.4f), Offset(0f, size.height * 0.18f), Offset(size.width, size.height * 0.18f), 1.dp.toPx())
        drawLine(grid.copy(alpha = 0.4f), Offset(0f, size.height * 0.82f), Offset(size.width, size.height * 0.82f), 1.dp.toPx())
        if (history.size < 2) return@Canvas
        val step = size.width / (history.size - 1).coerceAtLeast(1)
        val path = Path()
        history.forEachIndexed { i, value ->
            val y = mid + (value.coerceIn(-50f, 50f) / 50f) * (size.height * 0.42f)
            val x = i * step
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, line, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
        val last = history.last()
        val lastY = mid + (last.coerceIn(-50f, 50f) / 50f) * (size.height * 0.42f)
        drawCircle(line, 4.dp.toPx(), Offset(size.width, lastY))
    }
}
