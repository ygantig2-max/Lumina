package com.lumina.reader.ui.reader.pagination

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.reader.data.local.entity.HighlightEntity
import com.lumina.reader.data.preferences.ReaderSettings
import com.lumina.reader.epub.model.ContentBlock
import com.lumina.reader.ui.theme.CustomFontManager
import com.lumina.reader.ui.theme.HighlightColor
import com.lumina.reader.ui.theme.ReaderPalette
import kotlin.math.roundToInt

enum class SliceKind {
    HEADING_LARGE,
    HEADING_MEDIUM,
    PARAGRAPH,
    QUOTE,
    LIST_ITEM,
    IMAGE,
    DIVIDER
}

data class PageBlockSlice(
    val paragraphIndex: Int,
    val kind: SliceKind,
    val text: AnnotatedString,
    val charStart: Int,
    val charEnd: Int,
    val isContinuation: Boolean,
    val imageEntryPath: String? = null,
    val listMarker: String? = null,
    val listDepth: Int = 0
)

data class ReaderPage(
    val pageIndex: Int,
    val slices: List<PageBlockSlice>,
    val firstParagraphIndex: Int,
    val lastParagraphIndex: Int,
    val firstCharOffset: Int = 0
)

object PaginationEngine {

    fun paragraphGapDp(settings: ReaderSettings): Float {
        return if (settings.paragraphIndent) {
            settings.fontSizeSp * 0.16f
        } else {
            settings.fontSizeSp * 0.72f
        }
    }

