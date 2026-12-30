package com.qanunnative.app.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qanunnative.app.R
import com.qanunnative.app.i18n.AppLang

private val outlineIcons = FontFamily(Font(R.font.material_symbols))
private val filledIcons = FontFamily(Font(R.font.material_symbols_filled))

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

/** Material Symbols Rounded glyph from the bundled subset. */
@Composable
fun Symbol(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    color: Color = LocalContentColor.current,
    filled: Boolean = false,
) {
    val cp = codeFor(mirror(name))
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Text(
            text = String(Character.toChars(cp)),
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = androidx.compose.ui.text.style.TextOverflow.Visible,
            style = TextStyle(
                fontFamily = if (filled) filledIcons else outlineIcons,
                fontSize = size.value.sp,
                lineHeight = size.value.sp,
                textAlign = TextAlign.Center
            )
        )
    }
}
