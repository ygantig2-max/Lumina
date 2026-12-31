package com.lumina.reader.data.repository

import com.lumina.reader.data.local.entity.BookEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupManagerTest {
    @Test fun samplingCapsDimensionsAndChapterBudget() {
        assertEquals(1, imageSample(800, 600, 480000))
        assertEquals(2, imageSample(1601, 600, 2000000))
        assertEquals(4, imageSample(1600, 1600, 160000))
    }

    private val book = BookEntity("a", "Title", "Author", null, "", null, 2, 90, addedAt = 1)

    @Test fun legacyBackupRequiresUniqueEditionOrExactId() {
        val editions = listOf(book, book.copy(id = "b"))
        assertNull(BackupManager.matchBook(editions, "old", "Title", "Author"))
        assertEquals(book, BackupManager.matchBook(editions, "a", "Title", "Author"))
        assertEquals(book, BackupManager.matchBook(listOf(book), "old", " title ", "AUTHOR"))
    }
}
