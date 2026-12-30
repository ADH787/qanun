package com.qanunnative.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.qanunnative.app.R

/*
 * Typeface ported from ii-tools / the Download Navi fork: Google Sans Flex
 * (variable wght / wdth / ROND / slnt) for Latin, and Marhey — the calmer
 * Arabic face chosen from /home/ahmad/fonts — for the Arabic UI.
 */

private val flexFamilies = HashMap<String, FontFamily>()
private val arabicFamilies = HashMap<String, FontFamily>()

private fun flex(weight: Int, width: Float = 100f, round: Float = 100f, slant: Float = 0f): FontFamily =
    synchronized(flexFamilies) {
        flexFamilies.getOrPut("$weight/$width/$round/$slant") {
            FontFamily(
                Font(
                    R.font.google_sans_flex,
                    weight = FontWeight(weight.coerceIn(1, 1000)),
                    variationSettings = FontVariation.Settings(
                        FontVariation.weight(weight),
                        FontVariation.width(width),
                        FontVariation.Setting("ROND", round),
                        FontVariation.slant(slant),
                    ),
                ),
            )
        }
    }

private fun marhey(weight: Int): FontFamily =
    synchronized(arabicFamilies) {
        arabicFamilies.getOrPut("marhey/$weight") {
            FontFamily(
                Font(
                    R.font.marhey,
                    weight = FontWeight(weight.coerceIn(300, 700)),
                    variationSettings = FontVariation.Settings(
                        FontVariation.weight(weight.coerceIn(300, 700)),
                    ),
                ),
            )
        }
    }

@Immutable
data class QFonts(
    val xwide: FontFamily,
    val wide: FontFamily,
    val title: FontFamily,
    val body: FontFamily,
    val medium: FontFamily,
    val digits: FontFamily,
    val live: FontFamily,
    val lineFactor: Float,
)

val LocalQFonts = staticCompositionLocalOf {
    QFonts(
        xwide = flex(840, width = 151f),
        wide = flex(720, width = 125f),
        title = flex(650),
        body = flex(400),
        medium = flex(500),
        digits = flex(760, width = 40f),
        live = flex(620, round = 0f, slant = -10f),
        lineFactor = 1f,
    )
}

private fun buildFonts(arabicUi: Boolean): QFonts {
    if (!arabicUi) {
        return QFonts(
            xwide = flex(840, width = 151f),
            wide = flex(720, width = 125f),
            title = flex(650),
            body = flex(400),
            medium = flex(500),
            digits = flex(760, width = 40f),
            live = flex(620, round = 0f, slant = -10f),
            lineFactor = 1f,
        )
    }
    // Marhey — the calm rounded Arabic face chosen from /home/ahmad/fonts.
    return QFonts(
        xwide = marhey(700),
        wide = marhey(620),
        title = marhey(600),
        body = marhey(420),
        medium = marhey(500),
        digits = marhey(700),
        live = marhey(500),
        lineFactor = 1.32f,
    )
}

private fun styled(style: TextStyle, family: FontFamily, factor: Float, arabicUi: Boolean): TextStyle {
    val baseLine = style.lineHeight.value.takeIf { it > 0f && it.isFinite() } ?: (style.fontSize.value * 1.4f)
    return style.copy(
        fontFamily = family,
        lineHeight = maxOf(baseLine, style.fontSize.value * factor).sp,
        letterSpacing = if (arabicUi) 0.sp else style.letterSpacing,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
}

private fun buildTypography(fonts: QFonts, arabicUi: Boolean): Typography {
    val t = Typography()
    val f = fonts.lineFactor
    fun s(style: TextStyle, family: FontFamily) = styled(style, family, f, arabicUi)
    return Typography(
        displayLarge = s(t.displayLarge, fonts.xwide),
        displayMedium = s(t.displayMedium, fonts.xwide),
        displaySmall = s(t.displaySmall, fonts.xwide),
        headlineLarge = s(t.headlineLarge, fonts.title),
        headlineMedium = s(t.headlineMedium, fonts.title),
        headlineSmall = s(t.headlineSmall, fonts.title),
        titleLarge = s(t.titleLarge, fonts.title),
        titleMedium = s(t.titleMedium, fonts.title),
        titleSmall = s(t.titleSmall, fonts.title),
        bodyLarge = s(t.bodyLarge, fonts.body),
        bodyMedium = s(t.bodyMedium, fonts.body),
        bodySmall = s(t.bodySmall, fonts.body),
        labelLarge = s(t.labelLarge, fonts.medium),
        labelMedium = s(t.labelMedium, fonts.medium),
        labelSmall = s(t.labelSmall, fonts.medium),
    )
}

/** Expressive styles beyond the M3 scale, after ii-tools. */
object QType {
    @Composable
    fun xwide(size: TextUnit): TextStyle {
        val fonts = LocalQFonts.current
        val factor = LocalQFonts.current.lineFactor
        return TextStyle(
            fontFamily = fonts.xwide,
            fontSize = size,
            lineHeight = size * maxOf(1.1f, factor),
            letterSpacing = if (factor > 1f) 0.em else (-0.02).em,
        )
    }

    @Composable
    fun wide(size: TextUnit): TextStyle {
        val fonts = LocalQFonts.current
        val factor = fonts.lineFactor
        return TextStyle(
            fontFamily = fonts.wide,
            fontSize = size,
            lineHeight = size * maxOf(1.18f, factor),
            letterSpacing = if (factor > 1f) 0.em else (-0.01).em,
        )
    }

    @Composable
    fun title(size: TextUnit): TextStyle {
        val fonts = LocalQFonts.current
        val factor = fonts.lineFactor
        return TextStyle(
            fontFamily = fonts.title,
            fontSize = size,
            lineHeight = size * maxOf(1.3f, factor),
        )
    }

    @Composable
    fun digits(size: TextUnit): TextStyle {
        val fonts = LocalQFonts.current
        val factor = fonts.lineFactor
        return TextStyle(
            fontFamily = fonts.digits,
            fontSize = size,
            lineHeight = size * maxOf(0.98f, factor * 0.9f),
            letterSpacing = if (factor > 1f) 0.em else (-0.02).em,
            fontFeatureSettings = "tnum",
        )
    }

    @Composable
    fun live(size: TextUnit): TextStyle {
        val fonts = LocalQFonts.current
        val factor = fonts.lineFactor
        return TextStyle(
            fontFamily = fonts.live,
            fontSize = size,
            lineHeight = size * maxOf(1.36f, factor),
        )
    }

    val caption: TextStyle
        @Composable get() {
            val fonts = LocalQFonts.current
            val factor = fonts.lineFactor
            return TextStyle(
                fontFamily = fonts.medium,
                fontSize = 12.sp,
                lineHeight = (16.sp.value * maxOf(1f, factor * 0.9f)).sp,
                letterSpacing = if (factor > 1f) 0.em else 0.06.em,
            )
        }
}

private val QanunShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(32.dp),
    extraLarge = RoundedCornerShape(40.dp),
    largeIncreased = RoundedCornerShape(36.dp),
    extraLargeIncreased = RoundedCornerShape(44.dp),
    extraExtraLarge = RoundedCornerShape(48.dp),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun QanunTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    amoled: Boolean = false,
    arabic: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val base = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> fallbackDark()
        else -> fallbackLight()
    }
    val scheme = if (darkTheme && amoled) base.amoled() else base
    val fonts = buildFonts(arabic)
    val typography = buildTypography(fonts, arabic)
    CompositionLocalProvider(LocalQFonts provides fonts) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = MotionScheme.expressive(),
            shapes = QanunShapes,
            typography = typography,
            content = content,
        )
    }
}

