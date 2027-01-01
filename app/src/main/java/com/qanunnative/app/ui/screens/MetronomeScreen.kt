@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.qanunnative.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.os.SystemClock
import com.qanunnative.app.audio.MetronomeConfig
import com.qanunnative.app.data.Extras
import com.qanunnative.app.audio.MetronomeEngine
import com.qanunnative.app.i18n.ltr
import com.qanunnative.app.i18n.tr
import com.qanunnative.app.ui.components.ExpressiveCard
import com.qanunnative.app.ui.components.FilterPill
import com.qanunnative.app.ui.components.InfoCard
import com.qanunnative.app.ui.components.Ornament
import com.qanunnative.app.ui.components.PageHeader
import com.qanunnative.app.ui.components.PillIconButton
import com.qanunnative.app.ui.components.SectionHeading
import com.qanunnative.app.ui.components.TonalPill
import com.qanunnative.app.ui.theme.QType
import com.qanunnative.app.ui.theme.Symbol
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun MetronomeScreen(
    metronome: MetronomeEngine,
    stopSignal: Int,
    onMessage: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val engineState by metronome.state.collectAsState()
    var bpm by remember { mutableIntStateOf(92) }
    var beatsPerBar by remember { mutableIntStateOf(4) }
    var subdivision by remember { mutableIntStateOf(1) }
    var accentFirst by remember { mutableStateOf(true) }
    var subdivisionEnabled by remember { mutableStateOf(false) }
    var countIn by remember { mutableStateOf(false) }
    var tapTimes by remember { mutableStateOf<List<Long>>(emptyList()) }
    var iqaId by remember { mutableStateOf<String?>(null) }
    val iqa = iqaId?.let { id -> Extras.iqaAt.firstOrNull { it.id == id } }
    var beatTimes by remember { mutableStateOf<List<Long>>(emptyList()) }
    var rhythmTaps by remember { mutableStateOf<List<Long>>(emptyList()) }

    val config = MetronomeConfig(
        bpm = bpm,
        beatsPerBar = beatsPerBar,
        subdivision = subdivision,
        accentFirst = accentFirst,
        subdivisionEnabled = subdivisionEnabled,
        countIn = countIn,
        pattern = iqa?.pattern,
    )

    LaunchedEffect(engineState.playing, config) {
        if (engineState.playing) metronome.update(config)
    }
    LaunchedEffect(iqaId) {
        if (engineState.playing) {
            metronome.stop()
            metronome.start(config)
        }
    }
    LaunchedEffect(engineState.playing, engineState.beatIndex, engineState.barCount) {
        if (engineState.playing && engineState.beatIndex >= 0 && engineState.countInRemaining == 0) {
            beatTimes = (beatTimes + SystemClock.elapsedRealtime()).takeLast(16)
        }
        if (!engineState.playing) {
            beatTimes = emptyList()
        }
    }
    LaunchedEffect(stopSignal) {
        if (stopSignal > 0) metronome.stop()
    }
    DisposableEffect(Unit) {
        onDispose { metronome.stop() }
    }

    val pulse = rememberInfiniteTransition(label = "metronome pulse")
    val pulseScale by pulse.animateFloat(
        initialValue = 0.98f,
        targetValue = 1.035f,
        animationSpec = infiniteRepeatable(tween(520), repeatMode = RepeatMode.Reverse),
        label = "pulse scale",
    )
    val buttonScale by animateFloatAsState(
        targetValue = if (engineState.playing && engineState.beatIndex >= 0) 1.055f else 1f,
        animationSpec = spring(dampingRatio = 0.42f, stiffness = 360f),
        label = "button scale",
    )
    val animatedBpm by animateFloatAsState(
        targetValue = bpm.toFloat(),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
        label = "bpm number",
    )
    val cardColor by animateColorAsState(
        targetValue = if (engineState.playing) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = tween(380),
        label = "metronome card",
    )
    val cardContent by animateColorAsState(
        targetValue = if (engineState.playing) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(380),
        label = "metronome card content",
    )

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            PageHeader(
                title = tr("Metronome", "الإيقاع"),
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
                    shape = MaterialShapes.Cookie6Sided,
                    size = 240.dp,
                    color = cardContent,
                    alignment = Alignment.TopEnd,
                    x = 80.dp,
                    y = (-100).dp,
                    alpha = 0.06f,
                )
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        tr("TEMPO", "السرعة"),
                        style = QType.caption,
                        color = cardContent.copy(alpha = 0.75f),
                    )
                    Text(
                        "${animatedBpm.roundToInt()}",
                        style = QType.digits(92.sp),
                        color = cardContent,
                    )
                    Text(
                        tr("beats per minute", "نبضة في الدقيقة"),
                        style = MaterialTheme.typography.bodySmall,
                        color = cardContent.copy(alpha = 0.75f),
                    )
                    MetronomePendulum(
                        playing = engineState.playing,
                        beatIndex = engineState.beatIndex,
                        countIn = engineState.countInRemaining > 0,
                        color = cardContent,
                        modifier = Modifier.fillMaxWidth().height(62.dp).padding(top = 2.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    BeatRow(
                        beats = (iqa?.pattern?.size ?: beatsPerBar).coerceAtLeast(1),
                        current = engineState.beatIndex,
                        playing = engineState.playing,
                        countIn = engineState.countInRemaining,
                    )
                    Spacer(Modifier.height(16.dp))
                    Box(contentAlignment = Alignment.Center) {
                        if (engineState.playing) {
                            Box(
                                Modifier
                                    .size(108.dp)
                                    .scale(pulseScale)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f), CircleShape),
                            )
                        }
                        Surface(
                            onClick = {
                                if (engineState.playing) {
                                    metronome.stop()
                                } else {
                                    metronome.start(config)
                                    onMessage(tr("Metronome started at %d BPM", "بدأ الإيقاع على %d نبضة/دقيقة", bpm))
                                }
                            },
                            shape = CircleShape,
                            color = if (engineState.playing) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.primaryContainer,
                            contentColor = if (engineState.playing) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onPrimaryContainer,
                            tonalElevation = 2.dp,
                            shadowElevation = 4.dp,
                            modifier = Modifier.size(84.dp).scale(buttonScale),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Symbol(
                                    if (engineState.playing) "pause" else "play_arrow",
                                    size = 38.dp,
                                    color = if (engineState.playing) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onPrimaryContainer,
                                    filled = true,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = when {
                            engineState.countInRemaining > 0 -> tr(
                                "Count-in · %d", "عدّ الدخول · %d", engineState.countInRemaining
                            )
                            engineState.playing -> if (iqa != null) tr(
                                "Bar %s · %s", "المازورة %s · %s",
                                ltr((engineState.barCount + 1).toString()), iqa.displayName()
                            ) else tr(
                                "Bar %s · %s", "المازورة %s · %s",
                                ltr((engineState.barCount + 1).toString()), ltr("$beatsPerBar/4")
                            )
                            else -> tr("Tap play, or set a tempo below", "اضغط تشغيل أو اختر سرعة أدناه")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cardContent.copy(alpha = 0.78f),
                    )
                }
            }
        }

        item {
            InfoCard {
                Column {
                    SectionHeading(
                        title = tr("Iqaʿat", "الإيقاعات"),
                        subtitle = tr(
                            "Arabic rhythmic cycles · dum / tak patterns",
                            "دورات إيقاعية عربية · أنماط دُم / تَك",
                        ),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterPill(
                            label = tr("Click", "نقر"),
                            selected = iqaId == null,
                            onClick = { iqaId = null },
                        )
                        Extras.iqaAt.forEach { def ->
                            FilterPill(
                                label = def.displayName(),
                                selected = iqaId == def.id,
                                onClick = { iqaId = def.id },
                            )
                        }
                    }
                    if (iqa != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = iqa.patternText(),
                            style = QType.title(19.sp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            tr(
                                "D = dum (low) · T = tak (high) · · = rest — one step per beat at the chosen tempo",
                                "دُم = نغمة غليظة · تَك = نغمة حادة · · = سكوت — خطوة لكل نبضة بالسرعة المختارة",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            InfoCard {
                Column {
                    SectionHeading(
                        title = tr("Tempo", "السرعة"),
                        subtitle = tr("Drag, step, or tap the beat", "اسحب أو درّج أو انقر النبضة"),
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StepButton("remove") { bpm = (bpm - 1).coerceAtLeast(30) }
                        StepButton("add") { bpm = (bpm + 1).coerceAtMost(260) }
                        TonalPill(
                            text = tr("Tap", "انقر"),
                            onClick = {
                                val now = System.currentTimeMillis()
                                val recent = (tapTimes.filter { now - it < 2200 } + now).takeLast(5)
                                tapTimes = recent
                                if (recent.size >= 2) {
                                    val intervals = recent.zipWithNext { a, b -> b - a }
                                    val avg = intervals.average()
                                    if (avg > 180) bpm = (60_000.0 / avg).toInt().coerceIn(30, 260)
                                }
                            },
                            icon = "radio_button_unchecked",
                            container = MaterialTheme.colorScheme.secondaryContainer,
                            content = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Slider(
                        value = bpm.toFloat(),
                        onValueChange = { bpm = it.toInt() },
                        valueRange = 30f..260f,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(60, 76, 92, 120, 144).forEach { value ->
                            FilterPill(
                                label = "$value",
                                selected = bpm == value,
                                onClick = { bpm = value },
                            )
                        }
                    }
                    if (iqa == null) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            tr("Time signature", "الميزان"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(2, 3, 4, 6).forEach { beats ->
                                FilterPill(
                                    label = if (beats == 6) "6/8" else "$beats/4",
                                    selected = beatsPerBar == beats,
                                    onClick = { beatsPerBar = beats },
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
                    SectionHeading(
                        title = tr("Click tracks", "مسارات النقر"),
                        subtitle = tr(
                            "A pulse track and an optional subdivision track",
                            "مسار نبض ومسار تقسيمات اختياري",
                        ),
                    )
                    Spacer(Modifier.height(12.dp))
                    TrackRow(
                        icon = "music_note",
                        title = tr("Pulse", "النبض"),
                        subtitle = if (accentFirst) tr("Accent on beat 1", "نبر على النبضة الأولى")
                        else tr("Even clicks", "نقرات متساوية"),
                        trailing = {
                            Switch(checked = accentFirst, onCheckedChange = { accentFirst = it })
                        },
                    )
                    Spacer(Modifier.height(12.dp))
                    TrackRow(
                        icon = "graphic_eq",
                        title = tr("Subdivision", "التقسيم"),
                        subtitle = tr("Extra clicks between beats", "نقرات إضافية بين النبضات"),
                        trailing = {
                            Switch(
                                checked = subdivisionEnabled,
                                onCheckedChange = {
                                    subdivisionEnabled = it
                                    if (it && subdivision == 1) subdivision = 2
                                    if (!it) subdivision = 1
                                },
                            )
                        },
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(1, 2, 3, 4).forEach { value ->
                            FilterPill(
                                label = if (value == 1) tr("Off", "إيقاف") else "$value×",
                                selected = subdivision == value,
                                onClick = {
                                    subdivision = value
                                    subdivisionEnabled = value > 1
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    TrackRow(
                        icon = "hourglass_empty",
                        title = tr("Count-in", "العدّ الدخولي"),
                        subtitle = tr("One bar before the first downbeat", "مازورة قبل أول ضربة"),
                        trailing = { Switch(checked = countIn, onCheckedChange = { countIn = it }) },
                    )
                }
            }
        }

        item {
            InfoCard {
                Column {
                    SectionHeading(
                        title = tr("Rhythm training", "تدريب الإيقاع"),
                        subtitle = tr(
                            "Start the metronome and tap the beat to measure your timing",
                            "شغّل الإيقاع وانقر على النبضة لقياس دقة توقيتك",
                        ),
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TonalPill(
                            text = tr("Tap the beat", "انقر على النبضة"),
                            onClick = {
                                if (engineState.playing && engineState.countInRemaining == 0) {
                                    val now = SystemClock.elapsedRealtime()
                                    val nearest = beatTimes.minByOrNull { abs(it - now) }
                                    if (nearest != null && abs(nearest - now) <= 220) {
                                        rhythmTaps = (rhythmTaps + abs(nearest - now)).takeLast(24)
                                    }
                                }
                            },
                            icon = "radio_button_unchecked",
                            container = if (engineState.playing) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            content = if (engineState.playing) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Column(Modifier.weight(1f)) {
                            val avg = if (rhythmTaps.isEmpty()) null else rhythmTaps.average()
                            Text(
                                if (avg == null) tr(
                                    "No taps yet",
                                    "لا نقرات بعد",
                                ) else tr(
                                    "%d taps · average ±%d ms · %d%% accuracy",
                                    "%d نقرة · المتوسط ±%d مللي ثانية · دقة %d%%",
                                    rhythmTaps.size, avg.roundToInt(),
                                    (100 - avg * 1.5).roundToInt().coerceIn(0, 100),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (rhythmTaps.isNotEmpty()) {
                                Text(
                                    tr("Best tap ±%d ms", "أفضل نقرة ±%d مللي ثانية", (rhythmTaps.minOrNull() ?: 0L).toInt()),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        if (rhythmTaps.isNotEmpty()) {
                            TonalPill(
                                text = tr("Reset", "إعادة"),
                                onClick = { rhythmTaps = emptyList() },
                                container = MaterialTheme.colorScheme.surfaceContainerHigh,
                                content = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        item {
            InfoCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Symbol("lightbulb", size = 22.dp, color = MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            tr("Practice tip", "نصيحة تدريب"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            tr(
                                "At 92 BPM, one beat lasts %s ms. Use the subdivision track to feel the inside of the beat.",
                                "على 92 نبضة/دقيقة، تستغرق النبضة %s مللي ثانية. استخدم مسار التقسيم لتشعر بما داخل النبضة.",
                                "%.0f".format(60_000.0 / 92),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BeatRow(beats: Int, current: Int, playing: Boolean, countIn: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until beats.coerceAtLeast(1)) {
            val active = playing && current == i && countIn == 0
            val dotScale by animateFloatAsState(
                targetValue = if (active) 1.45f else 1f,
                animationSpec = spring(dampingRatio = 0.38f, stiffness = 420f),
                label = "beat dot $i",
            )
            val dotColor by animateColorAsState(
                targetValue = if (active) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f),
                animationSpec = tween(160),
                label = "beat color $i",
            )
            Box(
                modifier = Modifier
                    .size(if (i == 0) 14.dp else 12.dp)
                    .scale(dotScale)
                    .background(dotColor, CircleShape),
            )
        }
    }
}

@Composable
private fun MetronomePendulum(
    playing: Boolean,
    beatIndex: Int,
    countIn: Boolean,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val target = when {
        !playing -> 0f
        countIn -> if (beatIndex % 2 == 0) -22f else 22f
        beatIndex < 0 -> 0f
        beatIndex % 2 == 0 -> -28f
        else -> 28f
    }
    val angle by animateFloatAsState(
        targetValue = target,
        animationSpec = spring(dampingRatio = 0.44f, stiffness = 190f),
        label = "pendulum angle",
    )
    val primary = MaterialTheme.colorScheme.primary
    val track = color.copy(alpha = 0.14f)
    val pivotDot = color.copy(alpha = 0.55f)
    Canvas(modifier = modifier) {
        val pivot = Offset(size.width / 2f, size.height * 0.13f)
        val length = size.height * 0.70f
        drawArc(
            color = track,
            startAngle = 55f,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = Offset(pivot.x - length * 0.62f, pivot.y - length * 0.20f),
            size = androidx.compose.ui.geometry.Size(length * 1.24f, length * 1.24f),
            style = Stroke(width = 1.2.dp.toPx()),
        )
        rotate(angle, pivot) {
            drawLine(
                color = primary,
                start = pivot,
                end = Offset(pivot.x, pivot.y + length),
                strokeWidth = 2.6.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = primary.copy(alpha = 0.18f),
                radius = 11.dp.toPx(),
                center = Offset(pivot.x, pivot.y + length),
            )
            drawCircle(
                color = primary,
                radius = 5.5.dp.toPx(),
                center = Offset(pivot.x, pivot.y + length),
            )
        }
        drawCircle(pivotDot, radius = 3.dp.toPx(), center = pivot)
    }
}

@Composable
private fun StepButton(icon: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(48.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Symbol(icon, size = 22.dp, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun TrackRow(
    icon: String,
    title: String,
    subtitle: String,
    trailing: @Composable () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Symbol(icon, size = 20.dp, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}
