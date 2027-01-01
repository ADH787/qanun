@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.qanunnative.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qanunnative.app.BuildConfig
import com.qanunnative.app.data.BackupManager
import com.qanunnative.app.data.Extras
import com.qanunnative.app.data.QanunPrefs
import com.qanunnative.app.data.ThemeMode
import com.qanunnative.app.data.Theory
import com.qanunnative.app.i18n.AppLang
import com.qanunnative.app.i18n.ltr
import com.qanunnative.app.i18n.tr
import com.qanunnative.app.ui.components.ToolRow
import com.qanunnative.app.widget.MaqamWidgetProvider
import com.qanunnative.app.ui.components.BackPill
import com.qanunnative.app.ui.components.CardGroup
import com.qanunnative.app.ui.components.FilterPill
import com.qanunnative.app.ui.components.GroupHeader
import com.qanunnative.app.ui.components.PageHeader
import com.qanunnative.app.ui.components.ShapeIcon
import com.qanunnative.app.ui.components.SwitchRow
import com.qanunnative.app.ui.components.TagPill
import com.qanunnative.app.ui.components.TonalPill
import com.qanunnative.app.ui.theme.QType
import com.qanunnative.app.ui.theme.Symbol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(prefs: QanunPrefs, onBack: () -> Unit, onMessage: (String) -> Unit) {
    var glossaryOpen by rememberSaveable { mutableStateOf(false) }
    if (glossaryOpen) {
        GlossaryScreen(onBack = { glossaryOpen = false })
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) { BackupManager.backup(context, uri) }
                onMessage(
                    result.fold(
                        onSuccess = { tr("Backed up %d items", "نُسخ %d عنصراً احتياطياً", it) },
                        onFailure = { tr("Backup failed: %s", "فشل النسخ الاحتياطي: %s", it.message ?: "") },
                    )
                )
            }
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) { BackupManager.restore(context, uri, prefs) }
                result.onSuccess { MaqamWidgetProvider.refresh(context) }
                onMessage(
                    result.fold(
                        onSuccess = { tr("Restored %d items", "استُعيد %d عنصراً", it) },
                        onFailure = { tr("Restore failed: %s", "فشل الاستعادة: %s", it.message ?: "") },
                    )
                )
            }
        }
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                BackPill(text = tr("Back", "رجوع"), onClick = onBack)
            }
        }
        item {
            PageHeader(
                title = tr("Settings", "الإعدادات"),
            )
        }

        // Language
        item { GroupHeader(tr("Language", "اللغة"), Modifier.padding(top = 0.dp)) }
        item {
            SettingsCard {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        Triple("system", tr("System", "حسب النظام"), "language"),
                        Triple("en", "English", "language"),
                        Triple("ar", "العربية", "language"),
                    ).forEach { (value, label, icon) ->
                        FilterPill(
                            label = label,
                            selected = prefs.language == value,
                            onClick = { prefs.updateLanguage(value) },
                            icon = icon,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    tr(
                        "Arabic switches the whole app to right-to-left in Marhey, with every screen and music description translated.",
                        "تختار العربية اتجاهاً من اليمين إلى اليسار لواجهة كلها بخط مرحى، مع ترجمة كل الشاشات وشروح المقامات."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Instrument (oud & guitar are new, marked test)
        item { GroupHeader(tr("Instrument", "الآلة")) }
        item {
            SettingsCard {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Theory.Instrument.entries.forEach { instrument ->
                        FilterPill(
                            label = if (instrument.isTest) {
                                tr("${instrument.displayName()} · test", "${instrument.displayName()} · تجريبي")
                            } else instrument.displayName(),
                            selected = prefs.instrument == instrument,
                            onClick = { prefs.updateInstrument(instrument) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (prefs.instrument.isTest) {
                        TagPill(
                            text = tr("Test feature", "ميزة تجريبية"),
                            container = MaterialTheme.colorScheme.tertiaryContainer,
                            content = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = when (prefs.instrument) {
                            Theory.Instrument.QANUN -> tr(
                                "26 courses, 104 mandals. The tuner lists every course and Maqams shows the mandal map.",
                                "26 مجموعة وترية و104 مندلات. يعرض الدوزان كل الأوتار، وتعرض المقامات خريطة المندلات."
                            )
                            Theory.Instrument.OUD -> tr(
                                "C2 F2 A2 D3 G3 C4. Adds the oud's open strings to the tuner and a quarter-tone fingerboard map (hollow dots between frets) in Maqams.",
                                "دو2 فا2 لا2 ري3 صول3 دو4. يضيف أوتار العود إلى الدوزان وخريطة لوحة أنامل بربع الصوت (نقاط مجوّفة بين الدساتين) في المقامات."
                            )
                            Theory.Instrument.GUITAR -> tr(
                                "Standard E2 A2 D3 G3 B3 E4. Adds guitar open strings to the tuner and a guitar tablature map in Maqams (½ marks quarter-tone bends).",
                                "قياسي: مي2 لا2 ري3 صول3 سي3 مي4. يضيف أوتار الجيتار إلى الدوزان وخريطة تابلاتير في المقامات (½ تعني ربع صوت منحنٍ)."
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (prefs.instrument == Theory.Instrument.OUD) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        tr("Oud tuning", "دوزان العود"),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Extras.oudTunings.forEach { preset ->
                            FilterPill(
                                label = preset.displayName(),
                                selected = prefs.oudTuning == preset.id,
                                onClick = { prefs.updateOudTuning(preset.id) },
                            )
                        }
                    }
                }
                if (prefs.instrument == Theory.Instrument.GUITAR) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        tr("Guitar tuning", "دوزان الجيتار"),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Extras.guitarTunings.forEach { preset ->
                            FilterPill(
                                label = preset.displayName(),
                                selected = prefs.guitarTuning == preset.id,
                                onClick = { prefs.updateGuitarTuning(preset.id) },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        tr("Capo · fret %d", "الكابو · الدسّانة %d", prefs.guitarCapo),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = prefs.guitarCapo.toFloat(),
                        onValueChange = { prefs.updateGuitarCapo(it.roundToInt()) },
                        valueRange = 0f..7f,
                        steps = 6,
                    )
                }
            }
        }

        // Practice: play-answer microphone sensitivity
        item { GroupHeader(tr("Practice", "التدريب")) }
        item {
            SettingsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            tr("Play-answer sensitivity", "حساسية «اعزف الجواب»"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            tr(
                                "How readily flashcards accept microphone input when you play the answer.",
                                "مدى تقبّل البطاقات لصوت الميكروفون عندما تعزف الجواب."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "${prefs.micSensitivity.roundToInt()}%",
                        style = QType.digits(24.sp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = prefs.micSensitivity,
                    onValueChange = { prefs.updateMicSensitivity(it) },
                    valueRange = 0f..100f,
                    steps = 19,
                )
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("Strict · low", "صارمة · منخفضة"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(tr("Loose · high", "متسامحة · عالية"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    tr(
                        "Higher values accept softer, noisier notes and answer after a shorter hold. Lower values require a clearer, longer-held pitch.",
                        "القيم الأعلى تقبل نغمات أهدأ وأكثر ضجيجاً وتجيب بعد ثبات أقصر. القيم الأدنى تتطلب طبقة أوضح وأطول ثباتاً."
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SettingsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            tr("Daily practice goal", "هدف التدريب اليومي"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            tr(
                                "Answered cards, ear questions and dictation per day",
                                "أسئلة البطاقات والسمع والإملاء المُجابة يومياً",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "${prefs.dailyCount}/${prefs.dailyGoal}",
                        style = QType.digits(22.sp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(5, 10, 15, 20, 30, 50).forEach { goal ->
                        FilterPill(
                            label = "$goal",
                            selected = prefs.dailyGoal == goal,
                            onClick = { prefs.updateDailyGoal(goal) },
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    tr(
                        "Current streak: %d day(s)",
                        "التتابع الحالي: %d يوم",
                        prefs.dailyStreak,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Notation
        item { GroupHeader(tr("Notation", "التدوين")) }
        item {
            SettingsCard {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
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
            }
        }

        // Tuning reference
        item { GroupHeader(tr("Tuning reference", "مرجع الدوزان")) }
        item {
            SettingsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            ltr("A4 = ${prefs.a4.roundToInt()} Hz"),
                            style = QType.digits(30.sp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            tr("Reference pitch for tuner, tones and notation", "طبقة المرجع للدوزان والنغمات والتدوين"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TonalPill(
                        text = ltr("440 Hz"),
                        onClick = { prefs.updateA4(440f) },
                        container = MaterialTheme.colorScheme.surfaceContainerHigh,
                        content = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Slider(
                    value = prefs.a4,
                    onValueChange = { prefs.updateA4(it) },
                    valueRange = 415f..466f,
                    steps = 50,
                )
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("415", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("440", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("466", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Appearance
        item { GroupHeader(tr("Appearance", "المظهر")) }
        item {
            SettingsCard {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        ThemeMode.SYSTEM to tr("System", "حسب النظام"),
                        ThemeMode.LIGHT to tr("Light", "فاتح"),
                        ThemeMode.DARK to tr("Dark", "داكن"),
                        ThemeMode.AMOLED to "AMOLED",
                    ).forEach { (value, label) ->
                        FilterPill(
                            label = label,
                            selected = prefs.themeMode == value,
                            onClick = { prefs.updateThemeMode(value) },
                        )
                    }
                }
                if (prefs.themeMode == ThemeMode.AMOLED) {
                    Text(
                        tr(
                            "Pure black surfaces · Material You accents stay dynamic",
                            "أسطح سوداء تماماً · تبقى ألوان Material You ديناميكية"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
        item {
            SettingsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            tr("Font size", "حجم الخط"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            tr("Scales the whole interface text", "يغيّر حجم نص الواجهة كله"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "${(prefs.fontScale * 100).roundToInt()}%",
                        style = QType.digits(22.sp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = prefs.fontScale,
                    onValueChange = { prefs.updateFontScale(it) },
                    valueRange = 0.85f..1.3f,
                    steps = 8,
                )
            }
        }
        item {
            CardGroup {
                SwitchRow(
                    title = "Material You",
                    summary = tr(
                        "Use the wallpaper palette on Android 12 and newer",
                        "استخدم لوحة ألوان الخلفية على أندرويد 12 وما بعده"
                    ),
                    icon = "palette",
                    checked = prefs.dynamicColor,
                    onCheckedChange = { prefs.updateDynamicColor(it) },
                )
            }
        }

        // Glossary + Backup
        item { GroupHeader(tr("Reference & data", "المرجع والبيانات")) }
        item {
            CardGroup {
                ToolRow(
                    title = tr("Arabic music glossary", "معجم الموسيقى العربية"),
                    summary = tr(
                        "Maqam, jins, ghammāz, mandal, sayr and more",
                        "المقام والجنس والغمّاز والمندل والسير وغيرها",
                    ),
                    icon = "menu_book",
                    onClick = { glossaryOpen = true },
                )
            }
        }
        item {
            SettingsCard {
                Text(
                    tr("Backup & restore", "النسخ الاحتياطي والاستعادة"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    tr(
                        "Export settings, saved scores and recordings as a zip; restore them on this or another device.",
                        "صدّر الإعدادات والنوتات المحفوظة والتسجيلات في ملف مضغوط؛ واستعدها على هذا الجهاز أو جهاز آخر.",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TonalPill(
                        text = tr("Back up", "نسخ احتياطي"),
                        onClick = { backupLauncher.launch("qanun-backup-${System.currentTimeMillis() / 1000}.zip") },
                        icon = "download",
                        container = MaterialTheme.colorScheme.primaryContainer,
                        content = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    TonalPill(
                        text = tr("Restore", "استعادة"),
                        onClick = { restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                        icon = "upload",
                        container = MaterialTheme.colorScheme.secondaryContainer,
                        content = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }

        // About
        item { GroupHeader(tr("About", "حول التطبيق")) }
        item {
            SettingsCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ShapeIcon(
                        icon = "music_note",
                        size = 52.dp,
                        iconSize = 26.dp,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        filled = true,
                    )
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            tr("Qanun", "قانون"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            tr("Version %s · Material 3 Expressive", "الإصدار %s · Material 3 Expressive", BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    tr(
                        "Tuner, metronome, maqam theory, sheet library and ear training for the qanun — with experimental oud and guitar maps.",
                        "دوزان وإيقاع ونظرية مقامات ومكتبة نوتات وتدريب سمعي للقانون — مع خرائط تجريبية للعود والجيتار."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    tr(
                        "Microphone audio is analysed on-device and never uploaded. Recordings stay in the app's private storage.",
                        "يُحلَّل صوت الميكروفون على الجهاز ولا يُرفع أبداً. تبقى التسجيلات في مساحة التطبيق الخاصة."
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    tr(
                        "Fonts: Google Sans Flex and Marhey — SIL Open Font License 1.1.",
                        "الخطوط: Google Sans Flex وMarhey — رخصة الخطوط المفتوحة SIL 1.1."
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(16.dp),
        content = content,
    )
}