    fun paginate(
        blocks: List<ContentBlock>,
        highlights: List<HighlightEntity>,
        chapterImages: Map<String, ImageBitmap>,
        settings: ReaderSettings,
        palette: ReaderPalette,
        textMeasurer: TextMeasurer,
        density: Density,
        viewportWidthPx: Int,
        viewportHeightPx: Int
    ): List<ReaderPage> {
        if (blocks.isEmpty() || viewportWidthPx <= 0 || viewportHeightPx <= 0) {
            return listOf(
                ReaderPage(
                    pageIndex = 0,
                    slices = emptyList(),
                    firstParagraphIndex = 0,
                    lastParagraphIndex = 0
                )
            )
        }

        val highlightsByParagraph = highlights.groupBy { it.paragraphIndex }
        val horizontalMarginPx = with(density) { settings.horizontalMarginDp.dp.roundToPx() }
        val topPaddingPx = with(density) { 44.dp.roundToPx() }
        val bottomPaddingPx = with(density) { 44.dp.roundToPx() }
        val paragraphGapPx = with(density) { paragraphGapDp(settings).dp.roundToPx() }
        val sectionGapPx = with(density) { (settings.fontSizeSp * 0.72f).dp.roundToPx() }
        val headingTopGapPx = with(density) { (settings.fontSizeSp * 1.1f).dp.roundToPx() }
        val quoteIndentPx = with(density) { 18.dp.roundToPx() }
        val listBaseIndentPx = with(density) { 22.dp.roundToPx() }
        val listStepIndentPx = with(density) { 16.dp.roundToPx() }
        val listGapPx = with(density) { (settings.fontSizeSp * 0.34f).dp.roundToPx() }
        val dividerHeightPx = with(density) { 24.dp.roundToPx() }

        val contentWidthPx = (viewportWidthPx - horizontalMarginPx * 2).coerceAtLeast(100)
        val contentHeightPx = (viewportHeightPx - topPaddingPx - bottomPaddingPx).coerceAtLeast(120)

        val pages = mutableListOf<ReaderPage>()
        var currentSlices = mutableListOf<PageBlockSlice>()
        var usedHeightPx = 0

        fun flushPage() {
            if (currentSlices.isNotEmpty()) {
                pages += ReaderPage(
                    pageIndex = pages.size,
                    slices = currentSlices.toList(),
                    firstParagraphIndex = currentSlices.first().paragraphIndex,
                    lastParagraphIndex = currentSlices.last().paragraphIndex,
                    firstCharOffset = currentSlices.first().charStart
                )
                currentSlices = mutableListOf()
                usedHeightPx = 0
            }
        }

        val dropCapTargetIndex = if (settings.dropCapEnabled) {
            blocks.firstOrNull { b ->
                b is ContentBlock.Paragraph && b.text.text.firstOrNull()?.isLetter() == true
            }?.index
        } else {
            null
        }

        for (block in blocks) {
            when (block) {
                is ContentBlock.Image -> {
                    val isStandaloneImageChapter = blocks.size == 1
                    val bmp = chapterImages[block.entryPath]
                    val maxImgHeight = if (isStandaloneImageChapter) {
                        contentHeightPx
                    } else {
                        (contentHeightPx * 0.65f).roundToInt()
                    }
                    val renderedHeight = if (bmp != null && bmp.width > 0 && bmp.height > 0) {
                        val scale = minOf(
                            contentWidthPx.toFloat() / bmp.width.toFloat(),
                            maxImgHeight.toFloat() / bmp.height.toFloat()
                        )
                        (bmp.height * scale).roundToInt().coerceAtLeast(80)
                    } else {
                        (contentWidthPx * 0.75f).roundToInt().coerceAtMost(maxImgHeight)
                    }

                    if (usedHeightPx + renderedHeight > contentHeightPx && currentSlices.isNotEmpty()) {
                        flushPage()
                    }

                    currentSlices += PageBlockSlice(
                        paragraphIndex = block.index,
                        kind = SliceKind.IMAGE,
                        text = AnnotatedString(block.altText.orEmpty()),
                        charStart = 0,
                        charEnd = 0,
                        isContinuation = false,
                        imageEntryPath = block.entryPath
                    )
                    usedHeightPx += renderedHeight + sectionGapPx
                }

                is ContentBlock.Divider -> {
                    if (usedHeightPx + dividerHeightPx > contentHeightPx && currentSlices.isNotEmpty()) {
                        flushPage()
                    }
                    currentSlices += PageBlockSlice(
                        paragraphIndex = block.index,
                        kind = SliceKind.DIVIDER,
                        text = AnnotatedString(""),
                        charStart = 0,
                        charEnd = 0,
                        isContinuation = false
                    )
                    usedHeightPx += dividerHeightPx + sectionGapPx
                }

                is ContentBlock.Heading -> {
                    val kind = if (block.level <= 2) SliceKind.HEADING_LARGE else SliceKind.HEADING_MEDIUM
                    val style = textStyleFor(kind, settings, palette)
                    val styledText = applyHighlights(block.text, highlightsByParagraph[block.index].orEmpty())
                    val layout = textMeasurer.measure(
                        text = styledText,
                        style = style,
                        constraints = Constraints(maxWidth = contentWidthPx)
                    )
                    val extraTop = if (currentSlices.isNotEmpty()) headingTopGapPx else 0
                    val blockHeight = layout.size.height + extraTop + sectionGapPx

                    if (usedHeightPx + blockHeight > contentHeightPx && currentSlices.isNotEmpty()) {
                        flushPage()
                    }
                    currentSlices += PageBlockSlice(
                        paragraphIndex = block.index,
                        kind = kind,
                        text = styledText,
                        charStart = 0,
                        charEnd = styledText.length,
                        isContinuation = false
                    )
                    usedHeightPx += layout.size.height + (if (currentSlices.size > 1) headingTopGapPx else 0) + sectionGapPx
                }

                is ContentBlock.Paragraph, is ContentBlock.Quote, is ContentBlock.ListItem -> {
                    val isQuote = block is ContentBlock.Quote
                    val isListItem = block is ContentBlock.ListItem
                    val listMarker = (block as? ContentBlock.ListItem)?.marker
                    val listDepth = (block as? ContentBlock.ListItem)?.depth ?: 0
                    val kind = when (block) {
                        is ContentBlock.Quote -> SliceKind.QUOTE
                        is ContentBlock.ListItem -> SliceKind.LIST_ITEM
                        else -> SliceKind.PARAGRAPH
                    }
                    val rawText = when (block) {
                        is ContentBlock.Paragraph -> block.text
                        is ContentBlock.Quote -> block.text
                        is ContentBlock.ListItem -> block.text
                        else -> AnnotatedString("")
                    }
                    val isDropCapParagraph = block.index == dropCapTargetIndex
                    val decoratedText = if (isDropCapParagraph) {
                        applyDropCap(rawText, settings.fontSizeSp)
                    } else {
                        rawText
                    }
                    val fullText = applyHighlights(decoratedText, highlightsByParagraph[block.index].orEmpty())
                    val measureWidth = when {
                        isQuote -> (contentWidthPx - quoteIndentPx).coerceAtLeast(80)
                        isListItem -> (contentWidthPx - listBaseIndentPx - listDepth * listStepIndentPx).coerceAtLeast(80)
                        else -> contentWidthPx
                    }
                    val gapAfterPx = when {
                        isQuote -> sectionGapPx
                        isListItem -> listGapPx
                        else -> paragraphGapPx
                    }

                    var offset = 0
                    var isContinuation = isDropCapParagraph

                    while (offset < fullText.length) {
                        val remainingText = fullText.subSequence(offset, fullText.length)
                        val style = textStyleFor(
                            kind = kind,
                            settings = settings,
                            palette = palette,
                            isContinuation = isContinuation
                        )
                        val layout = textMeasurer.measure(
                            text = remainingText,
                            style = style,
                            constraints = Constraints(maxWidth = measureWidth)
                        )

                        val availablePx = contentHeightPx - usedHeightPx
                        if (layout.size.height <= availablePx) {
                            currentSlices += PageBlockSlice(
                                paragraphIndex = block.index,
                                kind = kind,
                                text = remainingText,
                                charStart = offset,
                                charEnd = fullText.length,
                                isContinuation = isContinuation,
                                listMarker = if (offset == 0) listMarker else null,
                                listDepth = listDepth
                            )
                            usedHeightPx += layout.size.height + gapAfterPx
                            offset = fullText.length
                        } else {
                            var lastFitLine = -1
                            for (line in 0 until layout.lineCount) {
                                if (layout.getLineBottom(line) <= availablePx.toFloat()) {
                                    lastFitLine = line
                                } else {
                                    break
                                }
                            }

                            if (lastFitLine < 0) {
                                if (currentSlices.isNotEmpty()) {
                                    flushPage()
                                    continue
                                } else {
                                    lastFitLine = 0
                                }
                            }

                            val splitEnd = layout.getLineEnd(lastFitLine, visibleEnd = true)
                                .coerceIn(1, remainingText.length)
                            val chunk = remainingText.subSequence(0, splitEnd)

                            currentSlices += PageBlockSlice(
                                paragraphIndex = block.index,
                                kind = kind,
                                text = chunk,
                                charStart = offset,
                                charEnd = offset + splitEnd,
                                isContinuation = isContinuation,
                                listMarker = if (offset == 0) listMarker else null,
                                listDepth = listDepth
                            )
                            flushPage()

                            offset += splitEnd
                            while (offset < fullText.length && fullText.text[offset] == ' ') {
                                offset++
                            }
                            isContinuation = true
                        }
                    }
                }
            }
        }

        flushPage()

        return pages.ifEmpty {
            listOf(
                ReaderPage(
                    pageIndex = 0,
                    slices = emptyList(),
                    firstParagraphIndex = 0,
                    lastParagraphIndex = 0
                )
            )
        }
    }

