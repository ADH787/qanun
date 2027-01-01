@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
package com.qanunnative.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.qanunnative.app.data.Theory
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Test fingerboard map for oud and guitar (the instrument setting).
 * Strings run horizontally with the highest course on top; frets 0–12
 * run left to right. Highlighted scale notes sit on their fret. On the
 * fretless oud, quarter-tone notes appear as hollow dots halfway between
 * frets; the guitar is 12-TET so only semitone positions are shown.
 */
@Composable
fun FretboardDiagram(
    instrument: Theory.Instrument,
    highlightPitchClasses: Set<Double>,
    modifier: Modifier = Modifier,
    openStrings: List<Theory.OpenString> = Theory.openStrings(instrument),
    onPlay: (Double) -> Unit = {},
) {
    val strings = openStrings.reversed() // high course on top
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val fieldColor = MaterialTheme.colorScheme.surfaceContainerLow
    val fretColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val frets = 12
    val quarterSteps = instrument == Theory.Instrument.OUD

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(340.dp)
            .pointerInput(instrument, openStrings) {
                detectTapGestures { point ->
                    val left = 64.dp.toPx()
                    val right = size.width - 18.dp.toPx()
                    val top = 26.dp.toPx()
                    val bottom = size.height - 24.dp.toPx()
                    val pitchX = (point.x - left) / (right - left) * frets
                    val step = if (quarterSteps) 0.5 else 1.0
                    val pos = (pitchX / step).roundToInt() * step
                    val stringY = (point.y - top) / (bottom - top)
                    val row = (stringY * (strings.size - 1)).roundToInt().coerceIn(0, strings.lastIndex)
                    if (pos >= 0.0 && pos <= frets) {
                        onPlay(strings[row].midi + pos)
                    }
                }
            },
    ) {
        val width = size.width
        val height = size.height
        val left = 64.dp.toPx()
        val right = width - 18.dp.toPx()
        val top = 26.dp.toPx()
        val bottom = height - 24.dp.toPx()
        val fretW = (right - left) / frets
        val stringGap = (bottom - top) / (strings.size - 1).coerceAtLeast(1)

        drawRoundRect(
            color = fieldColor,
            cornerRadius = CornerRadius(26.dp.toPx()),
        )
        // Frets (0 = nut).
        for (f in 0..frets) {
            val x = left + f * fretW
            drawLine(
                color = if (f == 0) onSurface.copy(alpha = 0.55f) else fretColor,
                start = Offset(x, top - 8.dp.toPx()),
                end = Offset(x, bottom + 8.dp.toPx()),
                strokeWidth = if (f == 0) 2.2.dp.toPx() else 1.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        // Fret numbers.
        val numPaint = android.graphics.Paint().apply {
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
            textSize = 9.dp.toPx()
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
            color = muted.copy(alpha = 0.75f).let { android.graphics.Color.argb((it.alpha * 255).toInt(), (it.red * 255).toInt(), (it.green * 255).toInt(), (it.blue * 255).toInt()) }
        }
        for (f in 1..frets) {
            drawContext.canvas.nativeCanvas.drawText(
                f.toString(),
                left + (f - 0.5f) * fretW,
                bottom + 16.dp.toPx(),
                numPaint,
            )
        }
        val labelPaint = android.graphics.Paint().apply {
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
            textSize = 11.dp.toPx()
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
        for ((row, str) in strings.withIndex()) {
            val y = top + row * stringGap
            drawLine(
                color = onSurface.copy(alpha = 0.42f),
                start = Offset(left, y),
                end = Offset(right, y),
                strokeWidth = if (row == 0) 1.7.dp.toPx() else 1.25.dp.toPx(),
                cap = StrokeCap.Round,
            )
            labelPaint.color = android.graphics.Color.argb(
                210,
                (muted.red * 255).toInt(),
                (muted.green * 255).toInt(),
                (muted.blue * 255).toInt(),
            )
            drawContext.canvas.nativeCanvas.drawText(
                str.name,
                left - 26.dp.toPx(),
                y + labelPaint.textSize * 0.35f,
                labelPaint,
            )
            // Highlighted scale positions along this string.
            var stepIndex = 0
            val step = if (quarterSteps) 0.5 else 1.0
            while (stepIndex * step <= frets) {
                val pos = stepIndex * step
                if (Theory.isPitchHighlighted(str.midi + pos, highlightPitchClasses)) {
                    val x = left + pos.toFloat() * fretW
                    val quarter = abs(pos - pos.roundToInt()) > 0.01
                    if (quarter) {
                        drawCircle(
                            color = primary.copy(alpha = 0.16f),
                            radius = 8.5.dp.toPx(),
                            center = Offset(x, y),
                        )
                        drawCircle(
                            color = primary,
                            radius = 5.4.dp.toPx(),
                            center = Offset(x, y),
                            style = Stroke(width = 2.0.dp.toPx()),
                        )
                    } else {
                        drawCircle(
                            color = primary,
                            radius = 6.6.dp.toPx(),
                            center = Offset(x, y),
                        )
                        drawCircle(
                            color = onPrimary,
                            radius = 2.0.dp.toPx(),
                            center = Offset(x, y),
                        )
                    }
                }
                stepIndex++
            }
        }
    }
}