private fun fallbackLight(): ColorScheme = lightColorScheme(
    primary = Color(0xFF23624F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB7EFD7),
    onPrimaryContainer = Color(0xFF002116),
    secondary = Color(0xFF4C6358),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFE9DA),
    onSecondaryContainer = Color(0xFF0A1F16),
    tertiary = Color(0xFF74602D),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE8A8),
    onTertiaryContainer = Color(0xFF261A00),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF7FBF6),
    onBackground = Color(0xFF171D19),
    surface = Color(0xFFF7FBF6),
    onSurface = Color(0xFF171D19),
    surfaceVariant = Color(0xFFDCE5DD),
    onSurfaceVariant = Color(0xFF404943),
    outline = Color(0xFF707972),
    outlineVariant = Color(0xFFC0C9C1),
    surfaceDim = Color(0xFFD6DBD6),
    surfaceBright = Color(0xFFF7FBF6),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF1F6F0),
    surfaceContainer = Color(0xFFEBF0EA),
    surfaceContainerHigh = Color(0xFFE5EAE4),
    surfaceContainerHighest = Color(0xFFDFE4DF)
)

private fun fallbackDark(): ColorScheme = darkColorScheme(
    primary = Color(0xFF9BD2B9),
    onPrimary = Color(0xFF003827),
    primaryContainer = Color(0xFF25503D),
    onPrimaryContainer = Color(0xFFB7EFD7),
    secondary = Color(0xFFB3CCBF),
    onSecondary = Color(0xFF20352A),
    secondaryContainer = Color(0xFF364B40),
    onSecondaryContainer = Color(0xFFCFE9DA),
    tertiary = Color(0xFFE4C46A),
    onTertiary = Color(0xFF3E2E00),
    tertiaryContainer = Color(0xFF5A4514),
    onTertiaryContainer = Color(0xFFFFE8A8),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0F1511),
    onBackground = Color(0xFFDEE4DE),
    surface = Color(0xFF0F1511),
    onSurface = Color(0xFFDEE4DE),
    surfaceVariant = Color(0xFF404943),
    onSurfaceVariant = Color(0xFFC0C9C1),
    outline = Color(0xFF8A938B),
    outlineVariant = Color(0xFF404943),
    surfaceDim = Color(0xFF0F1511),
    surfaceBright = Color(0xFF353B36),
    surfaceContainerLowest = Color(0xFF0A0F0C),
    surfaceContainerLow = Color(0xFF171D19),
    surfaceContainer = Color(0xFF1B211D),
    surfaceContainerHigh = Color(0xFF252B27),
    surfaceContainerHighest = Color(0xFF303631)
)

/** Pure-black surfaces while keeping the dynamic Material You accents. */
private fun ColorScheme.amoled(): ColorScheme = copy(
    background = Color.Black,
    onBackground = Color(0xFFE7ECE8),
    surface = Color.Black,
    onSurface = Color(0xFFE7ECE8),
    surfaceDim = Color.Black,
    surfaceBright = Color(0xFF202521),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF050706),
    surfaceContainer = Color(0xFF090C0A),
    surfaceContainerHigh = Color(0xFF111412),
    surfaceContainerHighest = Color(0xFF191D1A),
    surfaceVariant = Color(0xFF222823),
    onSurfaceVariant = Color(0xFFC3CCC4),
    outline = Color(0xFF8B958D),
    outlineVariant = Color(0xFF343B35)
)
