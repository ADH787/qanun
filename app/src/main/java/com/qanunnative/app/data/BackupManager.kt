package com.qanunnative.app.data

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.qanunnative.app.audio.RecorderEngine
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Export/import settings, saved scores and recordings as a single zip archive. */
object BackupManager {
    private const val PREFS_ENTRY = "qanun-prefs.xml"
    private const val RECORDINGS = "recordings/"

    fun backup(context: Context, uri: Uri): Result<Int> = runCatching {
        val prefsFile = File(context.applicationInfo.dataDir, "shared_prefs/qanun.xml")
        val recordings = RecorderEngine(context).folder
        var count = 0
        context.contentResolver.openOutputStream(uri)?.use { out ->
            ZipOutputStream(out).use { zip ->
                if (prefsFile.exists()) {
                    zip.putNextEntry(ZipEntry(PREFS_ENTRY))
                    prefsFile.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                    count++
                }
                recordings.listFiles()?.filter { it.isFile && it.extension.lowercase() == "wav" }?.forEach { file ->
                    zip.putNextEntry(ZipEntry(RECORDINGS + file.name))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                    count++
                }
            }
        } ?: error("Could not open the destination file")
        count
    }

    fun restore(context: Context, uri: Uri, prefs: QanunPrefs): Result<Int> = runCatching {
        val recordings = RecorderEngine(context).folder.apply { mkdirs() }
        var count = 0
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zip ->
                var entry: ZipEntry? = zip.nextEntry
                while (entry != null) {
                    val name = entry.name
                    if (!entry.isDirectory) {
                        if (name == PREFS_ENTRY) {
                            applyPrefsXml(context, zip)
                            count++
                        } else if (name.startsWith(RECORDINGS) && name.endsWith(".wav", ignoreCase = true)) {
                            val safe = File(name.substringAfterLast('/')).name
                            if (safe.isNotBlank()) {
                                File(recordings, safe).outputStream().use { out -> zip.copyTo(out) }
                                count++
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } ?: error("Could not open the backup file")
        prefs.reload()
        count
    }

    private fun applyPrefsXml(context: Context, input: java.io.InputStream) {
        val sp = context.getSharedPreferences("qanun", Context.MODE_PRIVATE)
        val editor = sp.edit()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null)
        var lastTag = ""
        var lastName: String? = null
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    lastTag = parser.name.substringAfter(':')
                    if (lastTag == "string" || lastTag == "int" || lastTag == "long" || lastTag == "float" || lastTag == "boolean") {
                        lastName = parser.getAttributeValue(null, "name")
                    }
                }
                XmlPullParser.TEXT -> {
                    val text = parser.text ?: ""
                    val key = lastName
                    if (key != null) {
                        when (lastTag) {
                            "string" -> editor.putString(key, text)
                            "int" -> text.toIntOrNull()?.let { editor.putInt(key, it) }
                            "long" -> text.toLongOrNull()?.let { editor.putLong(key, it) }
                            "float" -> text.toFloatOrNull()?.let { editor.putFloat(key, it) }
                            "boolean" -> editor.putBoolean(key, text.equals("true", true))
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.substringAfter(':')
                    if (tag == "string" || tag == "int" || tag == "long" || tag == "float" || tag == "boolean") {
                        lastName = null
                    }
                    lastTag = ""
                }
            }
            event = parser.next()
        }
        editor.apply()
    }
}
