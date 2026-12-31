package com.lumina.reader.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.lumina.reader.data.preferences.ReaderSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

data class CustomFontEntry(
    val displayName: String,
    val filePath: String
)

object CustomFontManager {

    private val familyCache = ConcurrentHashMap<String, FontFamily>()

    private fun fontsDir(context: Context): File =
        File(context.filesDir, "fonts").apply { if (!exists()) mkdirs() }

    fun listCustomFonts(context: Context): List<CustomFontEntry> {
        val dir = fontsDir(context)
        val files = dir.listFiles { f ->
            f.isFile && (f.extension.equals("ttf", ignoreCase = true) ||
                f.extension.equals("otf", ignoreCase = true))
        } ?: return emptyList()

        return files
            .sortedBy { it.name.lowercase() }
            .map { file ->
                CustomFontEntry(
                    displayName = formatFontDisplayName(file.nameWithoutExtension),
                    filePath = file.absolutePath
                )
            }
    }

    suspend fun importFont(context: Context, uri: Uri): Result<CustomFontEntry> =
        withContext(Dispatchers.IO) {
            try {
                val rawName = queryDisplayName(context, uri) ?: "CustomFont_${System.currentTimeMillis()}.ttf"
                val ext = rawName.substringAfterLast('.', "").lowercase()
                if (ext != "ttf" && ext != "otf") {
                    return@withContext Result.failure(
                        IllegalArgumentException("Format tidak didukung. Pilih file font .ttf atau .otf.")
                    )
                }

                val safeBase = rawName.substringBeforeLast('.')
                    .replace(Regex("[^A-Za-z0-9._ -]"), "_")
                    .trim()
                    .ifBlank { "CustomFont_${System.currentTimeMillis()}" }
                val destFile = File(fontsDir(context), "$safeBase.$ext")

                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: throw IOException("Tidak dapat membuka file font.")
                inputStream.use { input ->
                    destFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }

                // Validasi bahwa Android Typeface benar-benar dapat membaca file font ini
                val parsed = runCatching { Typeface.createFromFile(destFile) }.getOrNull()
                if (parsed == null) {
                    destFile.delete()
                    return@withContext Result.failure(
                        IOException("File font rusak atau tidak dapat dibaca oleh sistem.")
                    )
                }

                familyCache.remove(destFile.absolutePath)
                Result.success(
                    CustomFontEntry(
                        displayName = formatFontDisplayName(destFile.nameWithoutExtension),
                        filePath = destFile.absolutePath
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun deleteFont(filePath: String): Boolean {
        familyCache.remove(filePath)
        val file = File(filePath)
        return if (file.exists()) file.delete() else false
    }

    fun resolveFontFamily(settings: ReaderSettings): FontFamily {
        val customPath = settings.customFontPath
        if (!customPath.isNullOrBlank()) {
            familyCache[customPath]?.let { return it }
            val file = File(customPath)
            if (file.exists() && file.isFile) {
                val loaded = runCatching { FontFamily(Font(file)) }.getOrNull()
                if (loaded != null) {
                    familyCache[customPath] = loaded
                    return loaded
                }
            }
        }
        return settings.fontFamily.fontFamily
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
    }

    private fun formatFontDisplayName(rawBase: String): String {
        return rawBase
            .replace('_', ' ')
            .replace('-', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "Font Kustom" }
    }
}
