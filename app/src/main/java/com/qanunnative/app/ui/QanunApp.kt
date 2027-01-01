@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.qanunnative.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.qanunnative.app.widget.MaqamWidgetProvider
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

    LaunchedEffect(prefs.language, prefs.notation) {
        MaqamWidgetProvider.refresh(context)
    }

    QanunTheme(
        darkTheme = dark,
        dynamicColor = prefs.dynamicColor,
        amoled = amoled,
        arabic = arabic,
    ) {
        val baseDensity = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * prefs.fontScale),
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
                snackbarHost = {
                    SnackbarHost(snackbar, modifier = Modifier.padding(bottom = 96.dp))
                },
            ) { innerPadding ->
                if (settingsOpen) {
                    Box(Modifier.padding(innerPadding).fillMaxSize()) {
                        SettingsScreen(prefs = prefs, onBack = { settingsOpen = false }, onMessage = showMessage)
                    }
                } else {
                    // Content scrolls underneath the floating pill bar; only the
                    // status-bar inset pads the pager, so nothing is cut by a
                    // reserved bar-shaped hole at the bottom.
                    Box(Modifier.fillMaxSize()) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = innerPadding.calculateTopPadding()),
                            beyondViewportPageCount = 0,
                            key = { it },
                        ) { page ->
                            val openSettings = { settingsOpen = true }
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                                Box(Modifier.fillMaxHeight().widthIn(max = 720.dp).fillMaxWidth()) {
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
                        BottomPillBar(
                            tabs = tabs,
                            selected = pagerState.settledPage,
                            onSelect = { index ->
                                scope.launch { pagerState.animateScrollToPage(index) }
                            },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The floating pill bar: a tonal capsule with the active destination
 * expanded into a filled pill (icon + label), the other four as quiet icons.
 * Five destinations; Tracks, Flashcards and Ear training live together under
 * Practice.
 */
@Composable
private fun BottomPillBar(
    tabs: List<QanunTab>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 4.dp,
            shadowElevation = 10.dp,
        ) {
            BoxWithConstraints {
                val gap = 3.dp
                val selectedWidth = 128.dp
                val innerWidth = maxWidth - 16.dp
                val unselectedWidth = ((innerWidth - gap * (tabs.size - 1) - selectedWidth) / (tabs.size - 1).coerceAtLeast(1))
                    .coerceIn(44.dp, 56.dp)
                Row(
                    modifier = Modifier.padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val isSelected = index == selected
                        val width by animateDpAsState(
                            targetValue = if (isSelected) selectedWidth else unselectedWidth,
                            animationSpec = spring(dampingRatio = 0.74f, stiffness = 360f),
                            label = "navWidth$index",
                        )
                        val background by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.secondaryContainer
                            else Color.Transparent,
                            animationSpec = tween(220),
                            label = "navBackground$index",
                        )
                        val foreground by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = tween(220),
                            label = "navForeground$index",
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.12f else 1f,
                            animationSpec = spring(dampingRatio = 0.5f, stiffness = 380f),
                            label = "navIconScale$index",
                        )
                        Surface(
                            onClick = { onSelect(index) },
                            shape = CircleShape,
                            color = background,
                            contentColor = foreground,
                            modifier = Modifier.width(width).height(56.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Symbol(
                                    name = tab.icon,
                                    size = 24.dp,
                                    color = foreground,
                                    modifier = Modifier.scale(iconScale),
                                )
                                AnimatedVisibility(
                                    visible = isSelected,
                                    enter = fadeIn(tween(180)) + expandHorizontally(
                                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                                        expandFrom = Alignment.Start,
                                    ),
                                    exit = fadeOut(tween(120)) + shrinkHorizontally(
                                        animationSpec = tween(130),
                                        shrinkTowards = Alignment.Start,
                                    ),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = tab.navLabel(),
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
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
