package com.qanunnative.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.qanunnative.app.data.Theory
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The 26-course qanun field: four mandals on every course (104 in all).
 * The natural is two mandals pulled; each quarter-tone alteration moves
 * one mandal. Pulled levers light from the outer end in, and the far-left
 * mandal is always the last. A string glows when its sounding pitch
 * belongs to the selected scale. In Arabic/RTL the field is mirrored so
 * labels sit on the right.
 */
@Composable
fun QanunDiagram(
    lifted: Map<Int, Int>,
    leverStates: Map<String, Double>,
    highlightPitchClasses: Set<Double>,
    modifier: Modifier = Modifier,
    selectedIndex: Int = -1,
    notation: String = "letters",
    onPlay: (Int) -> Unit = {},
    onMandalTap: ((courseIndex: Int, dotIndex: Int) -> Unit)? = null,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceMuted = MaterialTheme.colorScheme.onSurfaceVariant
    val primary = MaterialTheme.colorScheme.primary
    val fieldColor = MaterialTheme.colorScheme.surfaceContainerLow
    val offDot = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val liveOnPlay by rememberUpdatedState(onPlay)
    val liveMandalTap by rememberUpdatedState(onMandalTap)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(520.dp)
            .pointerInput(Theory.qanunStrings) {
                detectTapGestures { point ->
                    val top = 28.dp.toPx()
                    val bottom = size.height - 28.dp.toPx()
                    val stringTop = top + 10.dp.toPx()
                    val stringBottom = bottom - 10.dp.toPx()
                    val spacing = (stringBottom - stringTop) / (Theory.qanunStrings.size - 1)
                    val index = ((stringBottom - point.y) / spacing).roundToInt()
                        .coerceIn(0, Theory.qanunStrings.lastIndex)
                    val course = Theory.qanunStrings[index]
                    val count = course.mandals
                    val units = when (count) {
                        1 -> listOf(0.50f)
                        2 -> listOf(0.38f, 0.62f)
                        3 -> listOf(0.28f, 0.50f, 0.72f)
                        4 -> listOf(0.20f, 0.40f, 0.60f, 0.80f)
                        else -> List(count) { (it + 0.5f) / count }
                    }
                    val tap = liveMandalTap
                    var dot = -1
                    if (tap != null) {
                        val width = size.width.toFloat()
                        for (d in units.indices) {
                            val x = width * (0.34f + units[d] * 0.36f)
                            val px = if (rtl) width - x else x
                            if (abs(point.x - px) <= 18.dp.toPx()) {
                                dot = d
                                break
                            }
                        }
                    }
                    if (tap != null && dot >= 0) tap(index, dot) else liveOnPlay(index)
                }
            },
    ) {
        val width = size.width
        val height = size.height
        val top = 28.dp.toPx()
        val bottom = height - 28.dp.toPx()
        val stringTop = top + 10.dp.toPx()
        val stringBottom = bottom - 10.dp.toPx()
        val spacing = (stringBottom - stringTop) / max(1, Theory.qanunStrings.size - 1)
        fun mx(x: Float): Float = if (rtl) width - x else x

        drawRoundRect(
            color = fieldColor,
            cornerRadius = CornerRadius(28.dp.toPx()),
        )
        val labelPaint = android.graphics.Paint().apply {
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
            textSize = min(9.5.dp.toPx(), spacing * 0.58f)
            isAntiAlias = true
            textAlign = if (rtl) android.graphics.Paint.Align.LEFT else android.graphics.Paint.Align.RIGHT
        }
        val lineLeft = width * 0.17f
        val lineRight = width * 0.88f
        val labelX = width * 0.135f
        val mandalSpanStart = 0.34f
        val mandalSpanWidth = 0.36f

        for (course in Theory.qanunStrings) {
            val index = course.index
            val y = stringBottom - index * spacing
            val alter = leverStates[course.letter.uppercase()] ?: 0.0
            val sounding = Theory.soundingMidi(course, leverStates)
            val highlighted = Theory.isPitchHighlighted(sounding, highlightPitchClasses)
            val selected = index == selectedIndex
            val lineColor = when {
                selected -> primary
                highlighted -> primary.copy(alpha = 0.90f)
                else -> onSurface.copy(alpha = 0.34f)
            }
            if (selected) {
                drawRoundRect(
                    color = primary.copy(alpha = 0.10f),
                    topLeft = Offset(width * 0.03f, y - spacing * 0.44f),
                    size = Size(width * 0.94f, spacing * 0.88f),
                    cornerRadius = CornerRadius(12.dp.toPx()),
                )
            }
            drawLine(
                color = lineColor,
                start = Offset(mx(lineLeft), y),
                end = Offset(mx(lineRight), y),
                strokeWidth = if (selected) 2.2.dp.toPx() else if (highlighted) 1.35.dp.toPx() else 0.85.dp.toPx(),
                cap = StrokeCap.Round,
            )
            val activeColor = if (highlighted || selected) primary else onSurfaceMuted
            val alpha = if (highlighted || selected) 255 else 175
            labelPaint.color = android.graphics.Color.argb(
                alpha,
                (activeColor.red * 255).toInt(),
                (activeColor.green * 255).toInt(),
                (activeColor.blue * 255).toInt(),
            )
            val courseLabel = Theory.noteLabel(course.letter, alter, notation) + course.octave
            labelPaint.textSize = min(
                (if (courseLabel.length > 5) 7.5.dp else 9.5.dp).toPx(),
                spacing * 0.58f,
            )
            drawContext.canvas.nativeCanvas.drawText(
                courseLabel,
                mx(labelX),
                y + labelPaint.textSize * 0.35f,
                labelPaint,
            )
            // Four mandals per course. Units are ordered left → right;
            // pulled levers accumulate from the outer (right) end in.
            val count = course.mandals
            val pulled = lifted[index] ?: 0
            val units = when (count) {
                1 -> listOf(0.50f)
                2 -> listOf(0.38f, 0.62f)
                3 -> listOf(0.28f, 0.50f, 0.72f)
                4 -> listOf(0.20f, 0.40f, 0.60f, 0.80f)
                else -> List(count) { (it + 0.5f) / count }
            }
            for (dot in units.indices) {
                val x = width * (mandalSpanStart + units[dot] * mandalSpanWidth)
                val isPulled = dot >= count - pulled
                if (isPulled) {
                    drawCircle(
                        color = primary.copy(alpha = 0.30f),
                        radius = 7.2.dp.toPx(),
                        center = Offset(mx(x), y),
                        style = Stroke(width = 1.2.dp.toPx()),
                    )
                    drawCircle(
                        color = primary,
                        radius = 4.1.dp.toPx(),
                        center = Offset(mx(x), y),
                    )
                } else {
                    drawCircle(
                        color = offDot,
                        radius = 2.7.dp.toPx(),
                        center = Offset(mx(x), y),
                    )
                }
            }
        }
    }
}
