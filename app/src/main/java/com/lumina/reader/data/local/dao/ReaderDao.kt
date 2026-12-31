package com.lumina.reader.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.lumina.reader.data.local.entity.BookmarkEntity
import com.lumina.reader.data.local.entity.HighlightEntity
import com.lumina.reader.data.local.entity.ReadingSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReaderDao {

    @Query("SELECT * FROM bookmarks WHERE bookId = :bookId ORDER BY chapterIndex ASC, paragraphIndex ASC")
    fun observeBookmarks(bookId: String): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Delete
    suspend fun deleteBookmark(bookmark: BookmarkEntity)

    @Query("SELECT * FROM highlights WHERE bookId = :bookId ORDER BY chapterIndex ASC, paragraphIndex ASC, startOffset ASC")
    fun observeHighlights(bookId: String): Flow<List<HighlightEntity>>

    @Query("SELECT * FROM highlights WHERE bookId = :bookId AND chapterIndex = :chapterIndex ORDER BY paragraphIndex ASC, startOffset ASC")
    fun observeChapterHighlights(bookId: String, chapterIndex: Int): Flow<List<HighlightEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHighlight(highlight: HighlightEntity): Long

    @Query("UPDATE highlights SET note = :note WHERE id = :id")
    suspend fun updateHighlightNote(id: Long, note: String?)

    @Query("UPDATE highlights SET colorName = :colorName WHERE id = :id")
    suspend fun updateHighlightColor(id: Long, colorName: String)

    @Delete
    suspend fun deleteHighlight(highlight: HighlightEntity)

    @Query("SELECT * FROM reading_sessions WHERE bookId = :bookId AND dateEpochDay = :dateEpochDay LIMIT 1")
    suspend fun getSession(bookId: String, dateEpochDay: Long): ReadingSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: ReadingSessionEntity)

    @Query("SELECT COALESCE(SUM(durationSeconds), 0) FROM reading_sessions")
    fun observeTotalReadingSeconds(): Flow<Long>

    @Query("SELECT COALESCE(SUM(durationSeconds), 0) FROM reading_sessions WHERE bookId = :bookId")
    fun observeBookReadingSeconds(bookId: String): Flow<Long>

    @Query("SELECT DISTINCT dateEpochDay FROM reading_sessions WHERE durationSeconds >= 30 ORDER BY dateEpochDay DESC")
    fun observeActiveReadingDays(): Flow<List<Long>>

    @Query("SELECT * FROM bookmarks")
    suspend fun getAllBookmarksSync(): List<BookmarkEntity>

    @Query("SELECT * FROM highlights")
    suspend fun getAllHighlightsSync(): List<HighlightEntity>

    @Query("SELECT * FROM reading_sessions")
    suspend fun getAllSessionsSync(): List<ReadingSessionEntity>
}
