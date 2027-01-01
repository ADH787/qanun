@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.qanunnative.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.media.MediaPlayer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.verticalScroll
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.qanunnative.app.audio.MetronomeConfig
import com.qanunnative.app.audio.MetronomeEngine
import com.qanunnative.app.audio.RecorderEngine
import com.qanunnative.app.audio.RecordingItem
import com.qanunnative.app.i18n.AppLang
import com.qanunnative.app.i18n.ltr
import com.qanunnative.app.i18n.tr
import com.qanunnative.app.ui.components.EmptyPanel
import com.qanunnative.app.ui.components.ExpressiveCard
import com.qanunnative.app.ui.components.FilledPill
import com.qanunnative.app.ui.components.FilterPill
import com.qanunnative.app.ui.components.InfoCard
import com.qanunnative.app.ui.components.Ornament
import com.qanunnative.app.ui.components.PageHeader
import com.qanunnative.app.ui.components.PillIconButton
import com.qanunnative.app.ui.components.SearchField
import com.qanunnative.app.ui.components.SectionHeading
import com.qanunnative.app.ui.components.ShapeIcon
import com.qanunnative.app.ui.components.TonalPill
import com.qanunnative.app.ui.components.DurationText
import com.qanunnative.app.ui.components.Waveform
import com.qanunnative.app.ui.theme.QType
import com.qanunnative.app.ui.theme.Symbol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun TracksScreen(
    stopSignal: Int,
    onMessage: (String) -> Unit,
    showHeader: Boolean = true,
    onOpenSettings: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val recorder = remember { RecorderEngine(context) }
    val state by recorder.state.collectAsState()
    var recordings by remember { mutableStateOf<List<RecordingItem>>(emptyList()) }
    var denied by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<RecordingItem?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var playingId by remember { mutableStateOf<String?>(null) }
    val clickEngine = remember { MetronomeEngine(context) }
    var clickOn by remember { mutableStateOf(false) }
    var clickBpm by remember { mutableIntStateOf(92) }
    var manageItem by remember { mutableStateOf<RecordingItem?>(null) }
    val scope = rememberCoroutineScope()
    val refreshTakes: () -> Unit = {
        scope.launch { recordings = withContext(Dispatchers.IO) { recorder.refresh() } }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            denied = false
            recorder.start()
        } else {
            denied = true
        }
    }

    fun stopPlayback() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        playingId = null
    }

    fun startRecording() {
        val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (!allowed) {
            permission.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            stopPlayback()
            recorder.start()
            if (clickOn) {
                clickEngine.start(MetronomeConfig(bpm = clickBpm, beatsPerBar = 4, accentFirst = true))
            }
        }
    }

    fun play(item: RecordingItem) {
        val current = player
        if (current != null && playingId == item.file.absolutePath) {
            stopPlayback()
            return
        }
        stopPlayback()
        runCatching {
            val mp = MediaPlayer()
            mp.setDataSource(item.file.absolutePath)
            mp.prepare()
            mp.setOnCompletionListener {
                playingId = null
                it.release()
                player = null
            }
            mp.start()
            player = mp
            playingId = item.file.absolutePath
        }.onFailure {
            onMessage(tr("Could not play this take", "تعذّر تشغيل هذا التسجيل"))
        }
    }

    LaunchedEffect(Unit) {
        recordings = withContext(Dispatchers.IO) { recorder.refresh() }
    }
    LaunchedEffect(state.recording) {
        if (!state.recording) {
            delay(350)
            recordings = withContext(Dispatchers.IO) { recorder.refresh() }
        }
    }
    LaunchedEffect(stopSignal) {
        if (stopSignal > 0) {
            recorder.stop()
            clickEngine.stop()
            stopPlayback()
        }
    }
    LaunchedEffect(state.recording, clickOn, clickBpm) {
        if (state.recording && clickOn) {
            val cfg = MetronomeConfig(bpm = clickBpm, beatsPerBar = 4, accentFirst = true)
            if (clickEngine.state.value.playing) clickEngine.update(cfg) else clickEngine.start(cfg)
        } else {
            clickEngine.stop()
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            recorder.stop()
            recorder.release()
            clickEngine.stop()
            clickEngine.release()
            stopPlayback()
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                recorder.stop()
                clickEngine.stop()
                stopPlayback()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val pulse = rememberInfiniteTransition(label = "record pulse")
    val pulseScale by pulse.animateFloat(
        0.96f, 1.06f,
        animationSpec = infiniteRepeatable(tween(720), repeatMode = RepeatMode.Reverse),
        label = "record pulse scale",
    )
    val cs = MaterialTheme.colorScheme

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (showHeader) 6.dp else 4.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showHeader) {
            item {
                PageHeader(
                    title = tr("Tracks", "التسجيلات"),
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
            ExpressiveCard(
                color = if (state.recording) cs.errorContainer else cs.primaryContainer,
                contentColor = if (state.recording) cs.onErrorContainer else cs.onPrimaryContainer,
                radius = 32.dp,
            ) {
                Ornament(
                    shape = MaterialShapes.Cookie12Sided,
                    size = 280.dp,
                    color = if (state.recording) cs.onErrorContainer else cs.onPrimaryContainer,
                    alignment = Alignment.TopEnd,
                    x = 110.dp,
                    y = (-120).dp,
                    alpha = 0.07f,
                )
                Column(
                    modifier = Modifier.fillMaxWidth().padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val content = if (state.recording) cs.onErrorContainer else cs.onPrimaryContainer
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .background(
                                    if (state.recording) cs.error else cs.primary,
                                    CircleShape,
                                ),
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = when {
                                state.recording && state.paused -> tr("PAUSED", "متوقف مؤقتاً")
                                state.recording -> tr("RECORDING", "جارٍ التسجيل")
                                else -> tr("READY", "جاهز")
                            },
                            style = QType.caption,
                            color = content.copy(alpha = 0.8f),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        DurationText(state.elapsedMs),
                        style = QType.digits(62.sp),
                        color = content,
                    )
                    Text(
                        if (state.recording) tr("mono WAV · 44.1 kHz", "WAV أحادي · 44.1 ك.هرتز")
                        else tr("%d saved takes", "%d تسجيلات محفوظة", recordings.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = content.copy(alpha = 0.75f),
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (state.recording && !state.paused) {
                                Box(
                                    Modifier
                                        .size(86.dp)
                                        .scale(pulseScale)
                                        .background(cs.error.copy(alpha = 0.15f), CircleShape),
                                )
                            }
                            Surface(
                                onClick = {
                                    if (state.recording) {
                                        recorder.stop()
                                        clickEngine.stop()
                                        onMessage(tr("Take saved", "حُفظ التسجيل"))
                                    } else {
                                        startRecording()
                                    }
                                },
                                shape = CircleShape,
                                color = if (state.recording) cs.error else cs.primary,
                                modifier = Modifier.size(72.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (state.recording) {
                                        Box(
                                            Modifier
                                                .size(24.dp)
                                                .background(cs.onError, RoundedCornerShape(6.dp)),
                                        )
                                    } else {
                                        Symbol(
                                            "graphic_eq",
                                            size = 32.dp,
                                            color = cs.onPrimary,
                                            filled = true,
                                        )
                                    }
                                }
                            }
                        }
                        if (state.recording) {
                            Surface(
                                onClick = { recorder.togglePause() },
                                shape = CircleShape,
                                color = cs.surface.copy(alpha = 0.65f),
                                contentColor = cs.onSurface,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Symbol(
                                        if (state.paused) "play_arrow" else "pause",
                                        size = 24.dp,
                                        color = cs.onSurface,
                                        filled = true,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (state.recording) tr(
                            "Tap the center button to finish and save this take",
                            "اضغط الزر الأوسط لإنهاء هذا التسجيل وحفظه"
                        ) else tr(
                            "Tap the center button to start recording",
                            "اضغط الزر الأوسط لبدء التسجيل"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = content.copy(alpha = 0.75f),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    ) {
                        FilterPill(
                            label = tr("Metronome click", "نقر الإيقاع"),
                            selected = clickOn,
                            onClick = { clickOn = !clickOn },
                            icon = "timer",
                        )
                        if (clickOn) {
                            TonalPill(
                                text = "−",
                                onClick = { clickBpm = (clickBpm - 2).coerceAtLeast(40) },
                                container = cs.surface.copy(alpha = 0.65f),
                                content = cs.onSurface,
                                height = 42.dp,
                            )
                            Text(
                                ltr("$clickBpm BPM"),
                                style = MaterialTheme.typography.labelLarge,
                                color = content,
                            )
                            TonalPill(
                                text = "+",
                                onClick = { clickBpm = (clickBpm + 2).coerceAtMost(240) },
                                container = cs.surface.copy(alpha = 0.65f),
                                content = cs.onSurface,
                                height = 42.dp,
                            )
                        }
                    }
                    if (denied) {
                        Text(
                            tr("Microphone permission is needed to record.", "إذن الميكروفون مطلوب للتسجيل."),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.error,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    state.error?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.error,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }

        item {
            SectionHeading(
                title = tr("Your takes", "تسجيلاتك"),
                subtitle = tr(
                    "%d in the private studio", "%d في الاستوديو الخاص", recordings.size
                ),
            )
        }

        if (recordings.isEmpty()) {
            item {
                EmptyPanel(
                    icon = "graphic_eq",
                    title = tr("No takes yet", "لا توجد تسجيلات بعد"),
                    body = tr(
                        "Record a phrase from the qanun or your voice. Takes stay in this app and never leave the phone.",
                        "سجّل جملة من القانون أو من صوتك. تبقى التسجيلات في هذا التطبيق ولا تغادر الهاتف أبداً."
                    ),
                )
            }
        } else {
            items(recordings, key = { it.file.absolutePath }) { item ->
                ExpressiveCard(
                    color = cs.surfaceContainerLow,
                    contentColor = cs.onSurface,
                    radius = 28.dp,
                    modifier = Modifier.animateItem(),
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ShapeIcon(
                                icon = "music_note",
                                size = 42.dp,
                                iconSize = 21.dp,
                                containerColor = cs.secondaryContainer,
                                contentColor = cs.onSecondaryContainer,
                                shape = MaterialShapes.Cookie9Sided,
                            )
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    SimpleDateFormat("d MMM yyyy · HH:mm", AppLang.locale()).format(Date(item.date)) +
                                        "  ·  " + DurationText(item.durationMs),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                            Surface(
                                onClick = { play(item) },
                                shape = CircleShape,
                                color = cs.primaryContainer,
                                contentColor = cs.onPrimaryContainer,
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Symbol(
                                        if (playingId == item.file.absolutePath) "pause" else "play_arrow",
                                        size = 22.dp,
                                        color = cs.onPrimaryContainer,
                                        filled = true,
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                onClick = { deleteTarget = item },
                                shape = CircleShape,
                                color = cs.surfaceContainerHigh,
                                contentColor = cs.onSurfaceVariant,
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Symbol("delete", size = 19.dp, color = cs.onSurfaceVariant)
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Waveform(
                            peaks = item.peaks,
                            modifier = Modifier.fillMaxWidth().height(42.dp),
                            color = cs.primary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TonalPill(
                                text = tr("Practice & manage", "تدريب وإدارة"),
                                onClick = {
                                    stopPlayback()
                                    manageItem = item
                                },
                                icon = "tune",
                                container = cs.surfaceContainerHigh,
                                content = cs.onSurface,
                            )
                        }
                    }
                }
            }
        }

        item {
            InfoCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ShapeIcon(
                        icon = "graphic_eq",
                        size = 44.dp,
                        iconSize = 22.dp,
                        containerColor = cs.tertiaryContainer,
                        contentColor = cs.onTertiaryContainer,
                        shape = MaterialShapes.Circle,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            tr("Waveform takes", "تسجيلات الموجة"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            tr(
                                "Each take is a 16-bit WAV in the app's private Music folder, with a waveform thumbnail stored on the phone.",
                                "كل تسجيل ملف WAV 16-بت في مجلد الموسيقى الخاص بالتطبيق، مع صورة مصغّرة للموجة محفوظة على الهاتف."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    manageItem?.let { item ->
        ManageTakeSheet(
            item = item,
            recorder = recorder,
            onDismiss = {
                stopPlayback()
                manageItem = null
            },
            onChanged = refreshTakes,
            onMessage = onMessage,
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(tr("Delete take?", "حذف التسجيل؟")) },
            text = { Text(tr("%s will be removed from the device.", "ستُحذف %s من الجهاز.", target.title)) },
            confirmButton = {
                TextButton(onClick = {
                    if (playingId == target.file.absolutePath) stopPlayback()
                    recorder.delete(target)
                    recordings = recorder.refresh()
                    deleteTarget = null
                    onMessage(tr("Take deleted", "حُذف التسجيل"))
                }) { Text(tr("Delete", "حذف")) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(tr("Cancel", "إلغاء")) }
            },
        )
    }
}


@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ManageTakeSheet(
    item: RecordingItem,
    recorder: RecorderEngine,
    onDismiss: () -> Unit,
    onChanged: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(item.file.absolutePath) { mutableStateOf(item.title) }
    var playing by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var speed by remember { mutableFloatStateOf(1f) }
    var loop by remember { mutableStateOf(true) }
    var startMs by remember(item.file.absolutePath) { mutableFloatStateOf(0f) }
    var endMs by remember(item.file.absolutePath) { mutableFloatStateOf(item.durationMs.toFloat().coerceAtLeast(100f)) }

    fun stopPlayer() {
        playing = false
        val mp = player
        player = null
        if (mp != null) {
            runCatching { mp.stop() }
            runCatching { mp.release() }
        }
    }

    DisposableEffect(Unit) { onDispose { stopPlayer() } }

    LaunchedEffect(playing, startMs.toInt(), endMs.toInt(), loop) {
        if (!playing) return@LaunchedEffect
        val mp = runCatching {
            MediaPlayer().apply {
                setDataSource(item.file.absolutePath)
                prepare()
            }
        }.getOrNull()
        if (mp == null) {
            playing = false
            return@LaunchedEffect
        }
        player = mp
        runCatching {
            val p = mp.playbackParams
            p.speed = speed
            p.pitch = 1f
            mp.playbackParams = p
        }
        mp.seekTo(startMs.toInt())
        mp.start()
        while (isActive && playing) {
            val pos = runCatching { mp.currentPosition }.getOrDefault(0)
            val start = startMs.toInt()
            val end = endMs.toInt().coerceAtLeast(start + 120)
            if (loop && pos >= end) {
                mp.seekTo(start)
            }
            if (!loop && pos >= item.durationMs.toInt()) {
                playing = false
            }
            delay(45)
        }
        runCatching { mp.stop() }
        runCatching { mp.release() }
        if (player === mp) player = null
    }
    LaunchedEffect(speed) {
        val mp = player ?: return@LaunchedEffect
        runCatching {
            val p = mp.playbackParams
            p.speed = speed
            p.pitch = 1f
            mp.playbackParams = p
        }
    }

    val maxMs = item.durationMs.coerceAtLeast(100L).toFloat()
    ModalBottomSheet(
        onDismissRequest = {
            stopPlayer()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                tr("Practice & manage take", "تدريب وإدارة التسجيل"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            SearchField(
                value = title,
                onValueChange = { title = it },
                placeholder = tr("Take name", "اسم التسجيل"),
                leadingIcon = "edit",
            )
            TonalPill(
                text = tr("Rename", "إعادة تسمية"),
                onClick = {
                    if (recorder.rename(item, title)) {
                        onChanged()
                        onMessage(tr("Renamed", "أُعيدت التسمية"))
                        stopPlayer()
                        onDismiss()
                    } else {
                        onMessage(tr("Could not rename this take", "تعذّرت إعادة تسمية التسجيل"))
                    }
                },
                icon = "save",
                container = MaterialTheme.colorScheme.secondaryContainer,
                content = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Spacer(Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledPill(
                    text = if (playing) tr("Pause", "إيقاف مؤقت") else tr("Play section", "تشغيل المقطع"),
                    onClick = {
                        if (playing) {
                            stopPlayer()
                        } else {
                            playing = true
                        }
                    },
                    icon = if (playing) "pause" else "play_arrow",
                )
                listOf(0.5f, 0.75f, 1f).forEach { value ->
                    FilterPill(
                        label = if (value == 1f) "1×" else "${value}×",
                        selected = abs(speed - value) < 0.01f,
                        onClick = { speed = value },
                    )
                }
                FilterPill(
                    label = tr("Loop", "تكرار"),
                    selected = loop,
                    onClick = { loop = !loop },
                    icon = "repeat",
                )
            }
            Text(
                tr(
                    "Section %s – %s of %s",
                    "المقطع %s – %s من %s",
                    DurationText(startMs.toLong()),
                    DurationText(endMs.toLong()),
                    DurationText(item.durationMs),
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            RangeSlider(
                value = startMs..endMs.coerceAtLeast(startMs + 100f),
                onValueChange = { range ->
                    startMs = range.start.coerceIn(0f, maxMs - 100f)
                    endMs = range.endInclusive.coerceIn(startMs + 100f, maxMs)
                },
                valueRange = 0f..maxMs,
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TonalPill(
                    text = tr("Trim to section", "اقتطع المقطع"),
                    onClick = {
                        stopPlayer()
                        if (recorder.trim(item, startMs.toLong(), endMs.toLong())) {
                            onChanged()
                            onMessage(tr("Trimmed", "تم الاقتطاع"))
                            onDismiss()
                        } else {
                            onMessage(tr("Could not trim this take", "تعذّر اقتطاع التسجيل"))
                        }
                    },
                    icon = "tune",
                    container = MaterialTheme.colorScheme.tertiaryContainer,
                    content = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                TonalPill(
                    text = tr("Share", "مشاركة"),
                    onClick = {
                        runCatching {
                            val uri: Uri = FileProvider.getUriForFile(context, context.packageName + ".files", item.file)
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "audio/wav"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_SUBJECT, item.title)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(send, tr("Share take", "مشاركة التسجيل")))
                        }.onFailure {
                            onMessage(tr("Could not share this take", "تعذّرت مشاركة التسجيل"))
                        }
                    },
                    icon = "share",
                    container = MaterialTheme.colorScheme.surfaceContainerHigh,
                    content = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
