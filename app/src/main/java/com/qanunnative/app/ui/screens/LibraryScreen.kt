@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.qanunnative.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qanunnative.app.audio.AudioTranscriber
import com.qanunnative.app.audio.ScoreExport
import com.qanunnative.app.audio.TonePlayer
import com.qanunnative.app.audio.Transcription
import com.qanunnative.app.data.CustomScore
import com.qanunnative.app.data.MusicXml
import com.qanunnative.app.data.QanunPrefs
import com.qanunnative.app.data.Theory
import com.qanunnative.app.i18n.AppLang
import com.qanunnative.app.i18n.ltr
import com.qanunnative.app.i18n.tr
import com.qanunnative.app.ui.components.BackPill
import com.qanunnative.app.ui.components.EmptyPanel
import com.qanunnative.app.ui.components.ExpressiveCard
import com.qanunnative.app.ui.components.FilledPill
import com.qanunnative.app.ui.components.FilterPill
import com.qanunnative.app.ui.components.InfoCard
import com.qanunnative.app.ui.components.PageHeader
import com.qanunnative.app.ui.components.PillIconButton
import com.qanunnative.app.ui.components.SearchField
import com.qanunnative.app.ui.components.SectionHeading
import com.qanunnative.app.ui.components.ShapeIcon
import com.qanunnative.app.ui.components.StaffView
import com.qanunnative.app.ui.components.TagPill
import com.qanunnative.app.ui.components.TonalPill
import com.qanunnative.app.ui.theme.QType
import com.qanunnative.app.ui.theme.Symbol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun LibraryScreen(
    prefs: QanunPrefs,
    tones: TonePlayer,
    stopSignal: Int,
    onMessage: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf("Discover") }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("All") }
    var openedId by remember { mutableStateOf<String?>(null) }
    var previewing by remember { mutableStateOf(false) }
    var composerNotes by remember { mutableStateOf<List<Theory.MelodyNote>>(emptyList()) }
    var composerTempo by remember { mutableIntStateOf(92) }
    var composerOctave by remember { mutableIntStateOf(4) }
    var composerAlter by remember { mutableStateOf(0.0) }
    var composerDuration by remember { mutableStateOf(1.0) }
    var saveDialog by remember { mutableStateOf(false) }
    var saveTitle by remember { mutableStateOf("") }
    var convertBusy by remember { mutableStateOf(false) }
    var convertStage by remember { mutableStateOf("") }
    var convertError by remember { mutableStateOf<String?>(null) }
    var transcription by remember { mutableStateOf<Transcription?>(null) }
    var convertPlaying by remember { mutableStateOf(false) }
    var linkMode by remember { mutableStateOf(false) }
    var linkText by remember { mutableStateOf("") }
    var transposeSemis by remember { mutableIntStateOf(0) }
    var scoreSpeed by remember { mutableFloatStateOf(1f) }
    var scoreLoop by remember { mutableStateOf(false) }
    var loopStartBar by remember { mutableFloatStateOf(1f) }
    var loopEndBar by remember { mutableFloatStateOf(4f) }
    val scope = rememberCoroutineScope()

    fun transcribeFile(file: java.io.File, displayName: String) {
        scope.launch {
            tones.stop()
            convertPlaying = false
            convertBusy = true
            convertError = null
            convertStage = tr("Detecting the melodic line…", "جارٍ اكتشاف الخط اللحني…")
            try {
                val result = withContext(Dispatchers.Default) {
                    AudioTranscriber.transcribe(
                        file = file,
                        title = displayName.removeSuffix(".wav").removeSuffix(".WAV").ifBlank {
                            tr("Transcription", "تحويل")
                        },
                        a4 = prefs.a4.toDouble()
                    )
                }
                transcription = result
                convertPlaying = false
                onMessage(tr("Transcribed %d notes", "حُوِّلت %d نغمة", result.notes.size))
            } catch (t: Throwable) {
                convertError = t.message ?: tr("Could not transcribe this audio.", "تعذّر تحويل هذا الصوت.")
            } finally {
                convertBusy = false
                convertStage = ""
            }
        }
    }

    fun transcribeUri(uri: Uri) {
        scope.launch {
            tones.stop()
            convertPlaying = false
            convertBusy = true
            convertError = null
            convertStage = tr("Reading audio…", "جارٍ قراءة الصوت…")
            try {
                val name = queryDisplayName(context, uri) ?: tr("Imported audio.wav", "صوت مستورد.wav")
                val target = java.io.File(context.cacheDir, "qanun-convert-${System.currentTimeMillis()}.wav")
                withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: throw IllegalArgumentException(tr("Could not open that file.", "تعذّر فتح هذا الملف."))
                    input.use { source ->
                        target.outputStream().use { sink -> source.copyTo(sink) }
                    }
                }
                val result = withContext(Dispatchers.Default) {
                    AudioTranscriber.transcribe(
                        target,
                        name.removeSuffix(".wav").ifBlank { tr("Imported melody", "لحن مستورد") },
                        prefs.a4.toDouble(),
                    )
                }
                transcription = result
                convertPlaying = false
                onMessage(tr("Transcribed %d notes", "حُوِّلت %d نغمة", result.notes.size))
            } catch (t: Throwable) {
                convertError = t.message ?: tr("Could not read this audio file.", "تعذّر قراءة ملف الصوت.")
            } finally {
                convertBusy = false
                convertStage = ""
            }
        }
    }

    fun downloadAndTranscribe() {
        scope.launch {
            tones.stop()
            convertPlaying = false
            convertBusy = true
            convertError = null
            convertStage = tr("Downloading the link…", "جارٍ تنزيل الرابط…")
            try {
                val target = java.io.File(context.cacheDir, "qanun-link-${System.currentTimeMillis()}.wav")
                withContext(Dispatchers.IO) { AudioTranscriber.download(linkText.trim(), target) }
                convertStage = tr("Detecting the melodic line…", "جارٍ اكتشاف الخط اللحني…")
                val result = withContext(Dispatchers.Default) {
                    AudioTranscriber.transcribe(target, tr("Linked melody", "لحن من رابط"), prefs.a4.toDouble())
                }
                transcription = result
                convertPlaying = false
                onMessage(tr("Transcribed %d notes", "حُوِّلت %d نغمة", result.notes.size))
            } catch (t: Throwable) {
                convertError = t.message ?: tr("Could not transcribe that link.", "تعذّر تحويل ذلك الرابط.")
            } finally {
                convertBusy = false
                convertStage = ""
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) transcribeUri(uri)
    }
    val musicXmlPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val fallbackName = queryDisplayName(context, uri)?.substringBeforeLast('.') ?: "Imported score"
                    val imported = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            MusicXml.parse(stream, fallbackName)
                        } ?: error(tr("Could not open that file.", "تعذّر فتح هذا الملف."))
                    }
                    if (imported.melody.isBlank()) {
                        onMessage(tr("No notes found in that MusicXML file.", "لم تُعثر على نوتات في ملف MusicXML."))
                    } else {
                        val title = imported.title.ifBlank { fallbackName }
                        val custom = prefs.addCustomScore(title, imported.melody, imported.tempo)
                        transposeSemis = 0
                        mode = "Saved"
                        openedId = custom.id
                        onMessage(tr("Imported %d notes · %s", "استُوردت %d نغمة · %s", imported.noteCount, title))
                    }
                } catch (t: Throwable) {
                    onMessage(t.message ?: tr("Could not import MusicXML.", "تعذّر استيراد MusicXML."))
                }
            }
        }
    }

    DisposableEffect(Unit) { onDispose { tones.stop() } }
    LaunchedEffect(stopSignal) {
        if (stopSignal > 0) {
            tones.stop()
            previewing = false
            convertPlaying = false
        }
    }
    BackHandler(enabled = openedId != null) {
        tones.stop()
        previewing = false
        openedId = null
    }
    val openedCustom = prefs.customScores.firstOrNull { it.id == openedId }
    val openedBuiltIn = Theory.builtInScores.firstOrNull { it.id == openedId }
    val openedScore = openedBuiltIn ?: openedCustom?.toScoreDef()

    val savedBuiltIns = Theory.builtInScores.filter { it.id in prefs.savedScores }
    val customScores = prefs.customScores
    val visibleScores = Theory.builtInScores.filter { score ->
        (category == "All" || score.category == category) &&
            (query.isBlank() ||
                score.title.contains(query, ignoreCase = true) ||
                score.titleAr.contains(query, ignoreCase = true) ||
                score.composer.contains(query, ignoreCase = true) ||
                score.composerAr.contains(query, ignoreCase = true) ||
                score.era.contains(query, ignoreCase = true) ||
                score.eraAr.contains(query, ignoreCase = true) ||
                score.region.contains(query, ignoreCase = true) ||
                score.regionAr.contains(query, ignoreCase = true))
    }

    if (openedScore != null) {
        val baseNotes = remember(openedScore.id) { Theory.parseMelody(openedScore.melody) }
        val notes = remember(baseNotes, transposeSemis) {
            if (transposeSemis == 0) baseNotes else transposeMelody(baseNotes, transposeSemis)
        }
        val beatsPerBar = (openedScore.time.first * 4 / openedScore.time.second.coerceAtLeast(1)).coerceAtLeast(1)
        val totalBars = kotlin.math.ceil(
            (baseNotes.sumOf { it.beats } / beatsPerBar).coerceAtLeast(1.0 / beatsPerBar)
        ).toInt().coerceAtLeast(1)
        val previewLength = remember(baseNotes, openedScore.tempo) {
            (baseNotes.sumOf { it.beats } * (60_000.0 / openedScore.tempo)).toLong() + 350
        }
        LaunchedEffect(openedScore.id) {
            transposeSemis = 0
            scoreSpeed = 1f
            scoreLoop = false
            loopStartBar = 1f
            loopEndBar = totalBars.toFloat().coerceAtLeast(1f)
        }
        LaunchedEffect(openedScore.id, totalBars) {
            loopStartBar = loopStartBar.coerceIn(1f, totalBars.toFloat().coerceAtLeast(1f))
            loopEndBar = loopEndBar.coerceIn(loopStartBar, totalBars.toFloat().coerceAtLeast(1f))
        }
        LaunchedEffect(previewing, scoreLoop) {
            if (previewing && !scoreLoop) {
                delay((previewLength / scoreSpeed).toLong().coerceAtLeast(350))
                previewing = false
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 132.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BackPill(
                        text = tr("Library", "المكتبة"),
                        onClick = {
                            tones.stop()
                            previewing = false
                            openedId = null
                        },
                    )
                    Spacer(Modifier.weight(1f))
                    if (openedCustom == null) {
                        PillIconButton(
                            icon = "favorite",
                            contentDescription = tr("Save", "حفظ"),
                            selected = openedScore.id in prefs.savedScores,
                            onClick = {
                                prefs.toggleSaved(openedScore.id)
                                onMessage(
                                    if (openedScore.id in prefs.savedScores)
                                        tr("Saved to your shelf", "أُضيف إلى رفّك")
                                    else tr("Removed from saved", "أُزيل من المحفوظات")
                                )
                            },
                        )
                    } else {
                        PillIconButton(
                            icon = "delete",
                            contentDescription = tr("Delete", "حذف"),
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            onClick = {
                                prefs.deleteCustomScore(openedCustom.id)
                                openedId = null
                                onMessage(tr("Composition deleted", "حُذف التأليف"))
                            },
                        )
                    }
                }
            }
            item {
                ExpressiveCard(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    radius = 32.dp,
                ) {
                    Column(Modifier.fillMaxWidth().padding(20.dp)) {
                        Text(
                            openedScore.displayTitle(),
                            style = QType.xwide(if (AppLang.isArabic) 30.sp else 34.sp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            openedScore.displayComposer(),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            TagPill(openedScore.displayCategory(), container = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f), content = MaterialTheme.colorScheme.onPrimaryContainer)
                            TagPill(openedScore.displayDifficulty(), container = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f), content = MaterialTheme.colorScheme.onPrimaryContainer)
                            TagPill("${openedScore.time.first}/${openedScore.time.second}", container = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f), content = MaterialTheme.colorScheme.onPrimaryContainer)
                            TagPill(openedScore.displayLicense(), container = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f), content = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            }
            item {
                InfoCard {
                    Column {
                        StaffView(notes = notes, clef = openedScore.clef, height = 176.dp)
                        Spacer(Modifier.height(14.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilledPill(
                                text = if (previewing) tr("Stop", "إيقاف") else tr("Play", "تشغيل"),
                                onClick = {
                                    if (previewing) {
                                        tones.stop()
                                        previewing = false
                                    } else {
                                        val startBeat = if (scoreLoop) {
                                            ((loopStartBar - 1f).coerceAtLeast(0f) * beatsPerBar).toDouble()
                                        } else 0.0
                                        val endBeat = if (scoreLoop) {
                                            (loopEndBar.coerceAtLeast(loopStartBar) * beatsPerBar).toDouble()
                                        } else Double.MAX_VALUE
                                        tones.playMelody(
                                            notes, openedScore.tempo,
                                            speed = scoreSpeed, loop = scoreLoop,
                                            startBeat = startBeat, endBeat = endBeat,
                                        )
                                        previewing = true
                                        onMessage(tr("Playing %s", "عزف %s", openedScore.displayTitle()))
                                    }
                                },
                                icon = if (previewing) "pause" else "play_arrow",
                            )
                            if (openedCustom == null) {
                                TonalPill(
                                    text = if (openedScore.id in prefs.savedScores) tr("Saved", "محفوظ") else tr("Save", "حفظ"),
                                    onClick = {
                                        prefs.toggleSaved(openedScore.id)
                                        onMessage(
                                            if (openedScore.id in prefs.savedScores)
                                                tr("Saved to your shelf", "أُضيف إلى رفّك")
                                            else tr("Removed from saved", "أُزيل من المحفوظات")
                                        )
                                    },
                                    icon = if (openedScore.id in prefs.savedScores) "check" else "add",
                                    container = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    content = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            TonalPill(
                                text = tr("Share", "مشاركة"),
                                onClick = {
                                    val noteLine = notes.take(64).joinToString(" ") { n ->
                                        if (n.rest) "—" else Theory.midiLabel(n.midi.roundToInt(), prefs.notation)
                                    }
                                    val text = "${openedScore.displayTitle()} — ${openedScore.displayComposer()}\n" +
                                        "${openedScore.tempo} BPM · ${openedScore.displayCategory()}\n$noteLine\n\n${tr("Shared from Qanun", "مُشاركة من قانون")}"
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, openedScore.displayTitle())
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(send, tr("Share composition", "مشاركة التأليف"))) }
                                },
                                icon = "share",
                                container = MaterialTheme.colorScheme.surfaceContainerHigh,
                                content = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            item {
                InfoCard {
                    Column {
                        SectionHeading(
                            title = tr("Practice", "التدريب"),
                            subtitle = tr(
                                "Slow down and loop a range of bars",
                                "أبطئ التشغيل وكرّر مجموعة من المازورات",
                            ),
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            listOf(0.5f, 0.75f, 1f).forEach { speedValue ->
                                FilterPill(
                                    label = if (speedValue == 1f) "1×" else "${Theory.trimNumber(speedValue.toDouble())}×",
                                    selected = abs(scoreSpeed - speedValue) < 0.01f,
                                    onClick = {
                                        scoreSpeed = speedValue
                                        if (previewing) {
                                            tones.stop()
                                            previewing = false
                                        }
                                    },
                                )
                            }
                            FilterPill(
                                label = tr("Loop bars", "تكرار المازورات"),
                                selected = scoreLoop,
                                onClick = {
                                    scoreLoop = !scoreLoop
                                    if (previewing) {
                                        tones.stop()
                                        previewing = false
                                    }
                                },
                                icon = "repeat",
                            )
                        }
                        if (scoreLoop && totalBars > 1) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                tr(
                                    "Bars %d – %d of %d",
                                    "المازورات %d – %d من %d",
                                    loopStartBar.roundToInt(), loopEndBar.roundToInt(), totalBars,
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            RangeSlider(
                                value = loopStartBar..loopEndBar.coerceAtLeast(loopStartBar),
                                onValueChange = { range ->
                                    loopStartBar = range.start.coerceIn(1f, totalBars.toFloat())
                                    loopEndBar = range.endInclusive.coerceIn(loopStartBar, totalBars.toFloat())
                                },
                                valueRange = 1f..totalBars.toFloat(),
                                steps = (totalBars - 2).coerceAtLeast(0),
                            )
                        }
                    }
                }
            }
            item {
                InfoCard {
                    Column {
                        SectionHeading(
                            title = tr("Transpose", "النقل"),
                            subtitle = tr(
                                "Shift the melody in semitones",
                                "أزح اللحن بعدد أنصاف الأتونات",
                            ),
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            listOf(-3, -2, -1, 0, 1, 2, 3).forEach { semis ->
                                FilterPill(
                                    label = when {
                                        semis > 0 -> "+$semis"
                                        else -> "$semis"
                                    },
                                    selected = transposeSemis == semis,
                                    onClick = {
                                        transposeSemis = semis
                                        if (previewing) {
                                            tones.stop()
                                            previewing = false
                                        }
                                    },
                                )
                            }
                            if (transposeSemis != 0) {
                                TonalPill(
                                    text = tr("Save copy", "احفظ نسخة"),
                                    onClick = {
                                        val suffix = if (transposeSemis > 0) "+$transposeSemis" else "$transposeSemis"
                                        val copy = prefs.addCustomScore(
                                            "${openedScore.displayTitle()} ($suffix)",
                                            encodeMelody(notes),
                                            openedScore.tempo,
                                        )
                                        onMessage(tr("Saved %s", "حُفظ %s", copy.title))
                                    },
                                    icon = "save",
                                    container = MaterialTheme.colorScheme.secondaryContainer,
                                    content = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }
                }
            }
            item {
                InfoCard {
                    Column {
                        Text(openedScore.displayDescription(), style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            tr(
                                "%s notes · %s · %s · %s",
                                "%s نغمة · %s · %s · %s",
                                ltr(notes.size.toString()), openedScore.displayEra(), openedScore.displayRegion(), ltr("${openedScore.tempo} BPM"),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (openedScore.license == "Public domain") {
                            Text(
                                tr(
                                    "A public-domain melody, reduced to a single readable line.",
                                    "لحن من الملك العام، مختصر إلى سطر واحد واضح للقراءة."
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            PageHeader(
                title = tr("Library", "المكتبة"),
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
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "Discover" to tr("Discover", "اكتشف"),
                    "Saved" to tr("Saved", "المحفوظات"),
                    "Compose" to tr("Compose", "تأليف"),
                    "Convert" to tr("Convert", "تحويل"),
                ).forEach { (value, label) ->
                    FilterPill(
                        label = label,
                        selected = mode == value,
                        onClick = {
                            mode = value
                            tones.stop()
                            previewing = false
                            convertPlaying = false
                        },
                    )
                }
            }
        }

        if (mode == "Discover" || mode == "Saved") {
            item {
                SearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = if (mode == "Saved") tr("Search your shelf", "ابحث في رفّك")
                    else tr("Search title, composer, era", "ابحث بالعنوان أو المؤلف أو الحقبة"),
                    leadingIcon = "search",
                )
            }
            if (mode == "Discover") {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            "All" to tr("All", "الكل"),
                            "Western" to tr("Western", "غربية"),
                            "Arabic" to tr("Arabic", "عربية"),
                        ).forEach { (value, label) ->
                            FilterPill(
                                label = label,
                                selected = category == value,
                                onClick = { category = value },
                            )
                        }
                    }
                }
                item {
                    SectionHeading(
                        title = tr("Library", "المكتبة"),
                        subtitle = tr(
                            "%d public-domain selections", "%d مقطوعة من الملك العام", visibleScores.size
                        ),
                    )
                }
                items(visibleScores, key = { it.id }) { score ->
                    ScoreCard(
                        score = score,
                        saved = score.id in prefs.savedScores,
                        onOpen = { openedId = score.id },
                        onSave = { prefs.toggleSaved(score.id) },
                    )
                }
                item {
                    InfoCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ShapeIcon(
                                icon = "cloud",
                                size = 44.dp,
                                iconSize = 22.dp,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                shape = MaterialShapes.Circle,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "OpenScore CC0",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    tr(
                                        "Browse the wider public-domain catalogue in your browser. Native import is not enabled in this build.",
                                        "تصفّح فهرس الملك العام الأوسع في متصفحك. الاستيراد المدمج غير مفعّل في هذا الإصدار."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TonalPill(
                                text = tr("Open", "فتح"),
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://openscore.cc/")))
                                    }
                                },
                                container = MaterialTheme.colorScheme.secondaryContainer,
                                content = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            } else {
                item {
                    SectionHeading(
                        title = tr("Saved", "المحفوظات"),
                        subtitle = tr(
                            "%d saved · %d original compositions",
                            "%d محفوظة · %d تأليف أصلي",
                            savedBuiltIns.size, customScores.size,
                        ),
                    )
                }
                if (savedBuiltIns.isEmpty() && customScores.isEmpty()) {
                    item {
                        EmptyPanel(
                            icon = "favorite",
                            title = tr("Your shelf is empty", "رفّك فارغ"),
                            body = tr(
                                "Tap the heart on any melody, or compose a phrase and save it here.",
                                "اضغط القلب على أي لحن، أو ألّف جملة واحفظها هنا."
                            ),
                        )
                    }
                }
                items(
                    savedBuiltIns.filter {
                        query.isBlank() ||
                            it.title.contains(query, true) ||
                            it.titleAr.contains(query, true) ||
                            it.composer.contains(query, true) ||
                            it.composerAr.contains(query, true)
                    },
                    key = { "saved-${it.id}" },
                ) { score ->
                    ScoreCard(
                        score = score,
                        saved = true,
                        onOpen = { openedId = score.id },
                        onSave = { prefs.toggleSaved(score.id) },
                    )
                }
                items(
                    customScores.filter {
                        query.isBlank() || it.title.contains(query, true)
                    },
                    key = { it.id },
                ) { score ->
                    CustomScoreCard(
                        score = score,
                        onOpen = { openedId = score.id },
                        onDelete = {
                            prefs.deleteCustomScore(score.id)
                            onMessage(tr("Composition deleted", "حُذف التأليف"))
                        },
                    )
                }
            }
        } else if (mode == "Compose") {
            item {
                InfoCard {
                    Column {
                        Text(
                            tr("Composer", "المؤلّف"),
                            style = QType.wide(24.sp),
                        )
                        Text(
                            tr(
                                "A monophonic sketchpad with qanun quarter tones. Add notes, hear the phrase, then save it to your shelf.",
                                "مساحة رسم أحادي الصوت بأرباع أصوات القانون. أضف نغمات، اسمع الجملة، ثم احفظها على رفّك."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TonalPill(
                                text = tr("Import MusicXML", "استيراد MusicXML"),
                                onClick = {
                                    musicXmlPicker.launch(arrayOf("application/vnd.recordare.musicxml+xml", "application/xml", "text/xml", "*/*"))
                                },
                                icon = "upload",
                                container = MaterialTheme.colorScheme.tertiaryContainer,
                                content = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            TagPill(
                                text = tr("Imports into Saved", "يُستورد إلى المحفوظات"),
                                container = MaterialTheme.colorScheme.surfaceContainerHigh,
                                content = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        StaffView(notes = composerNotes, clef = "treble", height = 166.dp)
                        Spacer(Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilledPill(
                                text = tr("Hear it", "اسمعها"),
                                onClick = {
                                    if (composerNotes.isEmpty()) {
                                        onMessage(tr("Add a note first", "أضف نغمة أولاً"))
                                    } else {
                                        tones.playMelody(composerNotes, composerTempo)
                                        previewing = true
                                    }
                                },
                                icon = "play_arrow",
                            )
                            TonalPill(
                                text = "",
                                onClick = {
                                    composerNotes = composerNotes.dropLast(1)
                                    tones.stop()
                                },
                                icon = "arrow_back",
                                container = MaterialTheme.colorScheme.surfaceContainerHigh,
                                content = MaterialTheme.colorScheme.onSurface,
                            )
                            TonalPill(
                                text = tr("Clear", "مسح"),
                                onClick = {
                                    composerNotes = emptyList()
                                    tones.stop()
                                },
                                container = MaterialTheme.colorScheme.surfaceContainerHigh,
                                content = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        TonalPill(
                            text = tr("Save to your shelf", "احفظ على رفّك"),
                            onClick = {
                                if (composerNotes.isEmpty()) {
                                    onMessage(tr("Add a note first", "أضف نغمة أولاً"))
                                } else {
                                    saveTitle = tr("Qanun phrase", "جملة قانون")
                                    saveDialog = true
                                }
                            },
                            icon = "save",
                            modifier = Modifier.fillMaxWidth(),
                            container = MaterialTheme.colorScheme.secondaryContainer,
                            content = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
            item {
                InfoCard {
                    Column {
                        SectionHeading(
                            title = tr("Add a note", "أضف نغمة"),
                            subtitle = tr(
                                "Choose duration, octave, accidental, then a pitch",
                                "اختر المدة والطبقة والعلامة ثم النغمة",
                            ),
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0.5 to "½", 1.0 to "1", 2.0 to "2", 4.0 to "4").forEach { (beats, label) ->
                                FilterPill(
                                    label = label,
                                    selected = composerDuration == beats,
                                    onClick = { composerDuration = beats },
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(3, 4, 5).forEach { octave ->
                                FilterPill(
                                    label = tr("Oct %d", "طبقة %d", octave),
                                    selected = composerOctave == octave,
                                    onClick = { composerOctave = octave },
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(0.0 to "♮", 1.0 to "♯", -1.0 to "♭", -0.5 to "½♭", 0.5 to "½♯").forEach { (alter, label) ->
                                FilterPill(
                                    label = label,
                                    selected = abs(composerAlter - alter) < 0.01,
                                    onClick = { composerAlter = alter },
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Theory.letterNames.forEach { letter ->
                                TonalPill(
                                    text = Theory.noteLabel(letter, 0.0, prefs.notation),
                                    onClick = {
                                        val letterIndex = Theory.letterNames.indexOf(letter)
                                        val midi = (composerOctave + 1) * 12 + Theory.letterSemitones[letterIndex] + composerAlter
                                        composerNotes = composerNotes + Theory.MelodyNote(
                                            letter = letter,
                                            alter = composerAlter,
                                            octave = composerOctave,
                                            beats = composerDuration,
                                            midi = midi,
                                        )
                                    },
                                    container = MaterialTheme.colorScheme.secondaryContainer,
                                    content = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                            TonalPill(
                                text = tr("Rest", "سكتة"),
                                onClick = {
                                    composerNotes = composerNotes + Theory.MelodyNote(
                                        letter = "B", alter = 0.0, octave = 4,
                                        beats = composerDuration, rest = true, midi = -1.0,
                                    )
                                },
                                container = MaterialTheme.colorScheme.surfaceContainerHigh,
                                content = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            item {
                InfoCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ShapeIcon(
                            icon = "timer",
                            size = 44.dp,
                            iconSize = 22.dp,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            shape = MaterialShapes.Circle,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                tr("Tempo", "السرعة"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                ltr("$composerTempo BPM"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TonalPill(
                            text = "−",
                            onClick = { composerTempo = (composerTempo - 2).coerceAtLeast(40) },
                            container = MaterialTheme.colorScheme.surfaceContainerHigh,
                            content = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.width(8.dp))
                        TonalPill(
                            text = "+",
                            onClick = { composerTempo = (composerTempo + 2).coerceAtMost(240) },
                            container = MaterialTheme.colorScheme.surfaceContainerHigh,
                            content = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        } else {
            item {
                InfoCard {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ShapeIcon(
                                icon = "graphic_eq",
                                size = 46.dp,
                                iconSize = 23.dp,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                shape = MaterialShapes.Cookie9Sided,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    tr("Audio to notation", "الصوت إلى النوتة"),
                                    style = QType.wide(20.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    tr(
                                        "On-device YIN melody focus · WAV audio",
                                        "تحليل YIN على الجهاز لخط لحني واحد · صوت WAV"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TagPill(
                                text = tr("Native", "محلي"),
                                container = MaterialTheme.colorScheme.tertiaryContainer,
                                content = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            tr(
                                "Pick a 16-bit WAV recording or paste a direct WAV link. Qanun tracks the strongest melodic voice, quantises it to notes, and can export MusicXML and MIDI. Stem separation is not available in the native build; monophonic material works best.",
                                "اختر تسجيل WAV 16-بت أو الصق رابط WAV مباشراً. يتتبّع قانون أقوى صوت لحني، ويحوّله إلى نغمات، ويمكنه تصدير MusicXML وMIDI. فصل المسارات غير متاح في النسخة المحلية؛ والمواد أحادية الصوت هي الأفضل."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(14.dp))
                        if (convertBusy) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(convertStage, style = MaterialTheme.typography.bodyMedium)
                            }
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FilledPill(
                                    text = tr("Choose WAV", "اختر ملف WAV"),
                                    onClick = { filePicker.launch(arrayOf("audio/wav", "audio/x-wav", "audio/*")) },
                                    icon = "upload",
                                )
                                TonalPill(
                                    text = if (linkMode) tr("Hide link", "إخفاء الرابط") else tr("Use link", "استخدم رابطاً"),
                                    onClick = { linkMode = !linkMode },
                                    icon = "link",
                                    container = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    content = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        if (linkMode) {
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f)) {
                                    SearchField(
                                        value = linkText,
                                        onValueChange = { linkText = it },
                                        placeholder = tr("Direct WAV URL · https://…/melody.wav", "رابط WAV مباشر · https://…/melody.wav"),
                                        leadingIcon = "link",
                                    )
                                }
                                if (linkText.isNotBlank() && !convertBusy) {
                                    Spacer(Modifier.width(8.dp))
                                    TonalPill(
                                        text = tr("Go", "اذهب"),
                                        onClick = { downloadAndTranscribe() },
                                        container = MaterialTheme.colorScheme.primary,
                                        content = MaterialTheme.colorScheme.onPrimary,
                                    )
                                }
                            }
                        }
                        convertError?.let {
                            Spacer(Modifier.height(10.dp))
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        transcription?.let { result ->
                            Spacer(Modifier.height(18.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        result.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        tr(
                                            "%d notes · %s s · %d Hz",
                                            "%d نغمة · %s ثانية · %d هرتز",
                                            result.notes.size,
                                            Theory.trimNumber(result.durationSeconds),
                                            result.sampleRate,
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TonalPill(
                                    text = tr("New", "جديد"),
                                    onClick = {
                                        tones.stop()
                                        convertPlaying = false
                                        transcription = null
                                        linkText = ""
                                    },
                                    container = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    content = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            StaffView(notes = result.notes, clef = "treble", height = 168.dp)
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilledPill(
                                    text = if (convertPlaying) tr("Stop", "إيقاف") else tr("Play", "تشغيل"),
                                    onClick = {
                                        if (convertPlaying) {
                                            tones.stop()
                                            convertPlaying = false
                                        } else {
                                            tones.playMelody(result.notes, result.tempo)
                                            convertPlaying = true
                                        }
                                    },
                                    icon = if (convertPlaying) "pause" else "play_arrow",
                                )
                                TonalPill(
                                    text = tr("Shelf", "الرف"),
                                    onClick = {
                                        val custom = prefs.addCustomScore(result.title, encodeMelody(result.notes), result.tempo)
                                        onMessage(tr("Transcription saved as %s", "حُفظ التحويل بعنوان %s", custom.title))
                                    },
                                    icon = "favorite",
                                    container = MaterialTheme.colorScheme.secondaryContainer,
                                    content = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                TonalPill(
                                    text = tr("Export", "تصدير"),
                                    onClick = {
                                        scope.launch {
                                            try {
                                                val exported = withContext(Dispatchers.IO) { ScoreExport.export(context, result) }
                                                onMessage(
                                                    if (exported.publicDownloads)
                                                        tr(
                                                            "Exported MusicXML + MIDI to Downloads/Qanun Conversions",
                                                            "صُدِّر MusicXML وMIDI إلى التنزيلات/Qanun Conversions"
                                                        )
                                                    else
                                                        tr(
                                                            "Exported MusicXML + MIDI to %s",
                                                            "صُدِّر MusicXML وMIDI إلى %s",
                                                            exported.files.firstOrNull()?.substringBeforeLast('/') ?: tr("app storage", "مساحة التطبيق"),
                                                        )
                                                )
                                            } catch (t: Throwable) {
                                                onMessage(t.message ?: tr("Export failed", "فشل التصدير"))
                                            }
                                        }
                                    },
                                    icon = "download",
                                    container = MaterialTheme.colorScheme.tertiaryContainer,
                                    content = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                tr(
                                    "MusicXML keeps the transcribed spelling and accidentals; the Standard MIDI file uses semitones.",
                                    "يحتفظ MusicXML بكتابة النغمات والعلامات المحوّلة، أما ملف MIDI القياسي فيستخدم أنصاف الألحان."
                                ),
                                style = MaterialTheme.typography.labelSmall,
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
                            title = tr("Transcription tips", "نصائح التحويل"),
                            subtitle = tr("Make the melody easy to track", "اجعل اللحن سهل التتبّع"),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            tr(
                                "Use one instrument or voice, avoid heavy reverb, and leave a little silence between phrases. The detector needs stable pitch; percussion and dense mixes will not transcribe reliably.",
                                "استخدم آلة أو صوتاً واحداً، وتجنّب الصدى الثقيل، واترك صمتاً قصيراً بين الجمل. يحتاج الكاشف إلى طبقة ثابتة؛ الإيقاعات والمزائج الكثيفة لا تُحوَّل بموثوقية."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (saveDialog) {
        AlertDialog(
            onDismissRequest = { saveDialog = false },
            title = { Text(tr("Save composition", "حفظ التأليف")) },
            text = {
                SearchField(
                    value = saveTitle,
                    onValueChange = { saveTitle = it },
                    placeholder = tr("Title", "العنوان"),
                    leadingIcon = "edit_note",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val score = prefs.addCustomScore(saveTitle, encodeMelody(composerNotes), composerTempo)
                    saveDialog = false
                    mode = "Saved"
                    onMessage(tr("Saved %s", "حُفظ %s", score.title))
                }) { Text(tr("Save", "حفظ")) }
            },
            dismissButton = {
                TextButton(onClick = { saveDialog = false }) { Text(tr("Cancel", "إلغاء")) }
            },
        )
    }
}

@Composable
private fun ScoreCard(
    score: Theory.ScoreDef,
    saved: Boolean,
    onOpen: () -> Unit,
    onSave: () -> Unit,
) {
    ExpressiveCard(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        radius = 28.dp,
        onClick = onOpen,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShapeIcon(
                icon = "music_note",
                size = 46.dp,
                iconSize = 23.dp,
                containerColor = if (score.category == "Arabic") MaterialTheme.colorScheme.tertiaryContainer
                else MaterialTheme.colorScheme.primaryContainer,
                contentColor = if (score.category == "Arabic") MaterialTheme.colorScheme.onTertiaryContainer
                else MaterialTheme.colorScheme.onPrimaryContainer,
                shape = MaterialShapes.Cookie9Sided,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    score.displayTitle(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    score.displayComposer(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TagPill(text = score.displayCategory(), container = MaterialTheme.colorScheme.secondaryContainer, content = MaterialTheme.colorScheme.onSecondaryContainer)
                    TagPill(text = score.displayDifficulty(), container = MaterialTheme.colorScheme.surfaceContainerHigh, content = MaterialTheme.colorScheme.onSurfaceVariant)
                    TagPill(text = ltr("${score.tempo} BPM"), container = MaterialTheme.colorScheme.surfaceContainerHigh, content = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButtonHeart(saved = saved, onSave = onSave)
        }
    }
}

@Composable
private fun IconButtonHeart(saved: Boolean, onSave: () -> Unit) {
    Surface(
        onClick = onSave,
        shape = CircleShape,
        color = if (saved) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (saved) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(44.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Symbol("favorite", size = 21.dp, color = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, filled = saved)
        }
    }
}

@Composable
private fun CustomScoreCard(score: CustomScore, onOpen: () -> Unit, onDelete: () -> Unit) {
    ExpressiveCard(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        radius = 28.dp,
        onClick = onOpen,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShapeIcon(
                icon = "edit_note",
                size = 44.dp,
                iconSize = 22.dp,
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
                shape = MaterialShapes.Circle,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(score.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    tr(
                        "Your composition · %d BPM · %s",
                        "تأليفك · %d نبضة/دقيقة · %s",
                        score.tempo,
                        SimpleDateFormat("d MMM yyyy", AppLang.locale()).format(Date(score.createdAt)),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                )
            }
            Surface(
                onClick = onDelete,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Symbol("delete", size = 19.dp, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

private fun CustomScore.toScoreDef(): Theory.ScoreDef = Theory.ScoreDef(
    id = id,
    title = title,
    titleAr = title,
    composer = tr("You", "أنت"),
    composerAr = tr("You", "أنت"),
    category = "Original",
    categoryAr = tr("Original", "أصلي"),
    region = "Qanun",
    regionAr = tr("Qanun", "قانون"),
    era = "Contemporary",
    eraAr = tr("Contemporary", "معاصر"),
    difficulty = "Original",
    difficultyAr = tr("Original", "أصلي"),
    license = "Your composition",
    licenseAr = tr("Your composition", "تأليفك"),
    time = 4 to 4,
    tempo = tempo,
    description = tr("A phrase made in the Qanun composer.", "جملة صيغت في مؤلّف القانون."),
    descriptionAr = tr("A phrase made in the Qanun composer.", "جملة صيغت في مؤلّف القانون."),
    melody = melody,
)

private fun encodeMelody(notes: List<Theory.MelodyNote>): String {
    return notes.joinToString(" ") { note ->
        if (note.rest) {
            "R:${Theory.trimNumber(note.beats)}"
        } else {
            val accidental = when {
                note.alter <= -1.49 -> "bh"
                abs(note.alter + 0.5) < 0.01 -> "h"
                note.alter <= -0.99 -> "b"
                note.alter >= 0.99 -> "#"
                abs(note.alter - 0.5) < 0.01 -> "#h"
                else -> ""
            }
            when (accidental) {
                "h", "bh" -> "${note.letter}${note.octave}${accidental}:${Theory.trimNumber(note.beats)}"
                else -> "${note.letter}${accidental}${note.octave}:${Theory.trimNumber(note.beats)}"
            }
        }
    }
}

private fun transposeMelody(notes: List<Theory.MelodyNote>, semis: Int): List<Theory.MelodyNote> {
    if (semis == 0) return notes
    return notes.map { note ->
        if (note.rest) note
        else {
            val newMidi = note.midi + semis
            val rounded = newMidi.roundToInt()
            val (letter, alter, octave) = Theory.spellMidi(rounded)
            val frac = newMidi - rounded
            Theory.MelodyNote(
                letter = letter,
                alter = alter + frac,
                octave = octave,
                beats = note.beats,
                rest = false,
                midi = newMidi,
            )
        }
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index) else null
            } else null
        }
    }.getOrNull()
}
