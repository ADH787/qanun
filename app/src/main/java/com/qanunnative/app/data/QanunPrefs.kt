package com.qanunnative.app.data

import android.content.Context
import com.qanunnative.app.i18n.tr
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class ThemeMode { SYSTEM, LIGHT, DARK, AMOLED }

data class CustomScore(
    val id: String,
    val title: String,
    val melody: String,
    val tempo: Int,
    val createdAt: Long
)

class QanunPrefs(context: Context) {
    private val sp = context.getSharedPreferences("qanun", Context.MODE_PRIVATE)

    /** "system", "en" or "ar". */
    var language by mutableStateOf(sp.getString("language", "system") ?: "system")
        private set
    var instrument by mutableStateOf(
        Theory.Instrument.fromKey(sp.getString("instrument", "qanun"))
    )
        private set
    var notation by mutableStateOf(sp.getString("notation", "letters") ?: "letters")
        private set
    var a4 by mutableFloatStateOf(sp.getFloat("a4", 440f))
        private set
    /** Play-answer microphone sensitivity, 0 (strict) … 100 (loose). */
    var micSensitivity by mutableFloatStateOf(sp.getFloat("mic_sensitivity", 50f).coerceIn(0f, 100f))
        private set
    var dynamicColor by mutableStateOf(sp.getBoolean("dynamic_color", true))
        private set
    var themeMode by mutableStateOf(
        runCatching { ThemeMode.valueOf(sp.getString("theme_mode", "SYSTEM") ?: "SYSTEM") }
            .getOrDefault(ThemeMode.SYSTEM)
    )
        private set
    var savedScores by mutableStateOf(sp.getStringSet("saved_scores", emptySet())?.toSet() ?: emptySet())
        private set
    var customScores by mutableStateOf(loadCustomScores())
        private set
    var bestFlashStreak by mutableStateOf(sp.getInt("best_flash", 0))
        private set
    var bestEarStreak by mutableStateOf(sp.getInt("best_ear", 0))
        private set
    var flashAnswered by mutableIntStateOf(sp.getInt("flash_answered", 0))
        private set
    var flashCorrect by mutableIntStateOf(sp.getInt("flash_correct", 0))
        private set
    var earAnswered by mutableIntStateOf(sp.getInt("ear_answered", 0))
        private set
    var earCorrect by mutableIntStateOf(sp.getInt("ear_correct", 0))
        private set

    fun updateLanguage(value: String) {
        language = value
        sp.edit().putString("language", value).apply()
    }

    fun updateInstrument(value: Theory.Instrument) {
        instrument = value
        sp.edit().putString("instrument", value.key).apply()
    }

    fun updateNotation(value: String) {
        notation = value
        sp.edit().putString("notation", value).apply()
    }

    fun updateA4(value: Float) {
        a4 = value.coerceIn(415f, 466f)
        sp.edit().putFloat("a4", a4).apply()
    }

    fun updateMicSensitivity(value: Float) {
        micSensitivity = value.coerceIn(0f, 100f)
        sp.edit().putFloat("mic_sensitivity", micSensitivity).apply()
    }

    fun updateDynamicColor(value: Boolean) {
        dynamicColor = value
        sp.edit().putBoolean("dynamic_color", value).apply()
    }

    fun updateThemeMode(value: ThemeMode) {
        themeMode = value
        sp.edit().putString("theme_mode", value.name).apply()
    }

    fun toggleSaved(id: String) {
        val next = savedScores.toMutableSet()
        if (!next.add(id)) next.remove(id)
        savedScores = next
        sp.edit().putStringSet("saved_scores", next).apply()
    }

    fun recordFlashResult(isCorrect: Boolean, streak: Int) {
        flashAnswered++
        if (isCorrect) flashCorrect++
        if (streak > bestFlashStreak) bestFlashStreak = streak
        sp.edit()
            .putInt("flash_answered", flashAnswered)
            .putInt("flash_correct", flashCorrect)
            .putInt("best_flash", bestFlashStreak)
            .apply()
    }

    fun recordEarResult(isCorrect: Boolean, streak: Int) {
        earAnswered++
        if (isCorrect) earCorrect++
        if (streak > bestEarStreak) bestEarStreak = streak
        sp.edit()
            .putInt("ear_answered", earAnswered)
            .putInt("ear_correct", earCorrect)
            .putInt("best_ear", bestEarStreak)
            .apply()
    }

    fun addCustomScore(title: String, melody: String, tempo: Int): CustomScore {
        val score = CustomScore(
            id = "custom-" + UUID.randomUUID().toString().take(8),
            title = title.ifBlank { tr("Untitled piece", "مقطوعة بلا عنوان") },
            melody = melody,
            tempo = tempo,
            createdAt = System.currentTimeMillis()
        )
        customScores = customScores + score
        persistCustomScores()
        return score
    }

    fun deleteCustomScore(id: String) {
        customScores = customScores.filterNot { it.id == id }
        persistCustomScores()
    }

    private fun persistCustomScores() {
        val array = JSONArray()
        for (score in customScores) {
            array.put(JSONObject().apply {
                put("id", score.id)
                put("title", score.title)
                put("melody", score.melody)
                put("tempo", score.tempo)
                put("createdAt", score.createdAt)
            })
        }
        sp.edit().putString("custom_scores", array.toString()).apply()
    }

    private fun loadCustomScores(): List<CustomScore> {
        val raw = sp.getString("custom_scores", null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                CustomScore(
                    id = item.optString("id"),
                    title = item.optString("title", tr("Untitled piece", "مقطوعة بلا عنوان")),
                    melody = item.optString("melody"),
                    tempo = item.optInt("tempo", 92),
                    createdAt = item.optLong("createdAt", 0L)
                )
            }
        }.getOrDefault(emptyList())
    }
}
