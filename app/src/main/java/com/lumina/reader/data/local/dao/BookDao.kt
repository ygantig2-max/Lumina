package com.lumina.reader.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.lumina.reader.data.local.entity.BookEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {

    @Query(
        """
        SELECT * FROM books
        ORDER BY CASE WHEN lastReadAt IS NULL THEN 1 ELSE 0 END,
                 lastReadAt DESC,
                 addedAt DESC
        """
    )
    fun observeBooksByLastRead(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books ORDER BY title COLLATE NOCASE ASC")
    fun observeBooksByTitle(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books ORDER BY addedAt DESC")
    fun observeBooksByNewest(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :bookId LIMIT 1")
    suspend fun getBookById(bookId: String): BookEntity?

    @Query("SELECT * FROM books WHERE id = :bookId LIMIT 1")
    fun observeBookById(bookId: String): Flow<BookEntity?>

    @Query("SELECT sourcePath FROM books WHERE sourcePath IS NOT NULL")
    suspend fun getAllSourcePaths(): List<String>

    @Query("SELECT * FROM books")
    suspend fun getAllBooksSync(): List<BookEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity)

    @Query(
        """
        UPDATE books
        SET currentChapterIndex = :chapterIndex,
            currentParagraphIndex = :paragraphIndex,
            currentCharOffset = :charOffset,
            progressPercent = :progressPercent,
            lastReadAt = :lastReadAt
        WHERE id = :bookId
        """
    )
    suspend fun updateProgress(
        bookId: String,
        chapterIndex: Int,
        paragraphIndex: Int,
        charOffset: Int,
        progressPercent: Float,
        lastReadAt: Long
    )

    @Delete
    suspend fun deleteBook(book: BookEntity)
}
