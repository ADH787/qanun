package com.qanunnative.app.ui.theme

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.qanunnative.app.R
import com.qanunnative.app.i18n.AppLang

private fun codeFor(name: String): Int = QanunSymbols.byName[name] ?: QanunSymbols.circle

/** Direction-sensitive glyphs are mirrored automatically in Arabic (RTL). */
private fun mirror(name: String): String =
    if (!AppLang.isRtl) name
    else when (name) {
        "arrow_back" -> "arrow_forward"
        "arrow_forward" -> "arrow_back"
        "chevron_right" -> "chevron_left"
        "chevron_left" -> "chevron_right"
        "keyboard_arrow_right" -> "keyboard_arrow_left"
        "keyboard_arrow_left" -> "keyboard_arrow_right"
        else -> name
    }

/**
 * Material Symbols Rounded glyph from the bundled subset.
 *
 * Drawn on a Canvas and centred by the glyph's exact ink bounds, so icons sit
 * dead-centre inside their circular buttons (Text baseline metrics vary
 * between devices and can shift a glyph off-centre).
 */
@Composable
fun Symbol(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    color: Color = LocalContentColor.current,
    filled: Boolean = false,
) {
    val context = LocalContext.current
    val cp = codeFor(mirror(name))
    val glyph = remember(cp) { String(Character.toChars(cp)) }
    val typeface = remember(filled) {
        ResourcesCompat.getFont(
            context,
            if (filled) R.font.material_symbols_filled else R.font.material_symbols,
        ) ?: Typeface.DEFAULT
    }
    val paint = remember(typeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textAlign = Paint.Align.LEFT
        }
    }
    val bounds = remember { Rect() }

    Canvas(modifier = modifier.size(size)) {
        val px = size.toPx()
        paint.textSize = px
        paint.color = color.toArgb()
        paint.getTextBounds(glyph, 0, glyph.length, bounds)
        val x = px / 2f - bounds.exactCenterX()
        val y = px / 2f - bounds.exactCenterY()
        drawContext.canvas.nativeCanvas.drawText(glyph, x, y, paint)
    }
}
