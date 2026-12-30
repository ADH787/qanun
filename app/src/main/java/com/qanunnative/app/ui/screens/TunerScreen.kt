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
import com.qanunnative.app.data.QanunPrefs
import com.qanunnative.app.data.Theory
import com.qanunnative.app.i18n.ltr
import com.qanunnative.app.i18n.tr
import com.qanunnative.app.ui.components.ExpressiveCard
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
    LaunchedEffect(stopSignal) {
        if (stopSignal > 0) tones.stop()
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
    val instrument = prefs.instrument

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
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
                            height = 42.dp,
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
                            height = 44.dp,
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
                                height = 42.dp,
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
                                        "Tap a course to hear its reference pitch",
                                        "اضغط على مجموعة لسماع طبقتها المرجعية"
                                    )
                                    Theory.Instrument.OUD -> tr(
                                        "C2 F2 A2 D3 G3 C4 · tap a string to hear it",
                                        "دو2 فا2 لا2 ري3 صول3 دو4 · اضغط على وتر لسماعه"
                                    )
                                    Theory.Instrument.GUITAR -> tr(
                                        "Standard E2 A2 D3 G3 B3 E4 · tap a string to hear it",
                                        "قياسي: مي2 لا2 ري3 صول3 سي3 مي4 · اضغط على وتر لسماعه"
                                    )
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
                        Theory.openStrings(instrument).forEach { string ->
                            TonalPill(
                                text = string.name,
                                onClick = {
                                    tones.playTone(string.midi.toDouble(), 1200, 0.28f)
                                    onMessage(
                                        "${string.name} · ${Theory.formatHz(Theory.frequencyForMidi(string.midi.toDouble(), prefs.a4.toDouble()))}"
                                    )
                                },
                                container = MaterialTheme.colorScheme.surfaceContainerHigh,
                                content = MaterialTheme.colorScheme.onSurface,
                                height = 40.dp,
                            )
                        }
                    }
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