    fun findPageIndexForParagraph(pages: List<ReaderPage>, paragraphIndex: Int): Int {
        if (pages.isEmpty()) return 0
        val exact = pages.indexOfFirst { page ->
            paragraphIndex in page.firstParagraphIndex..page.lastParagraphIndex
        }
        if (exact >= 0) return exact
        val nearest = pages.indexOfLast { it.firstParagraphIndex <= paragraphIndex }
        return nearest.coerceIn(0, pages.lastIndex)
    }

    /**
     * Memetakan posisi baca presisi (paragraphIndex + charOffset) kembali ke halaman tepat yang terakhir dibaca.
     */
    fun findPageIndexForPosition(
        pages: List<ReaderPage>,
        paragraphIndex: Int,
        charOffset: Int
    ): Int {
        if (pages.isEmpty()) return 0
        val safeOffset = charOffset.coerceAtLeast(0)

        // 1. Cocok tepat dengan halaman yang dimulai di paragraf & charOffset yang sama
        val exactStart = pages.indexOfFirst { page ->
            page.firstParagraphIndex == paragraphIndex && page.firstCharOffset == safeOffset
        }
        if (exactStart >= 0) return exactStart

        // 2. Cocok dengan halaman yang slice-nya mencakup (paragraphIndex, safeOffset)
        val exactSlice = pages.indexOfFirst { page ->
            page.slices.any { slice ->
                slice.paragraphIndex == paragraphIndex &&
                    (
                        (slice.charEnd > slice.charStart && safeOffset in slice.charStart until slice.charEnd) ||
                            (slice.charEnd == slice.charStart && safeOffset == slice.charStart)
                        )
            }
        }
        if (exactSlice >= 0) return exactSlice

        // 3. Halaman terakhir dari paragraf tersebut dengan charStart <= safeOffset
        val nearestInParagraph = pages.indexOfLast { page ->
            page.slices.any { slice ->
                slice.paragraphIndex == paragraphIndex && slice.charStart <= safeOffset
            }
        }
        if (nearestInParagraph >= 0) return nearestInParagraph

        return findPageIndexForParagraph(pages, paragraphIndex)
    }

