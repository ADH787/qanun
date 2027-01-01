@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.qanunnative.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.qanunnative.app.data.Theory
import kotlin.math.abs
import kotlin.math.roundToInt

/** A note placed on the guitar tab: which string and fret produce this scale degree. */
data class GuitarTabNote(
    val midi: Double,
    val stringIndex: Int, // 0 = lowest course … 5 = highest
    val fret: Double,
    val stringName: String = "",
) {
    val stringLabel: String
        get() = stringName.ifBlank {
            Theory.guitarOpenStrings.getOrNull(stringIndex)?.name?.dropLast(1) ?: ""
        }
}

/**
 * Find a playable guitar position for a (possibly quarter-tone) pitch.
 * Prefers the lowest fret number on any string (first position); notes
 * above the 15th fret fall back an octave.
 */
fun guitarTabPositionFor(
    midi: Double,
    strings: List<Theory.OpenString> = Theory.guitarOpenStrings,
    capo: Int = 0,
): GuitarTabNote {
    var pitch = midi
    repeat(3) {
        var best: GuitarTabNote? = null
        for ((index, open) in strings.withIndex()) {
            val fret = pitch - (open.midi + capo)
            if (fret >= -0.01 && fret <= 15.0) {
                val snapped = (fret * 2.0).roundToInt() / 2.0
                val candidate = GuitarTabNote(pitch, index, snapped.coerceAtLeast(0.0), open.name.dropLast(1))
                val prev = best
                if (prev == null || candidate.fret < prev.fret - 0.01 ||
                    (abs(candidate.fret - prev.fret) < 0.01 && candidate.stringIndex > prev.stringIndex)
                ) {
                    best = candidate
                }
            }
        }
        if (best != null) return best
        pitch -= 12.0
    }
    return GuitarTabNote(midi, 0, 0.0)
}

/** Format a tab fret, e.g. 0, 3, 4½. */
fun guitarFretLabel(fret: Double): String {
    val whole = fret.toInt()
    val half = fret - whole >= 0.25
    return if (half) "$whole½" else whole.toString()
}

/**
 * Guitar tablature for the current scale: six string lines (high e on top,
 * low E on the bottom) with fret numbers placed on the strings. Quarter-tone
 * degrees are written with ½ (a quarter-tone bend between frets) so Arabic
 * maqam positions stay visible on the 12-TET guitar. Tap a number to hear it.
 */
@Composable
fun GuitarTab(
    notes: List<Theory.ScaleNote>,
    modifier: Modifier = Modifier,
    strings: List<Theory.OpenString> = Theory.guitarOpenStrings,
    capo: Int = 0,
    selectedIndex: Int = -1,
    onPlay: (Int, GuitarTabNote) -> Unit = { _, _ -> },
) {
    val positions = notes.map { guitarTabPositionFor(it.midi, strings, capo) }
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val chip = MaterialTheme.colorScheme.surfaceContainerHigh
    val lineColor = onSurface.copy(alpha = 0.42f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(212.dp)
            .pointerInput(positions) {
                detectTapGestures { point ->
                    if (positions.isEmpty()) return@detectTapGestures
                    val left = 42.dp.toPx()
                    val right = size.width - 14.dp.toPx()
                    val usable = right - left
                    val step = if (positions.size <= 1) 1f else usable / (positions.size - 1)
                    val idx = if (positions.size <= 1) 0 else ((point.x - left) / step).roundToInt().coerceIn(0, positions.lastIndex)
                    onPlay(idx, positions[idx])
                }
            },
    ) {
        val left = 42.dp.toPx()
        val right = size.width - 14.dp.toPx()
        val top = 30.dp.toPx()
        val bottom = size.height - 26.dp.toPx()
        val gap = (bottom - top) / 5f
        val usable = right - left
        val step = if (positions.size <= 1) 0f else usable / (positions.size - 1).coerceAtLeast(1)

        val labelPaint = android.graphics.Paint().apply {
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
            textSize = 11.dp.toPx()
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
        val fretPaint = android.graphics.Paint().apply {
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD)
            textSize = 13.dp.toPx()
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
        }

        // Six strings, highest on top (standard tab orientation).
        val displayStrings = strings.reversed()
        for ((row, str) in displayStrings.withIndex()) {
            val y = top + row * gap
            drawLine(
                color = lineColor,
                start = Offset(left, y),
                end = Offset(right, y),
                strokeWidth = if (row == 0) 1.8.dp.toPx() else 1.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            val shortName = str.name.dropLast(1)
            labelPaint.color = android.graphics.Color.argb(
                210, (muted.red * 255).toInt(), (muted.green * 255).toInt(), (muted.blue * 255).toInt()
            )
            drawContext.canvas.nativeCanvas.drawText(
                shortName,
                left - 20.dp.toPx(),
                y + labelPaint.textSize * 0.35f,
                labelPaint,
            )
        }

        // Fret numbers on their strings.
        positions.forEachIndexed { i, pos ->
            val x = left + i * step
            // stringIndex 0 is low E (bottom row), 5 is high e (top row).
            val row = (strings.size - 1) - pos.stringIndex
            val y = top + row * gap
            val selected = i == selectedIndex
            if (selected) {
                drawCircle(primary.copy(alpha = 0.25f), radius = 17.dp.toPx(), center = Offset(x, y))
            }
            drawCircle(
                color = if (selected) primary else chip,
                radius = 12.5.dp.toPx(),
                center = Offset(x, y),
            )
            if (selected) {
                drawCircle(
                    color = primary.copy(alpha = 0.5f),
                    radius = 16.dp.toPx(),
                    center = Offset(x, y),
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }
            val textColor = if (selected) onPrimary else onSurface
            fretPaint.color = android.graphics.Color.argb(
                255, (textColor.red * 255).toInt(), (textColor.green * 255).toInt(), (textColor.blue * 255).toInt()
            )
            drawContext.canvas.nativeCanvas.drawText(
                guitarFretLabel(pos.fret),
                x,
                y + fretPaint.textSize * 0.35f,
                fretPaint,
            )
        }
    }
}
