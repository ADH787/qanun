@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.qanunnative.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import com.qanunnative.app.audio.TonePlayer
import com.qanunnative.app.data.QanunPrefs
import com.qanunnative.app.i18n.tr
import com.qanunnative.app.ui.components.ExpressiveCard
import com.qanunnative.app.ui.components.FilterPill
import com.qanunnative.app.ui.components.TagPill
import com.qanunnative.app.ui.theme.QType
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
        ExpressiveCard(
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            radius = 24.dp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            tr("Today's practice", "تدريب اليوم"),
                            style = QType.caption,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                        )
                        Text(
                            tr(
                                "%d of %d · daily goal",
                                "%d من %d · الهدف اليومي",
                                prefs.dailyCount, prefs.dailyGoal,
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    TagPill(
                        text = tr("Streak %d d", "تتابع %d ي", prefs.dailyStreak),
                        container = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f),
                        content = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .background(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f), CircleShape),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((prefs.dailyCount.toFloat() / prefs.dailyGoal.coerceAtLeast(1)).coerceIn(0f, 1f))
                            .height(6.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape),
                    )
                }
            }
        }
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
