package com.qanunnative.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.qanunnative.app.R
import com.qanunnative.app.data.Theory
import com.qanunnative.app.i18n.tr
import kotlin.math.abs
import kotlin.math.max

/**
 * Engraves a compact staff. Notes can be scrolled horizontally, which keeps
 * longer library melodies readable in portrait instead of shrinking them.
 */
@Composable
fun StaffView(
    notes: List<Theory.MelodyNote>,
    modifier: Modifier = Modifier,
    clef: String = "treble",
    height: Dp = 164.dp,
    highlightIndex: Int? = null
) {
    val context = LocalContext.current
    val clefTypeface = remember {
        ResourcesCompat.getFont(context, R.font.noto_music)
            ?: android.graphics.Typeface.create("serif", android.graphics.Typeface.NORMAL)
    }
    val lineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    val noteColor = MaterialTheme.colorScheme.onSurface
    val accentColor = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    // Notation always reads left-to-right, even in the Arabic (RTL) UI, so
    // the clef and first bar start at the left edge of the scroll.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth().height(height)) {
        val desired = (96 + notes.size.coerceAtLeast(1) * 34).dp
        val contentWidth = maxOf(maxWidth, desired)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(rememberScrollState())
        ) {
            Canvas(modifier = Modifier.width(contentWidth).height(height)) {
                val gap = 10.dp.toPx()
                val left = 12.dp.toPx()
                val right = size.width - 12.dp.toPx()
                val bottomY = size.height * 0.58f
                val topY = bottomY - gap * 4f
                val bottomDiatonic = if (clef == "bass") 18 else 30
                for (i in 0..4) {
                    val y = topY + i * gap
                    drawLine(
                        color = lineColor,
                        start = Offset(left + 42.dp.toPx(), y),
                        end = Offset(right, y),
                        strokeWidth = 1.05.dp.toPx()
                    )
                }
                // The clef is a Noto Music glyph, which is present in the APK
                // so it does not depend on the phone's serif fallback.
                val clefPaint = android.graphics.Paint().apply {
                    typeface = clefTypeface
                    color = android.graphics.Color.argb(
                        (noteColor.alpha * 255).toInt(),
                        (noteColor.red * 255).toInt(),
                        (noteColor.green * 255).toInt(),
                        (noteColor.blue * 255).toInt()
                    )
                    textSize = 54.dp.toPx()
                    isAntiAlias = true
                }
                drawContext.canvas.nativeCanvas.drawText(
                    if (clef == "bass") "\uD834\uDD22" else "\uD834\uDD1E",
                    left + 4.dp.toPx(),
                    topY + gap * 3.65f,
                    clefPaint
                )
                drawContext.canvas.nativeCanvas.drawText(
                    "𝄽",
                    left + 38.dp.toPx(),
                    bottomY - gap * 0.2f,
                    clefPaint.apply { textSize = 20.dp.toPx(); color = muted.copy(alpha = 0.7f).toArgb() }
                )

                val usableStart = left + 74.dp.toPx()
                val usableEnd = right - 14.dp.toPx()
                val spacing = if (notes.size <= 1) {
                    0f
                } else {
                    ((usableEnd - usableStart) / (notes.size - 1).coerceAtLeast(1))
                        .coerceIn(26.dp.toPx(), 42.dp.toPx())
                }
                val startX = if (notes.size == 1) size.width * 0.57f else usableStart
                notes.forEachIndexed { index, note ->
                    val x = if (notes.size == 1) startX else startX + spacing * index
                    if (note.rest) {
                        val restColor = muted
                        drawLine(
                            restColor,
                            Offset(x - 4.dp.toPx(), topY + gap * 2.2f),
                            Offset(x + 4.dp.toPx(), topY + gap * 2.2f),
                            2.dp.toPx()
                        )
                        return@forEachIndexed
                    }
                    val letterIndex = Theory.letterNames.indexOf(note.letter)
                    val diatonic = note.octave * 7 + if (letterIndex >= 0) letterIndex else 0
                    val step = diatonic - bottomDiatonic
                    val y = bottomY - step * gap / 2f
                    // Ledger lines outside the five-line staff.
                    if (step > 8) {
                        var s = 10
                        while (s <= step) {
                            val ly = bottomY - s * gap / 2f
                            drawLine(
                                lineColor,
                                Offset(x - 11.dp.toPx(), ly),
                                Offset(x + 11.dp.toPx(), ly),
                                1.dp.toPx()
                            )
                            s += 2
                        }
                    } else if (step < 0) {
                        var s = -2
                        while (s >= step) {
                            val ly = bottomY - s * gap / 2f
                            drawLine(
                                lineColor,
                                Offset(x - 11.dp.toPx(), ly),
                                Offset(x + 11.dp.toPx(), ly),
                                1.dp.toPx()
                            )
                            s -= 2
                        }
                    }
                    val isSelected = highlightIndex == index
                    val headColor = if (isSelected) accentColor else noteColor
                    val open = note.beats >= 2.0
                    val headW = 9.2.dp.toPx()
                    val headH = 6.8.dp.toPx()
                    if (open) {
                        drawOval(
                            color = headColor,
                            topLeft = Offset(x - headW / 2, y - headH / 2),
                            size = Size(headW, headH),
                            style = Stroke(width = 1.7.dp.toPx())
                        )
                    } else {
                        drawOval(
                            color = headColor,
                            topLeft = Offset(x - headW / 2, y - headH / 2),
                            size = Size(headW, headH)
                        )
                    }
                    val stemUp = step < 4
                    if (note.beats < 4.0) {
                        val stemX = if (stemUp) x + headW / 2 - 0.9.dp.toPx() else x - headW / 2 + 0.9.dp.toPx()
                        val stemEnd = if (stemUp) y - 30.dp.toPx() else y + 30.dp.toPx()
                        drawLine(
                            color = headColor,
                            start = Offset(stemX, y),
                            end = Offset(stemX, stemEnd),
                            strokeWidth = 1.4.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        if (note.beats < 1.0) {
                            val flagY = if (stemUp) stemEnd + 8.dp.toPx() else stemEnd - 8.dp.toPx()
                            val flagEndY = if (stemUp) stemEnd - 4.dp.toPx() else stemEnd + 4.dp.toPx()
                            drawLine(
                                color = headColor,
                                start = Offset(stemX, stemEnd),
                                end = Offset(stemX + 7.dp.toPx(), flagY),
                                strokeWidth = 1.4.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = headColor,
                                start = Offset(stemX, if (stemUp) stemEnd + 7.dp.toPx() else stemEnd - 7.dp.toPx()),
                                end = Offset(stemX + 6.dp.toPx(), if (stemUp) flagEndY + 7.dp.toPx() else flagEndY - 7.dp.toPx()),
                                strokeWidth = 1.3.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                    if (abs(note.alter) > 0.01) {
                        val accidental = Theory.accidentalText(note.alter)
                        val accidentalPaint = android.graphics.Paint().apply {
                            typeface = clefTypeface
                            color = headColor.toArgb()
                            textSize = if (accidental.length > 1) 12.dp.toPx() else 20.dp.toPx()
                            isAntiAlias = true
                            textAlign = android.graphics.Paint.Align.RIGHT
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            accidental,
                            x - headW / 2 - 2.dp.toPx(),
                            y + 5.dp.toPx(),
                            accidentalPaint
                        )
                    }
                }
                if (notes.isEmpty()) {
                    drawContext.canvas.nativeCanvas.drawText(
                        tr("No notes yet", "لا توجد نوتات بعد"),
                        left + 74.dp.toPx(),
                        topY + gap * 2.8f,
                        android.graphics.Paint().apply {
                            typeface = android.graphics.Typeface.create("sans-serif", 0)
                            color = muted.toArgb()
                            textSize = 13.dp.toPx()
                            isAntiAlias = true
                        }
                    )
                }
            }
        }
    }
    }
}

private fun Color.toArgb(): Int = android.graphics.Color.argb(
    (alpha * 255).toInt(),
    (red * 255).toInt(),
    (green * 255).toInt(),
    (blue * 255).toInt()
)
