@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.qanunnative.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qanunnative.app.audio.TonePlayer
import com.qanunnative.app.data.Extras
import com.qanunnative.app.data.QanunPrefs
import com.qanunnative.app.data.Theory
import com.qanunnative.app.i18n.AppLang
import com.qanunnative.app.i18n.tr
import com.qanunnative.app.ui.components.BackPill
import com.qanunnative.app.ui.components.CardGroup
import com.qanunnative.app.ui.components.ExpressiveCard
import com.qanunnative.app.ui.components.FilterPill
import com.qanunnative.app.ui.components.FilledPill
import com.qanunnative.app.ui.components.FretboardDiagram
import com.qanunnative.app.ui.components.GuitarTab
import com.qanunnative.app.ui.components.guitarFretLabel
import com.qanunnative.app.ui.components.guitarTabPositionFor
import com.qanunnative.app.ui.components.GroupHeader
import com.qanunnative.app.ui.components.InfoCard
import com.qanunnative.app.ui.components.Ornament
import com.qanunnative.app.ui.components.PageHeader
import com.qanunnative.app.ui.components.PillIconButton
import com.qanunnative.app.ui.components.QanunDiagram
import com.qanunnative.app.ui.components.SearchField
import com.qanunnative.app.ui.components.SectionHeading
import com.qanunnative.app.ui.components.ShapeIcon
import com.qanunnative.app.ui.components.TagPill
import com.qanunnative.app.ui.components.TonalPill
import com.qanunnative.app.ui.theme.QType
import com.qanunnative.app.ui.theme.Symbol
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

@Composable
fun MaqamsScreen(
    prefs: QanunPrefs,
    tones: TonePlayer,
    stopSignal: Int,
    onMessage: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("All") }
    var selectedId by remember { mutableStateOf("rast") }
    var detailOpen by remember { mutableStateOf(false) }
    var selectedCourse by remember { mutableStateOf(-1) }
    var selectedFret by remember { mutableStateOf<Double?>(null) }
    var selectedTabIndex by remember { mutableStateOf(-1) }
    var rootOverride by remember { mutableStateOf<Double?>(null) }
    var leverOverrides by remember { mutableStateOf<Map<Int, Int>?>(null) }
    var activeJins by remember { mutableStateOf(-1) }
    val selected = Theory.scaleById(selectedId) ?: Theory.maqams.first()
    val notation = prefs.notation
    val effectiveRoot = rootOverride ?: selected.rootPc
    val notes = remember(selected.id, effectiveRoot, notation, prefs.a4, AppLang.code) {
        Theory.scaleNotes(selected, rootPc = effectiveRoot, notation = notation, a4 = prefs.a4.toDouble())
    }
    val levers = remember(notes) { Theory.leverStates(notes) }
    val lifted = remember(notes) { Theory.liftedMandals(notes) }
    val liftedCount = lifted.values.sum()
    val highlighted = remember(notes) { Theory.highlightPitchClasses(notes) }
    LaunchedEffect(stopSignal) {
        if (stopSignal > 0) tones.stop()
    }
    LaunchedEffect(selected.id) {
        selectedCourse = -1
        selectedFret = null
        selectedTabIndex = -1
        rootOverride = null
        leverOverrides = null
        activeJins = -1
        tones.stop()
    }
    BackHandler(enabled = detailOpen) { detailOpen = false }

    AnimatedContent(
        targetState = detailOpen,
        transitionSpec = {
            if (targetState) {
                (slideInHorizontally(tween(260)) { it } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(tween(180)) { -it / 4 } + fadeOut(tween(140)))
            } else {
                (slideInHorizontally(tween(260)) { -it / 4 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(tween(180)) { it } + fadeOut(tween(140)))
            }
        },
        label = "maqam page",
    ) { open ->
        if (open) {
            MaqamDetailPage(
                prefs = prefs,
                tones = tones,
                selected = selected,
                notes = notes,
                levers = levers,
                lifted = lifted,
                liftedCount = liftedCount,
                highlighted = highlighted,
                selectedCourse = selectedCourse,
                selectedFret = selectedFret,
                selectedTabIndex = selectedTabIndex,
                rootPc = effectiveRoot,
                leverOverrides = leverOverrides,
                activeJins = activeJins,
                onSelectCourse = { selectedCourse = it },
                onSelectFret = { selectedFret = it },
                onSelectTab = { selectedTabIndex = it },
                onRootPc = { rootPc ->
                    rootOverride = rootPc
                    selectedCourse = -1
                    leverOverrides = null
                    tones.stop()
                },
                onLeverOverrides = { leverOverrides = it },
                onActiveJins = { activeJins = it },
                onBack = { detailOpen = false },
                onMessage = onMessage,
            )
        } else {
            MaqamIndexPage(
                prefs = prefs,
                tones = tones,
                onMessage = onMessage,
                query = query,
                onQuery = { query = it },
                category = category,
                onCategory = { category = it },
                selectedId = selectedId,
                onPick = { id ->
                    selectedId = id
                    detailOpen = true
                },
                onOpenSettings = onOpenSettings,
            )
        }
    }
}

