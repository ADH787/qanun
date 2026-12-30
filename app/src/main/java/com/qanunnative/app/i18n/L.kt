package com.qanunnative.app.i18n

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * Lightweight, exhaustive in-app localisation.
 *
 * Every string in the UI is written as an English/Arabic pair at its call site
 * (`tr("English", "العربية")`), and data strings live alongside their English
 * originals in `Theory.kt`. Switching the language recomposes the whole tree;
 * RTL layout is applied at the root.
 */
object AppLang {
    /** "en" or "ar". Kept as Compose state so text refreshes immediately. */
    var code by mutableStateOf("en")
        private set

    val isArabic: Boolean get() = code == "ar"
    val isRtl: Boolean get() = code == "ar"

    fun set(code: String) {
        this.code = if (code == "ar") "ar" else "en"
    }

    fun locale(): Locale = if (isArabic) Locale("ar") else Locale.US

    fun of(en: String, ar: String): String = if (isArabic && ar.isNotEmpty()) ar else en

    /** Arabic-Indic digits are not used: Levantine music apps conventionally keep Western digits. */
    fun number(value: Int): String = value.toString()
    fun number(value: Double): String = if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()
}

/** Pick the Arabic string when the UI is in Arabic, otherwise English. */
fun tr(en: String, ar: String): String = AppLang.of(en, ar)

/** Pick and format with positional args, always using Latin digits and punctuation. */
fun tr(en: String, ar: String, vararg args: Any?): String =
    String.format(Locale.US, AppLang.of(en, ar), *args)

fun trEn(en: String): String = en

/** Localised name helper for data classes that carry an English and an Arabic field. */
fun loc(en: String, ar: String): String = if (AppLang.isArabic && ar.isNotBlank()) ar else en

/** Isolate a Latin/numeric run so bidi keeps it left-to-right inside Arabic text. */
fun ltr(text: String): String = if (AppLang.isArabic) "\u2066$text\u2069" else text
