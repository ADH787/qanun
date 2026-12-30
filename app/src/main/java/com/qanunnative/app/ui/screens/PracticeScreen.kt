@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.qanunnative.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qanunnative.app.audio.TonePlayer
import com.qanunnative.app.data.QanunPrefs
import com.qanunnative.app.i18n.tr
import com.qanunnative.app.ui.components.FilterPill
import com.qanunnative.app.ui.components.PageHeader
import com.qanunnative.app.ui.components.PillIconButton

@Composable
fun PracticeScreen(
    prefs: QanunPrefs,
    tones: TonePlayer,
    stopSignal: Int,
    onMessage: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    var mode by rememberSaveable { mutableStateOf("cards") }
    Column(modifier = Modifier.fillMaxSize()) {
        PageHeader(
            title = tr("Practice", "التدريب"),
            modifier = Modifier.padding(horizontal = 16.dp),
            actions = {
                PillIconButton(
                    icon = "settings",
                    contentDescription = tr("Settings", "الإعدادات"),
                    onClick = onOpenSettings,
                )
            },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                Triple("cards", tr("Flashcards", "البطاقات"), "school"),
                Triple("ear", tr("Ear training", "التدريب السمعي"), "hearing"),
                Triple("tracks", tr("Tracks", "التسجيلات"), "graphic_eq"),
            ).forEach { (value, label, icon) ->
                FilterPill(
                    label = label,
                    selected = mode == value,
                    onClick = { mode = value },
                    icon = icon,
                )
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (mode) {
                "ear" -> EarTrainingScreen(prefs, tones, stopSignal, onMessage, showHeader = false)
                "tracks" -> TracksScreen(stopSignal, onMessage, showHeader = false)
                else -> FlashcardsScreen(prefs, tones, stopSignal, onMessage, showHeader = false)
            }
        }
    }
}
