package com.lumina.reader.data.repository

import android.content.Context
import android.net.Uri
import com.lumina.reader.data.local.entity.BookEntity
import com.lumina.reader.data.local.entity.HighlightEntity
import com.lumina.reader.epub.model.TocItem
import com.lumina.reader.ui.i18n.IndonesianStrings
import com.lumina.reader.ui.i18n.LuminaStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate

object MarkdownExporter {

    fun buildHighlightsMarkdown(
        book: BookEntity,
        toc: List<TocItem>,
        highlights: List<HighlightEntity>,
        strings: LuminaStrings = IndonesianStrings
    ): String {
        val sb = StringBuilder()
        sb.appendLine("# ${book.title}")
        sb.appendLine()
        sb.appendLine("- **${strings.mdAuthorLabel}**: ${book.author}")
        if (!book.seriesName.isNullOrBlank()) {
            val idxStr = book.seriesIndex?.let { idx ->
                if (idx % 1f == 0f) " #${idx.toInt()}" else " #$idx"
            }.orEmpty()
            sb.appendLine("- **${strings.mdSeriesLabel}**: ${book.seriesName}$idxStr")
        }
        sb.appendLine("- **${strings.mdExportedLabel}**: ${LocalDate.now()}")
        sb.appendLine("- **${strings.mdTotalHighlightsLabel}**: ${highlights.size}")
        sb.appendLine()
        sb.appendLine("---")
        sb.appendLine()

        val grouped = highlights
            .sortedWith(compareBy<HighlightEntity> { it.chapterIndex }.thenBy { it.paragraphIndex }.thenBy { it.startOffset })
            .groupBy { it.chapterIndex }

        for ((chapterIdx, items) in grouped) {
            val chapterTitle = toc.firstOrNull { it.chapterIndex == chapterIdx }?.title
                ?: strings.chapterFallback(chapterIdx + 1)
            sb.appendLine("## $chapterTitle")
            sb.appendLine()
            for (hl in items) {
                val cleanQuote = hl.selectedText.replace("\n", "\n> ").trim()
                sb.appendLine("> $cleanQuote")
                sb.appendLine()
                if (!hl.note.isNullOrBlank()) {
                    sb.appendLine("**${strings.mdNoteLabel}:** ${hl.note.trim()}")
                    sb.appendLine()
                }
            }
        }
        return sb.toString()
    }

    suspend fun exportHighlightsToUri(
        context: Context,
        uri: Uri,
        book: BookEntity,
        toc: List<TocItem>,
        highlights: List<HighlightEntity>,
        strings: LuminaStrings = IndonesianStrings
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val content = buildHighlightsMarkdown(book, toc, highlights, strings)
            val stream = context.contentResolver.openOutputStream(uri)
                ?: throw IOException(strings.mdOpenOutputError)
            stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(content)
            }
            Result.success(highlights.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
