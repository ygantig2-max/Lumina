package com.lumina.reader.data.repository

import android.content.Context
import android.net.Uri
import com.lumina.reader.data.local.dao.BookDao
import com.lumina.reader.data.local.dao.ReaderDao
import com.lumina.reader.data.local.dao.ShelfDao
import com.lumina.reader.data.local.entity.BookShelfCrossRef
import com.lumina.reader.data.local.entity.BookmarkEntity
import com.lumina.reader.data.local.entity.HighlightEntity
import com.lumina.reader.data.local.entity.ReadingSessionEntity
import com.lumina.reader.data.local.entity.ShelfEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

data class BackupRestoreSummary(
    val progressRestored: Int,
    val bookmarksRestored: Int,
    val highlightsRestored: Int,
    val shelvesRestored: Int
)

object BackupManager {

    private const val BACKUP_FORMAT_VERSION = 1

    suspend fun exportBackup(
        context: Context,
        uri: Uri,
        bookDao: BookDao,
        readerDao: ReaderDao,
        shelfDao: ShelfDao
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val books = bookDao.getAllBooksSync()
            val bookmarks = readerDao.getAllBookmarksSync()
            val highlights = readerDao.getAllHighlightsSync()
            val sessions = readerDao.getAllSessionsSync()
            val shelves = shelfDao.getAllShelvesSync()
            val crossRefs = shelfDao.getAllCrossRefsSync()

            val root = JSONObject().apply {
                put("app", "Lumina")
                put("version", BACKUP_FORMAT_VERSION)
                put("exportedAt", System.currentTimeMillis())

                put("books", JSONArray().apply {
                    books.forEach { b ->
                        put(JSONObject().apply {
                            put("id", b.id)
                            put("title", b.title)
                            put("author", b.author)
                            put("currentChapterIndex", b.currentChapterIndex)
                            put("currentParagraphIndex", b.currentParagraphIndex)
                            put("currentCharOffset", b.currentCharOffset)
                            put("progressPercent", b.progressPercent.toDouble())
                            if (b.lastReadAt != null) put("lastReadAt", b.lastReadAt)
                        })
                    }
                })

                put("bookmarks", JSONArray().apply {
                    bookmarks.forEach { bm ->
                        put(JSONObject().apply {
                            put("bookId", bm.bookId)
                            put("chapterIndex", bm.chapterIndex)
                            put("paragraphIndex", bm.paragraphIndex)
                            put("chapterTitle", bm.chapterTitle)
                            put("excerpt", bm.excerpt)
                            put("createdAt", bm.createdAt)
                        })
                    }
                })

                put("highlights", JSONArray().apply {
                    highlights.forEach { hl ->
                        put(JSONObject().apply {
                            put("bookId", hl.bookId)
                            put("chapterIndex", hl.chapterIndex)
                            put("paragraphIndex", hl.paragraphIndex)
                            put("startOffset", hl.startOffset)
                            put("endOffset", hl.endOffset)
                            put("selectedText", hl.selectedText)
                            put("colorName", hl.colorName)
                            if (hl.note != null) put("note", hl.note)
                            put("createdAt", hl.createdAt)
                        })
                    }
                })

                put("sessions", JSONArray().apply {
                    sessions.forEach { s ->
                        put(JSONObject().apply {
                            put("bookId", s.bookId)
                            put("dateEpochDay", s.dateEpochDay)
                            put("durationSeconds", s.durationSeconds)
                            put("updatedAt", s.updatedAt)
                        })
                    }
                })

                put("shelves", JSONArray().apply {
                    shelves.forEach { sh ->
                        put(JSONObject().apply {
                            put("id", sh.id)
                            put("name", sh.name)
                            put("createdAt", sh.createdAt)
                        })
                    }
                })

                put("bookShelves", JSONArray().apply {
                    crossRefs.forEach { ref ->
                        put(JSONObject().apply {
                            put("bookId", ref.bookId)
                            put("shelfId", ref.shelfId)
                        })
                    }
                })
            }

            val stream = context.contentResolver.openOutputStream(uri)
                ?: throw IOException("Tidak dapat membuat file backup JSON.")
            stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(root.toString(2))
            }
            Result.success(books.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importBackup(
        context: Context,
        uri: Uri,
        bookDao: BookDao,
        readerDao: ReaderDao,
        shelfDao: ShelfDao
    ): Result<BackupRestoreSummary> = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw IOException("Tidak dapat membaca file backup.")
            val rawJson = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = JSONObject(rawJson)
            if (root.optString("app") != "Lumina") {
                throw IllegalArgumentException("File ini bukan backup Lumina yang valid.")
            }

            val localBooks = bookDao.getAllBooksSync()
            val localById = localBooks.associateBy { it.id }
            val localByKey = localBooks.associateBy { "${it.title.trim().lowercase()}|${it.author.trim().lowercase()}" }

            // Pemetaan oldBookId -> localBookId agar tetap cocok walau EPUB diimpor ulang di perangkat baru
            val idMap = HashMap<String, String>()
            var progressRestored = 0

            val booksArr = root.optJSONArray("books") ?: JSONArray()
            for (i in 0 until booksArr.length()) {
                val obj = booksArr.getJSONObject(i)
                val oldId = obj.optString("id")
                val key = "${obj.optString("title").trim().lowercase()}|${obj.optString("author").trim().lowercase()}"
                val matched = localById[oldId] ?: localByKey[key] ?: continue
                idMap[oldId] = matched.id

                bookDao.updateProgress(
                    bookId = matched.id,
                    chapterIndex = obj.optInt("currentChapterIndex", matched.currentChapterIndex),
                    paragraphIndex = obj.optInt("currentParagraphIndex", matched.currentParagraphIndex),
                    charOffset = obj.optInt("currentCharOffset", matched.currentCharOffset),
                    progressPercent = obj.optDouble("progressPercent", matched.progressPercent.toDouble()).toFloat(),
                    lastReadAt = obj.optLong("lastReadAt", System.currentTimeMillis())
                )
                progressRestored++
            }

            // Pulihkan Rak Kustom (dedup by name)
            val existingShelves = shelfDao.getAllShelvesSync()
            val shelfByName = existingShelves.associateBy { it.name.trim().lowercase() }.toMutableMap()
            val shelfIdMap = HashMap<Long, Long>()
            var shelvesRestored = 0

            val shelvesArr = root.optJSONArray("shelves") ?: JSONArray()
            for (i in 0 until shelvesArr.length()) {
                val obj = shelvesArr.getJSONObject(i)
                val oldShelfId = obj.optLong("id")
                val name = obj.optString("name").trim()
                if (name.isEmpty()) continue
                val existing = shelfByName[name.lowercase()]
                val targetId = if (existing != null) {
                    existing.id
                } else {
                    val insertedId = shelfDao.insertShelf(
                        ShelfEntity(
                            name = name,
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                    shelfByName[name.lowercase()] = ShelfEntity(insertedId, name, System.currentTimeMillis())
                    shelvesRestored++
                    insertedId
                }
                shelfIdMap[oldShelfId] = targetId
            }

            val crossArr = root.optJSONArray("bookShelves") ?: JSONArray()
            for (i in 0 until crossArr.length()) {
                val obj = crossArr.getJSONObject(i)
                val mappedBookId = idMap[obj.optString("bookId")] ?: continue
                val mappedShelfId = shelfIdMap[obj.optLong("shelfId")] ?: continue
                shelfDao.insertCrossRef(BookShelfCrossRef(bookId = mappedBookId, shelfId = mappedShelfId))
            }

            // Pulihkan Bookmark (hindari duplikat pada posisi yang sama)
            val existingBookmarks = readerDao.getAllBookmarksSync()
                .map { "${it.bookId}|${it.chapterIndex}|${it.paragraphIndex}" }
                .toHashSet()
            var bookmarksRestored = 0
            val bmArr = root.optJSONArray("bookmarks") ?: JSONArray()
            for (i in 0 until bmArr.length()) {
                val obj = bmArr.getJSONObject(i)
                val mappedBookId = idMap[obj.optString("bookId")] ?: continue
                val ch = obj.optInt("chapterIndex")
                val pIdx = obj.optInt("paragraphIndex")
                val dedupKey = "$mappedBookId|$ch|$pIdx"
                if (dedupKey in existingBookmarks) continue
                readerDao.insertBookmark(
                    BookmarkEntity(
                        bookId = mappedBookId,
                        chapterIndex = ch,
                        paragraphIndex = pIdx,
                        chapterTitle = obj.optString("chapterTitle"),
                        excerpt = obj.optString("excerpt"),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
                existingBookmarks += dedupKey
                bookmarksRestored++
            }

            // Pulihkan Highlight (hindari duplikat pada rentang yang sama)
            val existingHighlights = readerDao.getAllHighlightsSync()
                .map { "${it.bookId}|${it.chapterIndex}|${it.paragraphIndex}|${it.startOffset}|${it.endOffset}" }
                .toHashSet()
            var highlightsRestored = 0
            val hlArr = root.optJSONArray("highlights") ?: JSONArray()
            for (i in 0 until hlArr.length()) {
                val obj = hlArr.getJSONObject(i)
                val mappedBookId = idMap[obj.optString("bookId")] ?: continue
                val ch = obj.optInt("chapterIndex")
                val pIdx = obj.optInt("paragraphIndex")
                val start = obj.optInt("startOffset")
                val end = obj.optInt("endOffset")
                val dedupKey = "$mappedBookId|$ch|$pIdx|$start|$end"
                if (dedupKey in existingHighlights) continue
                readerDao.insertHighlight(
                    HighlightEntity(
                        bookId = mappedBookId,
                        chapterIndex = ch,
                        paragraphIndex = pIdx,
                        startOffset = start,
                        endOffset = end,
                        selectedText = obj.optString("selectedText"),
                        colorName = obj.optString("colorName", "AMBER"),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        note = if (obj.has("note") && !obj.isNull("note")) obj.optString("note") else null
                    )
                )
                existingHighlights += dedupKey
                highlightsRestored++
            }

            // Pulihkan Sesi Baca (ambil durasi maksimum per hari agar tidak terlipat ganda)
            val sessArr = root.optJSONArray("sessions") ?: JSONArray()
            for (i in 0 until sessArr.length()) {
                val obj = sessArr.getJSONObject(i)
                val mappedBookId = idMap[obj.optString("bookId")] ?: continue
                val day = obj.optLong("dateEpochDay")
                val dur = obj.optLong("durationSeconds")
                val existing = readerDao.getSession(mappedBookId, day)
                if (existing == null || dur > existing.durationSeconds) {
                    readerDao.upsertSession(
                        ReadingSessionEntity(
                            id = existing?.id ?: 0L,
                            bookId = mappedBookId,
                            dateEpochDay = day,
                            durationSeconds = dur,
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            Result.success(
                BackupRestoreSummary(
                    progressRestored = progressRestored,
                    bookmarksRestored = bookmarksRestored,
                    highlightsRestored = highlightsRestored,
                    shelvesRestored = shelvesRestored
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
