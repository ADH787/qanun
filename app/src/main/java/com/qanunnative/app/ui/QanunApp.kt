@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.qanunnative.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.qanunnative.app.audio.AppAudio
import com.qanunnative.app.data.QanunPrefs
import com.qanunnative.app.data.ThemeMode
import com.qanunnative.app.i18n.AppLang
import com.qanunnative.app.i18n.tr
import com.qanunnative.app.ui.screens.LibraryScreen
import com.qanunnative.app.ui.screens.MaqamsScreen
import com.qanunnative.app.ui.screens.MetronomeScreen
import com.qanunnative.app.ui.screens.PracticeScreen
import com.qanunnative.app.ui.screens.SettingsScreen
import com.qanunnative.app.ui.screens.TunerScreen
import com.qanunnative.app.ui.theme.QanunTheme
import com.qanunnative.app.ui.theme.Symbol
import kotlinx.coroutines.launch
import java.util.Locale

private enum class QanunTab(val icon: String) {
    TUNER("tune"),
    METRONOME("timer"),
    MAQAMS("music_note"),
    LIBRARY("menu_book"),
    PRACTICE("school");

    /** Short label for the bottom pill bar. */
    fun navLabel(): String = when (this) {
        TUNER -> tr("Tuner", "الدوزان")
        METRONOME -> tr("Tempo", "الإيقاع")
        MAQAMS -> tr("Maqams", "المقامات")
        LIBRARY -> tr("Library", "المكتبة")
        PRACTICE -> tr("Practice", "التدريب")
    }
}

@Composable
fun QanunApp() {
    val context = LocalContext.current
    val prefs = remember { QanunPrefs(context) }
    val systemDark = isSystemInDarkTheme()
    val dark = when (prefs.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val amoled = prefs.themeMode == ThemeMode.AMOLED
    val systemArabic = Locale.getDefault().language == "ar"
    val arabic = when (prefs.language) {
        "ar" -> true
        "en" -> false
        else -> systemArabic
    }
    SideEffect {
        AppLang.set(if (arabic) "ar" else "en")
    }
    val view = LocalView.current
    SideEffect {
        val window = context.findActivity()?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    QanunTheme(
        darkTheme = dark,
        dynamicColor = prefs.dynamicColor,
        amoled = amoled,
        arabic = arabic,
    ) {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (arabic) LayoutDirection.Rtl else LayoutDirection.Ltr,
        ) {
            val audio = remember(context) { AppAudio(context) }
            val scope = rememberCoroutineScope()
            var tabName by rememberSaveable { mutableStateOf(QanunTab.TUNER.name) }
            var stopSignal by remember { mutableIntStateOf(0) }
            var settingsOpen by rememberSaveable { mutableStateOf(false) }
            val snackbar = remember { SnackbarHostState() }
            val showMessage: (String) -> Unit = { message ->
                scope.launch { snackbar.showSnackbar(message) }
            }

            val tabs = QanunTab.entries
            val pagerState = rememberPagerState(
                initialPage = runCatching { QanunTab.valueOf(tabName).ordinal }.getOrDefault(0),
                pageCount = { tabs.size },
            )

            LaunchedEffect(pagerState.settledPage) {
                val item = tabs[pagerState.settledPage]
                if (item.name != tabName) {
                    audio.stopAll()
                    tabName = item.name
                }
            }

            DisposableEffect(audio) {
                onDispose { audio.release() }
            }
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_STOP) {
                        audio.stopAll()
                        stopSignal++
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            BackHandler(enabled = settingsOpen) { settingsOpen = false }

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = {
                    if (!settingsOpen) {
                        BottomPillBar(
                            tabs = tabs,
                            selected = pagerState.settledPage,
                            onSelect = { index ->
                                scope.launch { pagerState.animateScrollToPage(index) }
                            },
                        )
                    }
                },
            ) { innerPadding ->
                if (settingsOpen) {
                    Box(Modifier.padding(innerPadding).fillMaxSize()) {
                        SettingsScreen(prefs = prefs, onBack = { settingsOpen = false })
                    }
                } else {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.padding(innerPadding).fillMaxSize(),
                        beyondViewportPageCount = 0,
                        key = { it },
                    ) { page ->
                        val openSettings = { settingsOpen = true }
                        when (tabs[page]) {
                            QanunTab.TUNER -> TunerScreen(prefs, audio.tones, stopSignal, showMessage, openSettings)
                            QanunTab.METRONOME -> MetronomeScreen(audio.metronome, stopSignal, showMessage, openSettings)
                            QanunTab.MAQAMS -> MaqamsScreen(prefs, audio.tones, stopSignal, showMessage, openSettings)
                            QanunTab.LIBRARY -> LibraryScreen(prefs, audio.tones, stopSignal, showMessage, openSettings)
                            QanunTab.PRACTICE -> PracticeScreen(prefs, audio.tones, stopSignal, showMessage, openSettings)
                        }
                    }
                }
            }
        }
    }
}

/**
 * The Download Navi / ii-tools floating pill bar: a tonal capsule with the
 * active destination expanded into a filled pill (icon + label), the other
 * four as quiet icons. Five destinations instead of seven cramped tabs;
 * Tracks, Flashcards and Ear training live together under Practice.
 */
@Composable
private fun BottomPillBar(
    tabs: List<QanunTab>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 3.dp,
            shadowElevation = 8.dp,
        ) {
            Row(
                modifier = Modifier.padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { index, tab ->
                    val isSelected = index == selected
                    Surface(
                        onClick = { onSelect(index) },
                        shape = CircleShape,
                        color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                        contentColor = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = if (isSelected) 14.dp else 11.dp,
                                vertical = 11.dp,
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Symbol(tab.icon, size = 22.dp, color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                            if (isSelected) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = tab.navLabel(),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
