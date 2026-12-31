package com.lumina.reader.data.repository

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.lumina.reader.data.local.dao.BookDao
import com.lumina.reader.data.local.dao.ReaderDao
import com.lumina.reader.data.local.dao.ShelfDao
import com.lumina.reader.data.local.entity.BookShelfCrossRef
import com.lumina.reader.data.local.entity.ShelfEntity
import com.lumina.reader.data.local.entity.BookEntity
import com.lumina.reader.data.local.entity.BookmarkEntity
import com.lumina.reader.data.local.entity.HighlightEntity
import com.lumina.reader.data.local.entity.ReadingSessionEntity
import com.lumina.reader.data.preferences.LibrarySortOrder
import com.lumina.reader.epub.EpubParser
import com.lumina.reader.epub.model.ContentBlock
import com.lumina.reader.epub.model.ParsedChapter
import com.lumina.reader.epub.model.ParsedEpubBook
import com.lumina.reader.epub.model.SpineItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.util.UUID

class BookRepository(
    private val context: Context,
    private val bookDao: BookDao,
    private val readerDao: ReaderDao,
    private val shelfDao: ShelfDao,
    private val epubParser: EpubParser
) {
    private val excludedPaths = context.getSharedPreferences("excluded_epubs", Context.MODE_PRIVATE)
    private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val booksDir: File
        get() = File(context.filesDir, "books").apply { if (!exists()) mkdirs() }

    private val coversDir: File
        get() = File(context.filesDir, "covers").apply { if (!exists()) mkdirs() }

    fun observeBooks(sortOrder: LibrarySortOrder): Flow<List<BookEntity>> = when (sortOrder) {
        LibrarySortOrder.LAST_READ -> bookDao.observeBooksByLastRead()
        LibrarySortOrder.TITLE -> bookDao.observeBooksByTitle()
        LibrarySortOrder.NEWEST -> bookDao.observeBooksByNewest()
    }

    fun observeBook(bookId: String): Flow<BookEntity?> = bookDao.observeBookById(bookId)

    suspend fun getBook(bookId: String): BookEntity? = bookDao.getBookById(bookId)

    suspend fun scanAndImportDeviceEpubs(): Int = withContext(Dispatchers.IO) {
        val discovered = EpubAutoScanner.scanDeviceForEpubFiles(context)
        if (discovered.isEmpty()) return@withContext 0

        val existingPaths = bookDao.getAllSourcePaths().toHashSet()
        var importedCount = 0

        for (file in discovered) {
            val path = file.absolutePath
            if (path in existingPaths || excludedPaths.contains(path)) continue

            val bookId = UUID.randomUUID().toString()
            var coverPath: String? = null
            try {
                val parsed = epubParser.parseBook(
                    epubFile = file,
                    coverOutputDir = coversDir,
                    bookId = bookId
                )
                coverPath = parsed.coverPath
                if (parsed.spine.isEmpty()) continue

                val entity = BookEntity(
                    id = bookId,
                    title = parsed.metadata.title,
                    author = parsed.metadata.author,
                    language = parsed.metadata.language,
                    filePath = path,
                    coverPath = parsed.coverPath,
                    totalChapters = parsed.spine.size,
                    estimatedTotalWords = parsed.estimatedTotalWords,
                    addedAt = file.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis(),
                    sourcePath = path,
                    seriesName = parsed.metadata.seriesName,
                    seriesIndex = parsed.metadata.seriesIndex
                )
                bookDao.insertBook(entity)
                existingPaths += path
                importedCount++
            } catch (_: Exception) {
                coverPath?.let { p -> File(p).takeIf { it.exists() }?.delete() }
            }
        }
        importedCount
    }

    suspend fun importEpub(uri: Uri): Result<BookEntity> = withContext(Dispatchers.IO) {
        val bookId = UUID.randomUUID().toString()
        val destFile = File(booksDir, "$bookId.epub")
        var coverPath: String? = null

        try {
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: throw IOException("Tidak dapat membuka file EPUB yang dipilih.")

            inputStream.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }

            val parsed = epubParser.parseBook(
                epubFile = destFile,
                coverOutputDir = coversDir,
                bookId = bookId
            )
            coverPath = parsed.coverPath

            if (parsed.spine.isEmpty()) {
                throw IOException("File EPUB tidak memiliki konten bab yang dapat dibaca.")
            }

            val entity = BookEntity(
                id = bookId,
                title = parsed.metadata.title,
                author = parsed.metadata.author,
                language = parsed.metadata.language,
                filePath = destFile.absolutePath,
                coverPath = parsed.coverPath,
                totalChapters = parsed.spine.size,
                estimatedTotalWords = parsed.estimatedTotalWords,
                addedAt = System.currentTimeMillis(),
                sourcePath = null,
                seriesName = parsed.metadata.seriesName,
                seriesIndex = parsed.metadata.seriesIndex
            )
            bookDao.insertBook(entity)
            Result.success(entity)
        } catch (e: Exception) {
            if (destFile.exists()) destFile.delete()
            coverPath?.let { path -> File(path).takeIf { it.exists() }?.delete() }
            Result.failure(e)
        }
    }

    suspend fun deleteBook(book: BookEntity) = withContext(Dispatchers.IO) {
        book.sourcePath?.let { excludedPaths.edit().putBoolean(it, true).apply() }
        bookDao.deleteBook(book)
        // Hanya hapus file .epub jika itu salinan internal (bukan file asli hasil auto-scan)
        if (book.sourcePath == null) {
            File(book.filePath).takeIf { it.exists() }?.delete()
        }
        book.coverPath?.let { path -> File(path).takeIf { it.exists() }?.delete() }
    }

    suspend fun loadParsedBook(book: BookEntity): ParsedEpubBook = withContext(Dispatchers.IO) {
        epubParser.parseBook(
            epubFile = File(book.filePath),
            coverOutputDir = coversDir,
            bookId = book.id
        )
    }

    suspend fun loadChapter(
        book: BookEntity,
        spineItem: SpineItem,
        fallbackTitle: String? = null
    ): ParsedChapter = withContext(Dispatchers.IO) {
        epubParser.parseChapter(
            epubFile = File(book.filePath),
            spineItem = spineItem,
            fallbackTitle = fallbackTitle
        )
    }

    suspend fun loadChapterImages(
        book: BookEntity,
        blocks: List<ContentBlock>
    ): Map<String, ImageBitmap> = withContext(Dispatchers.IO) {
        val imagePaths = blocks.filterIsInstance<ContentBlock.Image>()
            .map { it.entryPath }
            .toSet()
        if (imagePaths.isEmpty()) return@withContext emptyMap()

        val decoded = HashMap<String, ImageBitmap>()
        // Reserve room for the current chapter, both neighbors and page buffers.
        val budget = minOf(Runtime.getRuntime().maxMemory() / 10, 32L * 1024 * 1024)
        val pixels = (budget / 4 / imagePaths.size).coerceAtLeast(1)
        epubParser.forEachImage(File(book.filePath), imagePaths) { path, open ->
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            open().use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                val sample = imageSample(bounds.outWidth, bounds.outHeight, pixels)
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = open().use { BitmapFactory.decodeStream(it, null, opts) }
                if (bmp != null) decoded[path] = bmp.asImageBitmap()
            }
        }
        decoded
    }

    suspend fun updateProgress(
        bookId: String,
        chapterIndex: Int,
        paragraphIndex: Int,
        charOffset: Int,
        progressPercent: Float
    ) = withContext(Dispatchers.IO) {
        bookDao.updateProgress(
            bookId = bookId,
            chapterIndex = chapterIndex,
            paragraphIndex = paragraphIndex,
            charOffset = charOffset.coerceAtLeast(0),
            progressPercent = progressPercent.coerceIn(0f, 100f),
            lastReadAt = System.currentTimeMillis()
        )
    }

    /**
     * Menyimpan posisi baca pada scope aplikasi yang tidak ikut dibatalkan saat ViewModel di-clear.
     */
    fun flushProgressPersistent(
        bookId: String,
        chapterIndex: Int,
        paragraphIndex: Int,
        charOffset: Int,
        progressPercent: Float
    ) {
        persistenceScope.launch {
            bookDao.updateProgress(
                bookId = bookId,
                chapterIndex = chapterIndex,
                paragraphIndex = paragraphIndex,
                charOffset = charOffset.coerceAtLeast(0),
                progressPercent = progressPercent.coerceIn(0f, 100f),
                lastReadAt = System.currentTimeMillis()
            )
        }
    }

    fun observeBookmarks(bookId: String): Flow<List<BookmarkEntity>> = readerDao.observeBookmarks(bookId)

    suspend fun addBookmark(bookmark: BookmarkEntity): Long = readerDao.insertBookmark(bookmark)

    suspend fun deleteBookmark(bookmark: BookmarkEntity) = readerDao.deleteBookmark(bookmark)

    fun observeHighlights(bookId: String): Flow<List<HighlightEntity>> = readerDao.observeHighlights(bookId)

    fun observeChapterHighlights(bookId: String, chapterIndex: Int): Flow<List<HighlightEntity>> =
        readerDao.observeChapterHighlights(bookId, chapterIndex)

    suspend fun addHighlight(highlight: HighlightEntity): Long = readerDao.insertHighlight(highlight)

    suspend fun updateHighlightNote(id: Long, note: String?) = readerDao.updateHighlightNote(id, note)

    suspend fun updateHighlightColor(id: Long, colorName: String) = readerDao.updateHighlightColor(id, colorName)

    suspend fun deleteHighlight(highlight: HighlightEntity) = readerDao.deleteHighlight(highlight)

    suspend fun recordReadingDuration(bookId: String, additionalSeconds: Long) = withContext(Dispatchers.IO) {
        if (additionalSeconds <= 0L) return@withContext
        val today = LocalDate.now().toEpochDay()
        val existing = readerDao.getSession(bookId, today)
        val updated = if (existing != null) {
            existing.copy(
                durationSeconds = existing.durationSeconds + additionalSeconds,
                updatedAt = System.currentTimeMillis()
            )
        } else {
            ReadingSessionEntity(
                bookId = bookId,
                dateEpochDay = today,
                durationSeconds = additionalSeconds,
                updatedAt = System.currentTimeMillis()
            )
        }
        readerDao.upsertSession(updated)
    }

    fun observeTotalReadingSeconds(): Flow<Long> = readerDao.observeTotalReadingSeconds()

    fun observeBookReadingSeconds(bookId: String): Flow<Long> = readerDao.observeBookReadingSeconds(bookId)

    fun observeActiveReadingDays(): Flow<List<Long>> = readerDao.observeActiveReadingDays()

    // Fase 4: Rak Kustom
    fun observeShelves(): Flow<List<ShelfEntity>> = shelfDao.observeShelves()

    fun observeBookShelfCrossRefs(): Flow<List<BookShelfCrossRef>> = shelfDao.observeAllCrossRefs()

    suspend fun createShelf(name: String): Long? = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return@withContext null
        shelfDao.insertShelf(ShelfEntity(name = trimmed, createdAt = System.currentTimeMillis()))
    }

    suspend fun deleteShelf(shelf: ShelfEntity) = withContext(Dispatchers.IO) {
        shelfDao.deleteShelf(shelf)
    }

    suspend fun setBookInShelf(bookId: String, shelfId: Long, included: Boolean) = withContext(Dispatchers.IO) {
        if (included) {
            shelfDao.insertCrossRef(BookShelfCrossRef(bookId = bookId, shelfId = shelfId))
        } else {
            shelfDao.deleteCrossRef(bookId = bookId, shelfId = shelfId)
        }
    }

    // Fase 4: Backup & Restore JSON Lokal
    suspend fun exportBackupToUri(uri: Uri): Result<Int> =
        BackupManager.exportBackup(context, uri, bookDao, readerDao, shelfDao)

    suspend fun importBackupFromUri(uri: Uri): Result<BackupRestoreSummary> =
        BackupManager.importBackup(context, uri, com.lumina.reader.data.local.LuminaDatabase.getInstance(context))
}

internal fun imageSample(width: Int, height: Int, pixels: Long): Int {
    var sample = 1
    while (sample < (1 shl 30)) {
        val w = (width - 1L) / sample + 1
        val h = (height - 1L) / sample + 1
        if (w <= 1600 && h <= 1600 && w * h <= pixels) break
        sample *= 2
    }
    return sample
}
