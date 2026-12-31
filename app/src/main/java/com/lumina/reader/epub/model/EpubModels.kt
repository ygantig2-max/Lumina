package com.lumina.reader.epub.model

import androidx.compose.ui.text.AnnotatedString

const val FOOTNOTE_ANNOTATION_TAG = "lumina_footnote"

data class EpubMetadata(
    val title: String,
    val author: String,
    val language: String? = null,
    val seriesName: String? = null,
    val seriesIndex: Float? = null
)

data class SpineItem(
    val index: Int,
    val idRef: String,
    val href: String,
    val mediaType: String
)

data class TocItem(
    val title: String,
    val href: String,
    val fragment: String? = null,
    val chapterIndex: Int,
    val depth: Int = 0
)

sealed interface ContentBlock {
    val index: Int

    data class Heading(
        override val index: Int,
        val level: Int,
        val text: AnnotatedString
    ) : ContentBlock

    data class Paragraph(
        override val index: Int,
        val text: AnnotatedString
    ) : ContentBlock

    data class Quote(
        override val index: Int,
        val text: AnnotatedString
    ) : ContentBlock

    data class ListItem(
        override val index: Int,
        val marker: String,
        val text: AnnotatedString,
        val depth: Int = 0
    ) : ContentBlock

    data class Image(
        override val index: Int,
        val entryPath: String,
        val altText: String? = null
    ) : ContentBlock

    data class Divider(
        override val index: Int
    ) : ContentBlock
}

data class ParsedChapter(
    val chapterIndex: Int,
    val title: String?,
    val blocks: List<ContentBlock>,
    val wordCount: Int,
    val footnotes: Map<String, String> = emptyMap()
)

data class ParsedEpubBook(
    val metadata: EpubMetadata,
    val coverPath: String?,
    val spine: List<SpineItem>,
    val toc: List<TocItem>,
    val estimatedTotalWords: Int
)
