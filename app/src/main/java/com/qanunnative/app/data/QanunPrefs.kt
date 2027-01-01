package com.qanunnative.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.qanunnative.app.i18n.tr
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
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
    var fontScale by mutableFloatStateOf(sp.getFloat("font_scale", 1f).coerceIn(0.85f, 1.3f))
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

    // Daily practice goal + streak
    var dailyGoal by mutableIntStateOf(sp.getInt("daily_goal", 10).coerceIn(3, 100))
        private set
    var dailyDate by mutableStateOf(sp.getString("daily_date", "") ?: "")
        private set
    var dailyCount by mutableIntStateOf(sp.getInt("daily_count", 0))
        private set
    var dailyStreak by mutableIntStateOf(sp.getInt("daily_streak", 0))
        private set

    // Weak-area tracking
    var flashLetterStats by mutableStateOf(loadStats("flash_letter_stats"))
        private set
    var earIntervalStats by mutableStateOf(loadStats("ear_interval_stats"))
        private set

    // Oud / guitar test tunings
    var oudTuning by mutableStateOf(sp.getString("oud_tuning", "arabic") ?: "arabic")
        private set
    var guitarTuning by mutableStateOf(sp.getString("guitar_tuning", "standard") ?: "standard")
        private set
    var guitarCapo by mutableIntStateOf(sp.getInt("guitar_capo", 0).coerceIn(0, 9))
        private set

    // Drone
    var droneLevel by mutableFloatStateOf(sp.getFloat("drone_level", 0.35f).coerceIn(0f, 1f))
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

    fun updateFontScale(value: Float) {
        fontScale = value.coerceIn(0.85f, 1.3f)
        sp.edit().putFloat("font_scale", fontScale).apply()
    }

    fun updateDailyGoal(value: Int) {
        dailyGoal = value.coerceIn(3, 100)
        sp.edit().putInt("daily_goal", dailyGoal).apply()
    }

    fun updateOudTuning(value: String) {
        oudTuning = value
        sp.edit().putString("oud_tuning", value).apply()
    }

    fun updateGuitarTuning(value: String) {
        guitarTuning = value
        sp.edit().putString("guitar_tuning", value).apply()
    }

    fun updateGuitarCapo(value: Int) {
        guitarCapo = value.coerceIn(0, 9)
        sp.edit().putInt("guitar_capo", guitarCapo).apply()
    }

    fun updateDroneLevel(value: Float) {
        droneLevel = value.coerceIn(0f, 1f)
        sp.edit().putFloat("drone_level", droneLevel).apply()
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

    fun recordPractice() {
        val today = LocalDate.now().toString()
        if (dailyDate != today) {
            val yesterday = LocalDate.now().minusDays(1).toString()
            dailyStreak = if (dailyDate == yesterday) dailyStreak + 1 else 1
            dailyDate = today
            dailyCount = 0
        }
        dailyCount++
        sp.edit()
            .putString("daily_date", dailyDate)
            .putInt("daily_count", dailyCount)
            .putInt("daily_streak", dailyStreak)
            .apply()
    }

    fun recordFlashResult(isCorrect: Boolean, streak: Int, letter: String? = null) {
        flashAnswered++
        if (isCorrect) flashCorrect++
        if (streak > bestFlashStreak) bestFlashStreak = streak
        if (!letter.isNullOrBlank()) {
            flashLetterStats = bumpStat(flashLetterStats, letter.uppercase(), isCorrect)
            persistStats("flash_letter_stats", flashLetterStats)
        }
        recordPractice()
        sp.edit()
            .putInt("flash_answered", flashAnswered)
            .putInt("flash_correct", flashCorrect)
            .putInt("best_flash", bestFlashStreak)
            .apply()
    }

    fun recordEarResult(isCorrect: Boolean, streak: Int, intervalKey: String? = null) {
        earAnswered++
        if (isCorrect) earCorrect++
        if (streak > bestEarStreak) bestEarStreak = streak
        if (!intervalKey.isNullOrBlank()) {
            earIntervalStats = bumpStat(earIntervalStats, intervalKey, isCorrect)
            persistStats("ear_interval_stats", earIntervalStats)
        }
        recordPractice()
        sp.edit()
            .putInt("ear_answered", earAnswered)
            .putInt("ear_correct", earCorrect)
            .putInt("best_ear", bestEarStreak)
            .apply()
    }

    private fun bumpStat(stats: Map<String, Pair<Int, Int>>, key: String, correct: Boolean): Map<String, Pair<Int, Int>> {
        val prev = stats[key] ?: (0 to 0)
        val next = (prev.first + if (correct) 1 else 0) to (prev.second + 1)
        return stats + (key to next)
    }

    fun accuracyOf(stats: Map<String, Pair<Int, Int>>, key: String): Float {
        val (ok, total) = stats[key] ?: return 1f
        return if (total <= 0) 1f else ok.toFloat() / total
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

    private fun loadStats(key: String): Map<String, Pair<Int, Int>> {
        val raw = sp.getString(key, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                for (k in obj.keys()) {
                    val arr = obj.optJSONArray(k) ?: continue
                    put(k, (arr.optInt(0) to arr.optInt(1)))
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun persistStats(key: String, stats: Map<String, Pair<Int, Int>>) {
        val obj = JSONObject()
        for ((k, v) in stats) obj.put(k, JSONArray().put(v.first).put(v.second))
        sp.edit().putString(key, obj.toString()).apply()
    }

    /** Re-read everything after a backup restore. */
    fun reload() {
        language = sp.getString("language", "system") ?: "system"
        instrument = Theory.Instrument.fromKey(sp.getString("instrument", "qanun"))
        notation = sp.getString("notation", "letters") ?: "letters"
        a4 = sp.getFloat("a4", 440f)
        micSensitivity = sp.getFloat("mic_sensitivity", 50f).coerceIn(0f, 100f)
        fontScale = sp.getFloat("font_scale", 1f).coerceIn(0.85f, 1.3f)
        dynamicColor = sp.getBoolean("dynamic_color", true)
        themeMode = runCatching { ThemeMode.valueOf(sp.getString("theme_mode", "SYSTEM") ?: "SYSTEM") }
            .getOrDefault(ThemeMode.SYSTEM)
        savedScores = sp.getStringSet("saved_scores", emptySet())?.toSet() ?: emptySet()
        customScores = loadCustomScores()
        bestFlashStreak = sp.getInt("best_flash", 0)
        bestEarStreak = sp.getInt("best_ear", 0)
        flashAnswered = sp.getInt("flash_answered", 0)
        flashCorrect = sp.getInt("flash_correct", 0)
        earAnswered = sp.getInt("ear_answered", 0)
        earCorrect = sp.getInt("ear_correct", 0)
        dailyGoal = sp.getInt("daily_goal", 10).coerceIn(3, 100)
        dailyDate = sp.getString("daily_date", "") ?: ""
        dailyCount = sp.getInt("daily_count", 0)
        dailyStreak = sp.getInt("daily_streak", 0)
        flashLetterStats = loadStats("flash_letter_stats")
        earIntervalStats = loadStats("ear_interval_stats")
        oudTuning = sp.getString("oud_tuning", "arabic") ?: "arabic"
        guitarTuning = sp.getString("guitar_tuning", "standard") ?: "standard"
        guitarCapo = sp.getInt("guitar_capo", 0).coerceIn(0, 9)
        droneLevel = sp.getFloat("drone_level", 0.35f).coerceIn(0f, 1f)
    }
}