@Composable
private fun MaqamIndexPage(
    prefs: QanunPrefs,
    tones: TonePlayer,
    onMessage: (String) -> Unit,
    query: String,
    onQuery: (String) -> Unit,
    category: String,
    onCategory: (String) -> Unit,
    selectedId: String,
    onPick: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val filtered = Theory.allScales.filter { scale ->
        (category == "All" ||
            (category == "Maqams" && scale.maqam) ||
            (category == "Western" && !scale.maqam)) &&
            (query.isBlank() ||
                scale.name.contains(query, ignoreCase = true) ||
                scale.arabic.contains(query, ignoreCase = true) ||
                scale.family.contains(query, ignoreCase = true) ||
                scale.familyAr.contains(query, ignoreCase = true) ||
                scale.mood.contains(query, ignoreCase = true) ||
                scale.moodAr.contains(query, ignoreCase = true))
    }
    val grouped = remember(filtered) { filtered.groupBy { it.family } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            PageHeader(
                title = tr("Maqams", "المقامات"),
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
            val daily = remember { Extras.maqamOfDay() }
            ExpressiveCard(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                radius = 28.dp,
                onClick = { onPick(daily.id) },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ShapeIcon(
                        icon = "today",
                        size = 46.dp,
                        iconSize = 23.dp,
                        containerColor = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.12f),
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        shape = MaterialShapes.Cookie9Sided,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            tr("MAQAM OF THE DAY", "مقام اليوم"),
                            style = QType.caption,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.72f),
                        )
                        Text(
                            daily.displayName() + if (AppLang.isArabic) "" else " · ${daily.arabic}",
                            style = QType.wide(22.sp),
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            daily.localMood(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.78f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TonalPill(
                        text = tr("Listen", "استمع"),
                        onClick = {
                            val dailyNotes = Theory.scaleNotes(daily, notation = prefs.notation, a4 = prefs.a4.toDouble())
                            tones.playScale(dailyNotes.map { it.midi }, bpm = 76)
                            onMessage(tr("Playing %s", "عزف %s", daily.displayName()))
                        },
                        icon = "play_arrow",
                        container = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.12f),
                        content = MaterialTheme.colorScheme.onTertiaryContainer,
                        height = 42.dp,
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
                Ornament(
                    shape = MaterialShapes.Cookie12Sided,
                    size = 340.dp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    alignment = Alignment.TopEnd,
                    x = 130.dp,
                    y = (-140).dp,
                    alpha = 0.10f,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            tr("ARABIC MAQAM", "المقام العربي"),
                            style = QType.caption,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                        )
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                "${Theory.maqams.size}",
                                style = QType.digits(56.sp),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                tr("maqams", "مقاماً"),
                                style = QType.title(20.sp),
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
                            )
                        }
                        Text(
                            tr(
                                "Jins-built scales from the Rast, Sikah, Hijaz and more — with the mandal map for each.",
                                "سلالم مبنيّة من الأجناس: الراست والسيكاه والحجاز وغيرها — مع خريطة المندلات لكل مقام."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TagPill(
                                text = tr("%d Western scales", "%d سلماً غربياً", Theory.westernScales.size),
                                container = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f),
                                content = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            TagPill(
                                text = tr("%d mandals", "%d مندلاً", Theory.mandalTotal),
                                container = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f),
                                content = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    ShapeIcon(
                        icon = "music_note",
                        size = 64.dp,
                        iconSize = 32.dp,
                        containerColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f),
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = MaterialShapes.Cookie9Sided,
                        filled = true,
                    )
                }
            }
        }

        item {
            SearchField(
                value = query,
                onValueChange = onQuery,
                placeholder = tr("Search maqam, scale, or mood", "ابحث عن مقام أو سلّم أو طابع"),
                leadingIcon = "search",
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    Triple("All", tr("All", "الكل"), "grid_view"),
                    Triple("Maqams", tr("Maqams", "مقامات"), "auto_awesome"),
                    Triple("Western", tr("Western", "غربية"), "piano"),
                ).forEach { (value, label, icon) ->
                    FilterPill(
                        label = label,
                        selected = category == value,
                        onClick = { onCategory(value) },
                        icon = icon,
                    )
                }
            }
        }

        grouped.forEach { (family, scales) ->
            item(key = "family-$family") {
                val familyName = scales.first().localFamily()
                GroupHeader(familyName)
            }
            item(key = "group-$family") {
                CardGroup {
                    scales.forEach { scale ->
                        ScaleRow(
                            scale = scale,
                            selected = scale.id == selectedId,
                            onClick = { onPick(scale.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScaleRow(scale: Theory.ScaleDef, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) cs.secondaryContainer else cs.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(if (scale.maqam) cs.primaryContainer else cs.tertiaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (scale.maqam) "م" else "W",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (scale.maqam) cs.onPrimaryContainer else cs.onTertiaryContainer,
            )
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = scale.displayName(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) cs.onSecondaryContainer else cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                val secondary = scale.secondaryName()
                if (secondary.isNotBlank()) {
                    Text(
                        text = "  $secondary",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selected) cs.onSecondaryContainer.copy(alpha = 0.75f) else cs.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            Text(
                text = "${scale.localKind()} · ${scale.localMood()}",
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) cs.onSecondaryContainer.copy(alpha = 0.8f) else cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(6.dp))
        Symbol(
            "chevron_right",
            size = 20.dp,
            color = if (selected) cs.onSecondaryContainer else cs.onSurfaceVariant,
        )
    }
}

@Composable
private fun MaqamDetailPage(
    prefs: QanunPrefs,
    tones: TonePlayer,
    selected: Theory.ScaleDef,
    notes: List<Theory.ScaleNote>,
    levers: Map<String, Double>,
    lifted: Map<Int, Int>,
    liftedCount: Int,
    highlighted: Set<Double>,
    selectedCourse: Int,
    selectedFret: Double?,
    selectedTabIndex: Int,
    rootPc: Double,
    leverOverrides: Map<Int, Int>?,
    activeJins: Int,
    onSelectCourse: (Int) -> Unit,
    onSelectFret: (Double?) -> Unit,
    onSelectTab: (Int) -> Unit,
    onRootPc: (Double) -> Unit,
    onLeverOverrides: (Map<Int, Int>?) -> Unit,
    onActiveJins: (Int) -> Unit,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val instrument = prefs.instrument
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var tabPlaying by remember(selected.id) { mutableStateOf(false) }
    var tabJob by remember(selected.id) { mutableStateOf<Job?>(null) }
    val guitarStrings = remember(prefs.guitarTuning) { Extras.guitarStrings(prefs) }
    val oudStrings = remember(prefs.oudTuning) { Extras.oudStrings(prefs) }
    val effectiveLifted = leverOverrides ?: lifted
    val effectiveLevers = remember(leverOverrides, levers) {
        if (leverOverrides == null) levers
        else Theory.letterNames.associateWith { letter ->
            val course = Theory.qanunStrings.firstOrNull { it.letter == letter }
            val pulled = course?.let { leverOverrides[it.index] } ?: Theory.NATURAL_PULLED
            (pulled - Theory.NATURAL_PULLED) * 0.5
        }
    }
    val jinsSlice = if (activeJins in 0..1) Extras.jinsNotes(selected, notes, activeJins == 1) else emptyList()
    val mapHighlight = when {
        leverOverrides != null -> Theory.qanunStrings.map {
            (((Theory.soundingMidi(it, effectiveLevers) % 12.0) + 12.0) % 12.0)
        }.toSet()
        jinsSlice.isNotEmpty() -> jinsSlice.map { ((it.midi % 12.0) + 12.0) % 12.0 }.toSet()
        else -> highlighted
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 132.dp),
    ) {
        BackPill(
            text = tr("All maqams & scales", "كل المقامات والسلالم"),
            onClick = {
                tabJob?.cancel()
                tabPlaying = false
                tones.stop()
                onBack()
            },
        )
        Spacer(Modifier.height(12.dp))

        ExpressiveCard(
            color = cs.primaryContainer,
            contentColor = cs.onPrimaryContainer,
            radius = 32.dp,
        ) {
            Ornament(
                shape = MaterialShapes.Cookie9Sided,
                size = 260.dp,
                color = cs.onPrimaryContainer,
                alignment = Alignment.TopEnd,
                x = 110.dp,
                y = (-110).dp,
                alpha = 0.08f,
            )
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${selected.localKind()} · ${selected.localFamily()}",
                            style = QType.caption,
                            color = cs.onPrimaryContainer.copy(alpha = 0.75f),
                        )
                        Text(
                            text = selected.displayName(),
                            style = QType.xwide(if (AppLang.isArabic) 36.sp else 40.sp),
                            color = cs.onPrimaryContainer,
                        )
                        val secondary = selected.secondaryName()
                        if (secondary.isNotBlank()) {
                            Text(
                                text = secondary,
                                style = MaterialTheme.typography.titleLarge,
                                color = cs.onPrimaryContainer.copy(alpha = 0.72f),
                            )
                        } else {
                            Text(
                                text = selected.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onPrimaryContainer.copy(alpha = 0.72f),
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    ShapeIcon(
                        icon = "music_note",
                        size = 56.dp,
                        iconSize = 28.dp,
                        containerColor = cs.onPrimaryContainer.copy(alpha = 0.14f),
                        contentColor = cs.onPrimaryContainer,
                        shape = MaterialShapes.Cookie9Sided,
                        filled = true,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    selected.localMood(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = cs.onPrimaryContainer,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    selected.localDescription(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onPrimaryContainer.copy(alpha = 0.86f),
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    TagPill(
                        text = tr(
                            "Root %s", "القرار %s",
                            rootLabel(rootPc, prefs.notation),
                        ),
                        container = cs.onPrimaryContainer.copy(alpha = 0.14f),
                        content = cs.onPrimaryContainer,
                    )
                    TagPill(
                        text = Theory.scaleFormula(selected),
                        container = cs.onPrimaryContainer.copy(alpha = 0.14f),
                        content = cs.onPrimaryContainer,
                    )
                    TagPill(
                        text = if (selected.maqam) tr("Arabic maqam", "مقام عربي") else tr("Western scale", "سلّم غربي"),
                        container = cs.onPrimaryContainer.copy(alpha = 0.14f),
                        content = cs.onPrimaryContainer,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        InfoCard {
            Column {
                SectionHeading(
                    title = tr("Root / key", "القرار / المفتاح"),
                    subtitle = tr(
                        "Transpose the maqam to another root",
                        "انقل المقام إلى قرار آخر",
                    ),
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Extras.rootOptions.forEach { option ->
                        FilterPill(
                            label = Extras.rootName(option, prefs.notation),
                            selected = abs(rootPc - option) < 0.01,
                            onClick = { onRootPc(option) },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        InfoCard {
            Column {
                SectionHeading(
                    title = tr("Scale notes", "درجات السلّم"),
                    subtitle = tr("Tap a note to hear it", "اضغط على نغمة لسماعها"),
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    notes.forEach { note ->
                        val last = note.degree == notes.size
                        Surface(
                            onClick = {
                                tones.playTone(note.midi, 850)
                                onMessage("${note.fullName} · ${Theory.formatHz(note.frequency)}")
                            },
                            color = if (last) cs.secondaryContainer else cs.surfaceContainerHigh,
                            contentColor = if (last) cs.onSecondaryContainer else cs.onSurface,
                            shape = RoundedCornerShape(20.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    note.fullName,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    roman(note.degree),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LocalContentColorAlpha(),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledPill(
                        text = tr("Play scale", "شغّل السلّم"),
                        onClick = {
                            tones.playScale(notes.map { it.midi }, bpm = 74)
                            onMessage(tr("Playing %s", "عزف %s", selected.displayName()))
                        },
                        icon = "play_arrow",
                    )
                    TonalPill(
                        text = tr("Sayr phrase", "جملة سير"),
                        onClick = {
                            val seq = Extras.sayrSequence(selected, notes)
                            tones.playSequence(seq, bpm = 72, gapFactor = 0.94, volume = 0.25f)
                            onMessage(tr("Sayr · %s", "سير · %s", selected.displayName()))
                        },
                        icon = "auto_awesome",
                        container = cs.secondaryContainer,
                        content = cs.onSecondaryContainer,
                    )
                    TagPill(
                        text = tr("%d notes", "%d نغمات", notes.size),
                        container = cs.tertiaryContainer,
                        content = cs.onTertiaryContainer,
                    )
                }
            }
        }

        if (selected.jins.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            InfoCard {
                Column {
                    SectionHeading(
                        title = tr("Ajnas", "الأجناس"),
                        subtitle = tr(
                            "Lower jins on the tonic, upper jins on the ghammāz",
                            "الجنس السفلي على القرار والعلوي على الغمّاز",
                        ),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        selected.localJins().forEachIndexed { index, jins ->
                            val isActive = activeJins == index
                            Surface(
                                onClick = {
                                    val next = if (isActive) -1 else index
                                    onActiveJins(next)
                                    val slice = Extras.jinsNotes(selected, notes, index == 1)
                                    if (slice.isNotEmpty()) {
                                        tones.playSequence(
                                            Extras.jinsSequence(selected, notes, index == 1),
                                            bpm = 78, gapFactor = 0.94, volume = 0.26f,
                                        )
                                    }
                                    onMessage(jins)
                                },
                                color = when {
                                    isActive -> cs.primary
                                    index == 0 -> cs.secondaryContainer
                                    else -> cs.tertiaryContainer
                                },
                                contentColor = when {
                                    isActive -> cs.onPrimary
                                    index == 0 -> cs.onSecondaryContainer
                                    else -> cs.onTertiaryContainer
                                },
                                shape = CircleShape,
                            ) {
                                Text(
                                    jins,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        SectionHeading(
            title = when (instrument) {
                Theory.Instrument.QANUN -> tr("Qanun mandal map", "خريطة مندلات القانون")
                Theory.Instrument.OUD -> tr("Oud fingerboard · test", "لوحة أنامل العود · تجريبي")
                Theory.Instrument.GUITAR -> tr("Guitar tab · test", "تاب الجيتار · تجريبي")
            },
            subtitle = when (instrument) {
                Theory.Instrument.QANUN -> tr(
                    "%d of %d pulled · %s%s",
                    "%d من %d مسحوباً · %s%s",
                    effectiveLifted.values.sum(), Theory.mandalTotal, Theory.leverCaption(effectiveLevers),
                    if (leverOverrides != null) tr(" · manual", " · يدوي") else "",
                )
                Theory.Instrument.OUD -> tr(
                    "Fretless map · hollow dots are quarter tones between frets",
                    "خريطة بلا دساتين · النقاط المجوّفة أرباع أصوات بين المواضع"
                )
                Theory.Instrument.GUITAR -> tr(
                    "Standard tuning E A D G B E · ½ marks a quarter-tone bend between frets",
                    "دوزان قياسي E A D G B E · ½ تعني ربع صوت منحنٍ بين الدساتين"
                )
            },
        )
        Spacer(Modifier.height(8.dp))
        when (instrument) {
            Theory.Instrument.QANUN -> Column {
                QanunDiagram(
                    lifted = effectiveLifted,
                    leverStates = effectiveLevers,
                    highlightPitchClasses = mapHighlight,
                    selectedIndex = selectedCourse,
                    notation = prefs.notation,
                    onPlay = { index ->
                        onSelectCourse(index)
                        val course = Theory.qanunStrings[index]
                        val sounding = Theory.soundingMidi(course, effectiveLevers)
                        tones.playTone(sounding, 780)
                        val alter = effectiveLevers[course.letter.uppercase()] ?: 0.0
                        onMessage(
                            "${Theory.noteLabel(course.letter, alter, prefs.notation)}${course.octave} · ${Theory.formatHz(
                                Theory.frequencyForMidi(sounding, prefs.a4.toDouble())
                            )}"
                        )
                    },
                    onMandalTap = { courseIndex, dotIndex ->
                        val course = Theory.qanunStrings[courseIndex]
                        val current = effectiveLifted[courseIndex] ?: Theory.NATURAL_PULLED
                        val isPulled = dotIndex >= course.mandals - current
                        val newPulled = if (isPulled) {
                            (course.mandals - dotIndex - 1).coerceAtLeast(0)
                        } else {
                            (course.mandals - dotIndex).coerceAtMost(course.mandals)
                        }
                        val next = effectiveLifted.toMutableMap().apply { put(courseIndex, newPulled) }
                        onLeverOverrides(next)
                    },
                )
                if (leverOverrides != null) {
                    Spacer(Modifier.height(8.dp))
                    val matches = remember(effectiveLevers) { Extras.matchScalesForLevers(effectiveLevers) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (matches.isEmpty()) tr("Custom tuning", "دوزان مخصص")
                                else tr(
                                    "Matches · %s",
                                    "يطابق · %s",
                                    matches.take(4).joinToString(" · ") { it.displayName() },
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.primary,
                            )
                            Text(
                                Theory.leverCaption(effectiveLevers),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                        TonalPill(
                            text = tr("Reset", "إعادة"),
                            onClick = { onLeverOverrides(null) },
                            icon = "restart_alt",
                            container = cs.surfaceContainerHigh,
                            content = cs.onSurface,
                        )
                    }
                }
            }
            Theory.Instrument.OUD -> InfoCard(container = cs.surfaceContainerLow) {
                Column {
                    FretboardDiagram(
                        instrument = instrument,
                        highlightPitchClasses = mapHighlight,
                        openStrings = oudStrings,
                        onPlay = { midi ->
                            onSelectFret(midi)
                            tones.playTone(midi, 800)
                            onMessage(
                                "${fractionalNoteLabel(midi, prefs.notation)} · ${
                                    Theory.formatHz(Theory.frequencyForMidi(midi, prefs.a4.toDouble()))
                                }"
                            )
                        },
                    )
                    selectedFret?.let { fret ->
                        Text(
                            tr(
                                "Last note: %s · %s",
                                "آخر نغمة: %s · %s",
                                fractionalNoteLabel(fret, prefs.notation),
                                Theory.formatHz(Theory.frequencyForMidi(fret, prefs.a4.toDouble())),
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.primary,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
            Theory.Instrument.GUITAR -> InfoCard(container = cs.surfaceContainerLow) {
                Column {
                    GuitarTab(
                        notes = notes,
                        strings = guitarStrings,
                        capo = prefs.guitarCapo,
                        selectedIndex = selectedTabIndex,
                        onPlay = { index, tabNote ->
                            onSelectTab(index)
                            onSelectFret(tabNote.midi)
                            tones.playTone(tabNote.midi, 800)
                            onMessage(
                                tr(
                                    "%s · string %s, fret %s · %s",
                                    "%s · وتر %s، الدسّانة %s · %s",
                                    fractionalNoteLabel(tabNote.midi, prefs.notation),
                                    tabNote.stringLabel,
                                    guitarFretLabel(tabNote.fret),
                                    Theory.formatHz(Theory.frequencyForMidi(tabNote.midi, prefs.a4.toDouble())),
                                )
                            )
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                    TonalPill(
                        text = if (tabPlaying) tr("Stop tab", "أوقف التاب") else tr("Play tab", "شغّل التاب"),
                        onClick = {
                            if (tabPlaying) {
                                tabJob?.cancel()
                                tabPlaying = false
                                tones.stop()
                            } else {
                                tabJob?.cancel()
                                tabPlaying = true
                                tabJob = scope.launch {
                                    for (i in notes.indices) {
                                        onSelectTab(i)
                                        onSelectFret(notes[i].midi)
                                        tones.playTone(notes[i].midi, 420, 0.26f)
                                        delay(430)
                                    }
                                    tabPlaying = false
                                }
                            }
                        },
                        icon = if (tabPlaying) "stop" else "play_arrow",
                        container = cs.secondaryContainer,
                        content = cs.onSecondaryContainer,
                    )
                    selectedFret?.let { pitch ->
                        val pos = guitarTabPositionFor(pitch, guitarStrings, prefs.guitarCapo)
                        Text(
                            tr(
                                "Last note: %s · string %s, fret %s · %s",
                                "آخر نغمة: %s · وتر %s، الدسّانة %s · %s",
                                fractionalNoteLabel(pitch, prefs.notation),
                                pos.stringLabel,
                                guitarFretLabel(pos.fret),
                                Theory.formatHz(Theory.frequencyForMidi(pitch, prefs.a4.toDouble())),
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.primary,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }
        if (instrument == Theory.Instrument.GUITAR) {
            val chords = remember(notes) { Extras.suggestedChords(notes) }
            if (chords.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                InfoCard {
                    Column {
                        SectionHeading(
                            title = tr("Chord ideas · test", "أفكار كوردات · تجريبي"),
                            subtitle = tr(
                                "Triads built from this scale — tap to hear",
                                "ثلاثيات مبنية من هذا السلّم — اضغط للاستماع",
                            ),
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            chords.forEach { chord ->
                                TonalPill(
                                    text = chord.label,
                                    onClick = {
                                        tones.playChord(chord.midis, 1400, 0.26f)
                                        onMessage(chord.label)
                                    },
                                    container = cs.surfaceContainerHigh,
                                    content = cs.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = when (instrument) {
                Theory.Instrument.QANUN -> tr(
                    "The qanun is referenced to C major — every course has four mandals and rests with two pulled (52 in all). Each quarter-tone alteration moves one mandal, and pulled levers light from the outer end, the far-left mandal always last. Tap a string to hear it, or tap a mandal lever to move it and identify the resulting tuning.",
                    "القانون مرجعُه دو الكبير — لكل مجموعة أربعة مندلات ترتاح على اثنين مسحوبين (52 في المجموع). كل تغيير بربع الصوت يحرّك مندلاً واحداً، والمندلات المسحوبة تضيء من الطرف الخارجي واليسرى أبعدها دائماً. اضغط على أي وتر لسماعه، أو على أي مندل لتحريكه ومعرفة الدوزان الناتج."
                )
                Theory.Instrument.OUD -> tr(
                    "Oud test map: the tuning is chosen in Settings → Instrument. The oud is fretless, so quarter-tone degrees sit halfway between the semitone positions as hollow dots. Tap any dot to hear it.",
                    "خريطة العود التجريبية: يُختار الدوزان من الإعدادات ← الآلة. العود بلا دساتين، لذا تقع درجات ربع الصوت في منتصف المسافة بين المواضع بنقاط مجوّفة. اضغط على أي نقطة لسماعها."
                )
                Theory.Instrument.GUITAR -> tr(
                    "Guitar tab (test): tuning and capo are chosen in Settings → Instrument, highest string on top. Each number is the fret to play on that string; ½ marks a quarter-tone between frets (bend or slide the note), so Arabic maqam quarter tones stay readable on the 12-TET guitar. Tap a number to hear it.",
                    "تاب الجيتار (تجريبي): يُختار الدوزان والكابو من الإعدادات ← الآلة، والوتر الأعلى في الأعلى. كل رقم هو الدسّانة التي تُعزف على ذلك الوتر؛ و½ تعني ربع صوت بين الدساتين (كسر أو انزلاق للنغمة)، لتبقى أرباع أصوات المقامات العربية مقروءة على الجيتار ذي الاثني عشر نصف تون. اضغط على أي رقم لسماعه."
                )
            },
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant,
        )
    }
}

/** A small helper so the roman numeral stays readable on both containers. */
@Composable
private fun LocalContentColorAlpha(): Color =
    androidx.compose.material3.LocalContentColor.current.copy(alpha = 0.7f)

private fun rootLabel(rootPc: Double, notation: String): String {
    val spelling = Theory.rootSpelling(rootPc)
    return Theory.noteLabel(spelling.first, spelling.second, notation)
}

private fun roman(degree: Int): String =
    listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII").getOrElse(degree - 1) { "$degree" }

/** Quarter-tone aware note label for fingerboard playback, e.g. E½♭4. */
private fun fractionalNoteLabel(midi: Double, notation: String): String {
    val base = floor(midi + 0.0001).toInt()
    val frac = midi - base
    val (letter, alter, octave) = Theory.spellMidi(base)
    return Theory.noteLabel(letter, alter + frac, notation) + octave
}
