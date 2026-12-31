package com.lumina.reader.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String,
    val language: String?,
    val filePath: String,
    val coverPath: String?,
    val totalChapters: Int,
    val estimatedTotalWords: Int,
    val currentChapterIndex: Int = 0,
    val currentParagraphIndex: Int = 0,
    val currentCharOffset: Int = 0,
    val progressPercent: Float = 0f,
    val addedAt: Long,
    val lastReadAt: Long? = null,
    val sourcePath: String? = null,
    val seriesName: String? = null,
    val seriesIndex: Float? = null
)