    fun textStyleFor(
        kind: SliceKind,
        settings: ReaderSettings,
        palette: ReaderPalette,
        isContinuation: Boolean = false
    ): TextStyle {
        val baseSize = settings.fontSizeSp
        val fontFamily = CustomFontManager.resolveFontFamily(settings)
        val bodyAlign = if (settings.textAlignJustify) TextAlign.Justify else TextAlign.Start
        val bodyHyphens = if (settings.textAlignJustify) Hyphens.Auto else Hyphens.None
        val bodyIndent = if (settings.paragraphIndent && !isContinuation && kind == SliceKind.PARAGRAPH) {
            TextIndent(firstLine = (baseSize * 1.45f).sp)
        } else {
            TextIndent.None
        }

        return when (kind) {
            SliceKind.HEADING_LARGE -> TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (baseSize * 1.42f).sp,
                lineHeight = (baseSize * 1.42f * 1.25f).sp,
                color = palette.onBackground,
                textAlign = TextAlign.Start
            )
            SliceKind.HEADING_MEDIUM -> TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = (baseSize * 1.2f).sp,
                lineHeight = (baseSize * 1.2f * 1.3f).sp,
                color = palette.onBackground,
                textAlign = TextAlign.Start
            )
            SliceKind.QUOTE -> TextStyle(
                fontFamily = fontFamily,
                fontStyle = FontStyle.Italic,
                fontSize = (baseSize * 0.96f).sp,
                lineHeight = (baseSize * 0.96f * settings.lineHeightMultiplier).sp,
                color = palette.onSurfaceSecondary,
                textAlign = bodyAlign,
                hyphens = bodyHyphens
            )
            SliceKind.LIST_ITEM -> TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = baseSize.sp,
                lineHeight = (baseSize * settings.lineHeightMultiplier).sp,
                color = palette.onBackground,
                textAlign = bodyAlign,
                hyphens = bodyHyphens
            )
            SliceKind.PARAGRAPH, SliceKind.IMAGE, SliceKind.DIVIDER -> TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = baseSize.sp,
                lineHeight = (baseSize * settings.lineHeightMultiplier).sp,
                color = palette.onBackground,
                textAlign = bodyAlign,
                hyphens = bodyHyphens,
                textIndent = bodyIndent
            )
        }
    }


    fun applyDropCap(base: AnnotatedString, baseFontSizeSp: Float): AnnotatedString {
        if (base.isEmpty() || !base.text[0].isLetter()) return base
        return buildAnnotatedString {
            append(base)
            addStyle(
                SpanStyle(
                    fontSize = (baseFontSizeSp * 2.1f).sp,
                    fontWeight = FontWeight.Bold
                ),
                0,
                1
            )
        }
    }

    fun applyHighlights(
        base: AnnotatedString,
        highlights: List<HighlightEntity>
    ): AnnotatedString {
        if (highlights.isEmpty() || base.isEmpty()) return base
        return buildAnnotatedString {
            append(base)
            highlights.forEach { hl ->
                val start = hl.startOffset.coerceIn(0, base.length)
                val end = hl.endOffset.coerceIn(start, base.length)
                if (end > start) {
                    val color = runCatching { HighlightColor.valueOf(hl.colorName).color }
                        .getOrDefault(HighlightColor.AMBER.color)
                    addStyle(SpanStyle(background = color), start, end)
                }
            }
        }
    }
}
