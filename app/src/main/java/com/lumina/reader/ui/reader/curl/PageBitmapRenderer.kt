package com.lumina.reader.ui.reader.curl

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.reader.data.local.entity.HighlightEntity
import com.lumina.reader.data.preferences.ReaderSettings
import com.lumina.reader.epub.model.FOOTNOTE_ANNOTATION_TAG
import com.lumina.reader.ui.reader.pagination.PaginationEngine
import com.lumina.reader.ui.reader.pagination.ReaderPage
import com.lumina.reader.ui.reader.pagination.SliceKind
import com.lumina.reader.ui.theme.InterFontFamily
import com.lumina.reader.ui.theme.ReaderPalette
import kotlin.math.roundToInt

data class RenderedTextHitBox(
    val paragraphIndex: Int,
    val charStartInParagraph: Int,
    val fullSliceText: String,
    val topLeft: Offset,
    val layoutResult: TextLayoutResult,
    val annotatedText: AnnotatedString = AnnotatedString("")
)

data class RenderedImageHitBox(
    val entryPath: String,
    val altText: String?,
    val bounds: Rect
)

data class WordSelectionTarget(
    val paragraphIndex: Int,
    val wordStart: Int,
    val wordEnd: Int,
    val wordText: String,
    val sentenceStart: Int,
    val sentenceEnd: Int,
    val sentenceText: String,
    val paragraphLength: Int,
    val paragraphPreview: String,
    val anchorPosition: Offset
)

data class RenderedPageResult(
    val bitmap: ImageBitmap,
    val hitBoxes: List<RenderedTextHitBox>,
    val imageHitBoxes: List<RenderedImageHitBox> = emptyList()
)


data class PageCharPoint(
    val hitBoxIndex: Int,
    val paragraphIndex: Int,
    val charOffsetInSlice: Int,
    val charOffsetInParagraph: Int
) : Comparable<PageCharPoint> {
    override fun compareTo(other: PageCharPoint): Int {
        val boxCmp = hitBoxIndex.compareTo(other.hitBoxIndex)
        return if (boxCmp != 0) boxCmp else charOffsetInSlice.compareTo(other.charOffsetInSlice)
    }
}

data class PageTextSelection(
    val anchor: PageCharPoint,
    val focus: PageCharPoint
) {
    val start: PageCharPoint get() = if (anchor <= focus) anchor else focus
    val end: PageCharPoint get() = if (anchor <= focus) focus else anchor
}

data class ParagraphHighlightRange(
    val paragraphIndex: Int,
    val startOffset: Int,
    val endOffset: Int,
    val text: String
)

data class SelectionGeometry(
    val selectionPaths: List<Path>,
    val boundsTop: Float,
    val boundsBottom: Float,
    val startHandlePos: Offset,
    val endHandlePos: Offset,
    val startLineHeight: Float,
    val endLineHeight: Float,
    val selectedText: String,
    val paragraphRanges: List<ParagraphHighlightRange>
)

object PageBitmapRenderer {

    fun renderPage(
        page: ReaderPage,
        chapterImages: Map<String, ImageBitmap>,
        chapterTitle: String,
        totalPagesInChapter: Int,
        bookProgressPercent: Int,
        settings: ReaderSettings,
        palette: ReaderPalette,
        textMeasurer: TextMeasurer,
        density: Density,
        widthPx: Int,
        heightPx: Int,
        chapterRemainingLabel: String = ""
    ): RenderedPageResult {
        val safeWidth = widthPx.coerceAtLeast(1)
        val safeHeight = heightPx.coerceAtLeast(1)
        val bitmap = ImageBitmap(safeWidth, safeHeight, ImageBitmapConfig.Argb8888)
        val canvas = Canvas(bitmap)
        val drawScope = CanvasDrawScope()
        val hitBoxes = mutableListOf<RenderedTextHitBox>()
        val imageHitBoxes = mutableListOf<RenderedImageHitBox>()

        val horizontalMarginPx = with(density) { settings.horizontalMarginDp.dp.toPx() }
        val topPaddingPx = with(density) { 44.dp.toPx() }
        val bottomPaddingPx = with(density) { 44.dp.toPx() }
        val paragraphGapPx = with(density) { PaginationEngine.paragraphGapDp(settings).dp.toPx() }
        val sectionGapPx = with(density) { (settings.fontSizeSp * 0.72f).dp.toPx() }
        val headingTopGapPx = with(density) { (settings.fontSizeSp * 1.1f).dp.toPx() }
        val quoteIndentPx = with(density) { 18.dp.toPx() }
        val quoteBarWidthPx = with(density) { 2.5.dp.toPx() }
        val listBaseIndentPx = with(density) { 22.dp.toPx() }
        val listStepIndentPx = with(density) { 16.dp.toPx() }
        val listGapPx = with(density) { (settings.fontSizeSp * 0.34f).dp.toPx() }
        val listMarkerGapPx = with(density) { 6.dp.toPx() }
        val dividerHeightPx = with(density) { 24.dp.toPx() }
        val contentWidthPx = (safeWidth - horizontalMarginPx * 2).toInt().coerceAtLeast(100)
        val contentHeightPx = (safeHeight - topPaddingPx - bottomPaddingPx).toInt().coerceAtLeast(120)

        val isSingleImagePage = page.slices.size == 1 && page.slices.first().kind == SliceKind.IMAGE

        val metaStyle = TextStyle(
            fontFamily = InterFontFamily,
            fontSize = 11.sp,
            color = palette.onSurfaceSecondary.copy(alpha = 0.75f)
        )

        drawScope.draw(
            density = density,
            layoutDirection = LayoutDirection.Ltr,
            canvas = canvas,
            size = Size(safeWidth.toFloat(), safeHeight.toFloat())
        ) {
            drawRect(color = palette.background)

            if (isSingleImagePage) {
                val slice = page.slices.first()
                val entryPath = slice.imageEntryPath
                val img = entryPath?.let { chapterImages[it] }
                if (entryPath != null && img != null && img.width > 0 && img.height > 0) {
                    val scale = minOf(
                        contentWidthPx.toFloat() / img.width.toFloat(),
                        contentHeightPx.toFloat() / img.height.toFloat()
                    )
                    val dstW = (img.width * scale).roundToInt().coerceAtLeast(1)
                    val dstH = (img.height * scale).roundToInt().coerceAtLeast(1)
                    val dstX = ((safeWidth - dstW) / 2f).roundToInt()
                    val dstY = (topPaddingPx + (contentHeightPx - dstH) * 0.35f).roundToInt()
                    drawImage(
                        image = img,
                        dstOffset = IntOffset(dstX, dstY),
                        dstSize = IntSize(dstW, dstH)
                    )
                    imageHitBoxes += RenderedImageHitBox(
                        entryPath = entryPath,
                        altText = slice.text.text.ifBlank { null },
                        bounds = Rect(
                            left = dstX.toFloat(),
                            top = dstY.toFloat(),
                            right = (dstX + dstW).toFloat(),
                            bottom = (dstY + dstH).toFloat()
                        )
                    )
                }
                return@draw
            }

            if (chapterTitle.isNotBlank()) {
                val headerLayout = textMeasurer.measure(
                    text = chapterTitle,
                    style = metaStyle,
                    maxLines = 1,
                    constraints = Constraints(maxWidth = contentWidthPx)
                )
                drawText(
                    textLayoutResult = headerLayout,
                    topLeft = Offset(
                        x = horizontalMarginPx,
                        y = (topPaddingPx - headerLayout.size.height) * 0.45f
                    )
                )
            }

            var cursorY = topPaddingPx
            page.slices.forEachIndexed { idx, slice ->
                when (slice.kind) {
                    SliceKind.IMAGE -> {
                        val entryPath = slice.imageEntryPath
                        val img = entryPath?.let { chapterImages[it] }
                        val maxImgHeight = (contentHeightPx * 0.65f).roundToInt()
                        if (entryPath != null && img != null && img.width > 0 && img.height > 0) {
                            val scale = minOf(
                                contentWidthPx.toFloat() / img.width.toFloat(),
                                maxImgHeight.toFloat() / img.height.toFloat()
                            )
                            val dstW = (img.width * scale).roundToInt().coerceAtLeast(1)
                            val dstH = (img.height * scale).roundToInt().coerceAtLeast(1)
                            val dstX = ((safeWidth - dstW) / 2f).roundToInt()
                            val dstY = cursorY.roundToInt()
                            drawImage(
                                image = img,
                                dstOffset = IntOffset(dstX, dstY),
                                dstSize = IntSize(dstW, dstH)
                            )
                            imageHitBoxes += RenderedImageHitBox(
                                entryPath = entryPath,
                                altText = slice.text.text.ifBlank { null },
                                bounds = Rect(
                                    left = dstX.toFloat(),
                                    top = dstY.toFloat(),
                                    right = (dstX + dstW).toFloat(),
                                    bottom = (dstY + dstH).toFloat()
                                )
                            )
                            cursorY += dstH + sectionGapPx
                        }
                    }

                    SliceKind.DIVIDER -> {
                        val lineY = cursorY + dividerHeightPx / 2f
                        val centerX = safeWidth / 2f
                        val halfLen = (contentWidthPx * 0.16f).coerceAtLeast(24f)
                        drawLine(
                            color = palette.divider,
                            start = Offset(centerX - halfLen, lineY),
                            end = Offset(centerX + halfLen, lineY),
                            strokeWidth = 1.5f
                        )
                        cursorY += dividerHeightPx + sectionGapPx
                    }

                    SliceKind.HEADING_LARGE, SliceKind.HEADING_MEDIUM -> {
                        if (idx > 0) cursorY += headingTopGapPx
                        val style = PaginationEngine.textStyleFor(slice.kind, settings, palette)
                        val layout = textMeasurer.measure(
                            text = slice.text,
                            style = style,
                            constraints = Constraints(maxWidth = contentWidthPx)
                        )
                        val topLeft = Offset(horizontalMarginPx, cursorY)
                        drawText(textLayoutResult = layout, topLeft = topLeft)
                        hitBoxes += RenderedTextHitBox(
                            paragraphIndex = slice.paragraphIndex,
                            charStartInParagraph = slice.charStart,
                            fullSliceText = slice.text.text,
                            topLeft = topLeft,
                            layoutResult = layout,
                            annotatedText = slice.text
                        )
                        cursorY += layout.size.height + sectionGapPx
                    }

                    SliceKind.QUOTE -> {
                        val style = PaginationEngine.textStyleFor(
                            kind = SliceKind.QUOTE,
                            settings = settings,
                            palette = palette,
                            isContinuation = slice.isContinuation
                        )
                        val quoteWidth = (contentWidthPx - quoteIndentPx.toInt()).coerceAtLeast(80)
                        val layout = textMeasurer.measure(
                            text = slice.text,
                            style = style,
                            constraints = Constraints(maxWidth = quoteWidth)
                        )
                        drawRect(
                            color = palette.accent.copy(alpha = 0.4f),
                            topLeft = Offset(horizontalMarginPx + 4f, cursorY + 4f),
                            size = Size(quoteBarWidthPx, (layout.size.height - 8f).coerceAtLeast(8f))
                        )
                        val topLeft = Offset(horizontalMarginPx + quoteIndentPx, cursorY)
                        drawText(textLayoutResult = layout, topLeft = topLeft)
                        hitBoxes += RenderedTextHitBox(
                            paragraphIndex = slice.paragraphIndex,
                            charStartInParagraph = slice.charStart,
                            fullSliceText = slice.text.text,
                            topLeft = topLeft,
                            layoutResult = layout,
                            annotatedText = slice.text
                        )
                        cursorY += layout.size.height + sectionGapPx
                    }

                    SliceKind.LIST_ITEM -> {
                        val style = PaginationEngine.textStyleFor(
                            kind = SliceKind.LIST_ITEM,
                            settings = settings,
                            palette = palette,
                            isContinuation = slice.isContinuation
                        )
                        val totalIndentPx = listBaseIndentPx + slice.listDepth * listStepIndentPx
                        val listWidth = (contentWidthPx - totalIndentPx.toInt()).coerceAtLeast(80)
                        val layout = textMeasurer.measure(
                            text = slice.text,
                            style = style,
                            constraints = Constraints(maxWidth = listWidth)
                        )
                        if (!slice.isContinuation && !slice.listMarker.isNullOrBlank()) {
                            val markerStyle = style.copy(color = palette.onSurfaceSecondary)
                            val markerLayout = textMeasurer.measure(
                                text = slice.listMarker,
                                style = markerStyle
                            )
                            val markerX = (horizontalMarginPx + totalIndentPx - markerLayout.size.width - listMarkerGapPx)
                                .coerceAtLeast(horizontalMarginPx)
                            drawText(
                                textLayoutResult = markerLayout,
                                topLeft = Offset(markerX, cursorY)
                            )
                        }
                        val topLeft = Offset(horizontalMarginPx + totalIndentPx, cursorY)
                        drawText(textLayoutResult = layout, topLeft = topLeft)
                        hitBoxes += RenderedTextHitBox(
                            paragraphIndex = slice.paragraphIndex,
                            charStartInParagraph = slice.charStart,
                            fullSliceText = slice.text.text,
                            topLeft = topLeft,
                            layoutResult = layout,
                            annotatedText = slice.text
                        )
                        cursorY += layout.size.height + listGapPx
                    }

                    SliceKind.PARAGRAPH -> {
                        val style = PaginationEngine.textStyleFor(
                            kind = SliceKind.PARAGRAPH,
                            settings = settings,
                            palette = palette,
                            isContinuation = slice.isContinuation
                        )
                        val layout = textMeasurer.measure(
                            text = slice.text,
                            style = style,
                            constraints = Constraints(maxWidth = contentWidthPx)
                        )
                        val topLeft = Offset(horizontalMarginPx, cursorY)
                        drawText(textLayoutResult = layout, topLeft = topLeft)
                        hitBoxes += RenderedTextHitBox(
                            paragraphIndex = slice.paragraphIndex,
                            charStartInParagraph = slice.charStart,
                            fullSliceText = slice.text.text,
                            topLeft = topLeft,
                            layoutResult = layout,
                            annotatedText = slice.text
                        )
                        cursorY += layout.size.height + paragraphGapPx
                    }
                }
            }

            val pageCounter = "${page.pageIndex + 1} / ${totalPagesInChapter.coerceAtLeast(1)}"
            val footerLeft = if (chapterRemainingLabel.isNotBlank()) {
                "$pageCounter · $chapterRemainingLabel"
            } else {
                pageCounter
            }
            val footerRight = "$bookProgressPercent%"
            val leftLayout = textMeasurer.measure(text = footerLeft, style = metaStyle)
            val rightLayout = textMeasurer.measure(text = footerRight, style = metaStyle)
            val footerY = safeHeight - bottomPaddingPx * 0.62f

            drawText(
                textLayoutResult = leftLayout,
                topLeft = Offset(horizontalMarginPx, footerY)
            )
            drawText(
                textLayoutResult = rightLayout,
                topLeft = Offset(safeWidth - horizontalMarginPx - rightLayout.size.width, footerY)
            )
        }

        return RenderedPageResult(
            bitmap = bitmap,
            hitBoxes = hitBoxes,
            imageHitBoxes = imageHitBoxes
        )
    }

    fun renderSpread(
        leftPage: ReaderPage,
        rightPage: ReaderPage?,
        chapterImages: Map<String, ImageBitmap>,
        chapterTitle: String,
        totalPagesInChapter: Int,
        bookProgressPercent: Int,
        settings: ReaderSettings,
        palette: ReaderPalette,
        textMeasurer: TextMeasurer,
        density: Density,
        fullWidthPx: Int,
        heightPx: Int,
        leftRemainingLabel: String = "",
        rightRemainingLabel: String = ""
    ): RenderedPageResult {
        val safeWidth = fullWidthPx.coerceAtLeast(2)
        val safeHeight = heightPx.coerceAtLeast(1)
        val halfWidth = safeWidth / 2
        val rightWidth = (safeWidth - halfWidth).coerceAtLeast(1)

        val leftResult = renderPage(
            page = leftPage,
            chapterImages = chapterImages,
            chapterTitle = chapterTitle,
            totalPagesInChapter = totalPagesInChapter,
            bookProgressPercent = bookProgressPercent,
            settings = settings,
            palette = palette,
            textMeasurer = textMeasurer,
            density = density,
            widthPx = halfWidth,
            heightPx = safeHeight,
            chapterRemainingLabel = leftRemainingLabel
        )
        val rightResult = rightPage?.let { rp ->
            renderPage(
                page = rp,
                chapterImages = chapterImages,
                chapterTitle = chapterTitle,
                totalPagesInChapter = totalPagesInChapter,
                bookProgressPercent = bookProgressPercent,
                settings = settings,
                palette = palette,
                textMeasurer = textMeasurer,
                density = density,
                widthPx = rightWidth,
                heightPx = safeHeight,
                chapterRemainingLabel = rightRemainingLabel
            )
        }

        val composite = ImageBitmap(safeWidth, safeHeight, ImageBitmapConfig.Argb8888)
        val canvas = Canvas(composite)
        val drawScope = CanvasDrawScope()
        val spineShadowWidthPx = with(density) { 18.dp.toPx() }
        val spineX = halfWidth.toFloat()

        drawScope.draw(
            density = density,
            layoutDirection = LayoutDirection.Ltr,
            canvas = canvas,
            size = Size(safeWidth.toFloat(), safeHeight.toFloat())
        ) {
            drawRect(color = palette.background)
            drawImage(
                image = leftResult.bitmap,
                dstOffset = IntOffset(0, 0)
            )
            if (rightResult != null) {
                drawImage(
                    image = rightResult.bitmap,
                    dstOffset = IntOffset(halfWidth, 0)
                )
            }

            // Bayangan punggung buku (center spine shadow) yang halus dan realistis
            val spineColor = if (palette.isDark) {
                Color.Black.copy(alpha = 0.50f)
            } else {
                Color.Black.copy(alpha = 0.11f)
            }
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, spineColor),
                    startX = (spineX - spineShadowWidthPx).coerceAtLeast(0f),
                    endX = spineX
                ),
                topLeft = Offset((spineX - spineShadowWidthPx).coerceAtLeast(0f), 0f),
                size = Size(spineShadowWidthPx.coerceAtMost(spineX), safeHeight.toFloat())
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(spineColor, Color.Transparent),
                    startX = spineX,
                    endX = (spineX + spineShadowWidthPx).coerceAtMost(safeWidth.toFloat())
                ),
                topLeft = Offset(spineX, 0f),
                size = Size(spineShadowWidthPx.coerceAtMost(safeWidth - spineX), safeHeight.toFloat())
            )
            drawLine(
                color = if (palette.isDark) Color.White.copy(alpha = 0.08f) else palette.divider.copy(alpha = 0.7f),
                start = Offset(spineX, 0f),
                end = Offset(spineX, safeHeight.toFloat()),
                strokeWidth = 1f
            )
        }

        val rightShift = Offset(spineX, 0f)
        val combinedHitBoxes = buildList {
            addAll(leftResult.hitBoxes)
            rightResult?.hitBoxes?.forEach { box ->
                add(box.copy(topLeft = box.topLeft + rightShift))
            }
        }
        val combinedImageHitBoxes = buildList {
            addAll(leftResult.imageHitBoxes)
            rightResult?.imageHitBoxes?.forEach { img ->
                add(img.copy(bounds = img.bounds.translate(spineX, 0f)))
            }
        }

        return RenderedPageResult(
            bitmap = composite,
            hitBoxes = combinedHitBoxes,
            imageHitBoxes = combinedImageHitBoxes
        )
    }

        fun findFootnoteAt(
        hitBoxes: List<RenderedTextHitBox>,
        touchOffset: Offset
    ): String? {
        val hit = hitBoxes.firstOrNull { box ->
            if (box.annotatedText.isEmpty()) return@firstOrNull false
            val top = box.topLeft.y
            val bottom = top + box.layoutResult.size.height
            val left = box.topLeft.x
            val right = left + box.layoutResult.size.width
            touchOffset.y in (top - 12f)..(bottom + 12f) &&
                touchOffset.x in (left - 12f)..(right + 12f)
        } ?: return null

        val localOffset = Offset(
            x = (touchOffset.x - hit.topLeft.x).coerceIn(0f, hit.layoutResult.size.width.toFloat()),
            y = (touchOffset.y - hit.topLeft.y).coerceIn(0f, (hit.layoutResult.size.height - 1).coerceAtLeast(0).toFloat())
        )
        val charIdx = hit.layoutResult.getOffsetForPosition(localOffset)
            .coerceIn(0, (hit.annotatedText.length - 1).coerceAtLeast(0))

        val start = (charIdx - 1).coerceAtLeast(0)
        val end = (charIdx + 1).coerceAtMost(hit.annotatedText.length)
        return hit.annotatedText
            .getStringAnnotations(tag = FOOTNOTE_ANNOTATION_TAG, start = start, end = end)
            .firstOrNull()
            ?.item
    }

    fun findImageAt(
        imageHitBoxes: List<RenderedImageHitBox>,
        touchOffset: Offset
    ): RenderedImageHitBox? {
        return imageHitBoxes.firstOrNull { it.bounds.contains(touchOffset) }
    }

    fun findHighlightAt(
        hitBoxes: List<RenderedTextHitBox>,
        highlights: List<HighlightEntity>,
        touchOffset: Offset
    ): HighlightEntity? {
        if (highlights.isEmpty()) return null
        val hit = hitBoxes.firstOrNull { box ->
            if (box.fullSliceText.isEmpty()) return@firstOrNull false
            val top = box.topLeft.y
            val bottom = top + box.layoutResult.size.height
            val left = box.topLeft.x
            val right = left + box.layoutResult.size.width
            touchOffset.y in (top - 8f)..(bottom + 8f) &&
                touchOffset.x in (left - 8f)..(right + 8f)
        } ?: return null

        val localOffset = Offset(
            x = (touchOffset.x - hit.topLeft.x).coerceIn(0f, hit.layoutResult.size.width.toFloat()),
            y = (touchOffset.y - hit.topLeft.y).coerceIn(0f, (hit.layoutResult.size.height - 1).coerceAtLeast(0).toFloat())
        )
        val charIdxInSlice = hit.layoutResult.getOffsetForPosition(localOffset)
            .coerceIn(0, (hit.fullSliceText.length - 1).coerceAtLeast(0))
        val absOffset = hit.charStartInParagraph + charIdxInSlice

        return highlights.firstOrNull { hl ->
            hl.paragraphIndex == hit.paragraphIndex && absOffset in hl.startOffset until hl.endOffset
        }
    }

    fun findWordAt(
        hitBoxes: List<RenderedTextHitBox>,
        fullParagraphTextProvider: (Int) -> String?,
        touchOffset: Offset
    ): WordSelectionTarget? {
        val hit = hitBoxes.firstOrNull { box ->
            val top = box.topLeft.y
            val bottom = top + box.layoutResult.size.height
            val left = box.topLeft.x
            val right = left + box.layoutResult.size.width
            touchOffset.y in (top - 14f)..(bottom + 14f) &&
                touchOffset.x in (left - 18f)..(right + 18f)
        } ?: return null

        val localOffset = Offset(
            x = (touchOffset.x - hit.topLeft.x).coerceIn(0f, hit.layoutResult.size.width.toFloat()),
            y = (touchOffset.y - hit.topLeft.y).coerceIn(0f, hit.layoutResult.size.height.toFloat())
        )
        val charIdxInSlice = hit.layoutResult.getOffsetForPosition(localOffset)
            .coerceIn(0, (hit.fullSliceText.length - 1).coerceAtLeast(0))

        val fullParagraph = fullParagraphTextProvider(hit.paragraphIndex) ?: hit.fullSliceText
        if (fullParagraph.isBlank()) return null

        val absIdx = (hit.charStartInParagraph + charIdxInSlice)
            .coerceIn(0, fullParagraph.lastIndex)

        return buildWordSelectionTarget(
            paragraphIndex = hit.paragraphIndex,
            fullParagraph = fullParagraph,
            charIndex = absIdx,
            anchorPosition = touchOffset
        )
    }

    fun buildWordSelectionTarget(
        paragraphIndex: Int,
        fullParagraph: String,
        charIndex: Int,
        anchorPosition: Offset
    ): WordSelectionTarget? {
        if (fullParagraph.isBlank()) return null
        val safeIdx = charIndex.coerceIn(0, fullParagraph.lastIndex)

        fun isWordChar(c: Char): Boolean = c.isLetterOrDigit() || c == '\'' || c == '-' || c == '’'

        var center = safeIdx
        if (!isWordChar(fullParagraph[center])) {
            var leftScan = center - 1
            var rightScan = center + 1
            while (leftScan >= 0 || rightScan < fullParagraph.length) {
                if (leftScan >= 0 && isWordChar(fullParagraph[leftScan])) {
                    center = leftScan
                    break
                }
                if (rightScan < fullParagraph.length && isWordChar(fullParagraph[rightScan])) {
                    center = rightScan
                    break
                }
                leftScan--
                rightScan++
            }
        }

        var wStart = center
        while (wStart > 0 && isWordChar(fullParagraph[wStart - 1])) wStart--
        var wEnd = center + 1
        while (wEnd < fullParagraph.length && isWordChar(fullParagraph[wEnd])) wEnd++
        val wordText = fullParagraph.substring(wStart, wEnd).trim()
        if (wordText.isEmpty()) return null

        val sentenceTerminators = setOf('.', '!', '?', '\n')
        var sStart = wStart
        while (sStart > 0 && fullParagraph[sStart - 1] !in sentenceTerminators) sStart--
        while (sStart < wStart && fullParagraph[sStart].isWhitespace()) sStart++

        var sEnd = wEnd
        while (sEnd < fullParagraph.length && fullParagraph[sEnd] !in sentenceTerminators) sEnd++
        if (sEnd < fullParagraph.length && fullParagraph[sEnd] in sentenceTerminators) sEnd++
        val sentenceText = fullParagraph.substring(sStart, sEnd).trim()

        return WordSelectionTarget(
            paragraphIndex = paragraphIndex,
            wordStart = wStart,
            wordEnd = wEnd,
            wordText = wordText,
            sentenceStart = sStart,
            sentenceEnd = sEnd,
            sentenceText = sentenceText.ifBlank { wordText },
            paragraphLength = fullParagraph.length,
            paragraphPreview = fullParagraph.take(180),
            anchorPosition = anchorPosition
        )
    }

    /**
     * Memetakan titik sentuhan di layar ke karakter terdekat di halaman (mendukung drag bebas).
     */
    fun findCharAt(
        hitBoxes: List<RenderedTextHitBox>,
        touchOffset: Offset,
        strictHit: Boolean = false
    ): PageCharPoint? {
        if (hitBoxes.isEmpty()) return null

        val chosenIdx = if (strictHit) {
            hitBoxes.indexOfFirst { box ->
                val top = box.topLeft.y
                val bottom = top + box.layoutResult.size.height
                val left = box.topLeft.x
                val right = left + box.layoutResult.size.width
                touchOffset.y in (top - 14f)..(bottom + 14f) &&
                    touchOffset.x in (left - 18f)..(right + 18f)
            }
        } else {
            // Pilih hitBox dengan jarak vertikal terkecil (jika di dalam rentang Y, jarak = 0)
            var bestIdx = -1
            var bestDist = Float.MAX_VALUE
            for (i in hitBoxes.indices) {
                val box = hitBoxes[i]
                if (box.fullSliceText.isEmpty()) continue
                val top = box.topLeft.y
                val bottom = top + box.layoutResult.size.height
                val distY = when {
                    touchOffset.y < top -> top - touchOffset.y
                    touchOffset.y > bottom -> touchOffset.y - bottom
                    else -> 0f
                }
                if (distY < bestDist) {
                    bestDist = distY
                    bestIdx = i
                }
            }
            bestIdx
        }

        if (chosenIdx < 0) return null
        val box = hitBoxes[chosenIdx]
        if (box.fullSliceText.isEmpty()) return null

        val localOffset = Offset(
            x = (touchOffset.x - box.topLeft.x).coerceIn(0f, box.layoutResult.size.width.toFloat()),
            y = (touchOffset.y - box.topLeft.y).coerceIn(0f, (box.layoutResult.size.height - 1).coerceAtLeast(0).toFloat())
        )
        val charIdx = box.layoutResult.getOffsetForPosition(localOffset)
            .coerceIn(0, box.fullSliceText.length)

        return PageCharPoint(
            hitBoxIndex = chosenIdx,
            paragraphIndex = box.paragraphIndex,
            charOffsetInSlice = charIdx,
            charOffsetInParagraph = box.charStartInParagraph + charIdx
        )
    }

    /**
     * Memperluas 1 titik karakter (saat long-press) menjadi seleksi 1 kata penuh.
     */
    fun expandToWordSelection(
        hitBoxes: List<RenderedTextHitBox>,
        point: PageCharPoint
    ): PageTextSelection? {
        val box = hitBoxes.getOrNull(point.hitBoxIndex) ?: return null
        val text = box.fullSliceText
        if (text.isBlank()) return null

        fun isWordChar(c: Char): Boolean = c.isLetterOrDigit() || c == '\'' || c == '-' || c == '’'

        var center = point.charOffsetInSlice.coerceIn(0, text.lastIndex)
        if (!isWordChar(text[center])) {
            var leftScan = center - 1
            var rightScan = center + 1
            while (leftScan >= 0 || rightScan < text.length) {
                if (leftScan >= 0 && isWordChar(text[leftScan])) {
                    center = leftScan
                    break
                }
                if (rightScan < text.length && isWordChar(text[rightScan])) {
                    center = rightScan
                    break
                }
                leftScan--
                rightScan++
            }
        }

        var wStart = center
        while (wStart > 0 && isWordChar(text[wStart - 1])) wStart--
        var wEnd = (center + 1).coerceAtMost(text.length)
        while (wEnd < text.length && isWordChar(text[wEnd])) wEnd++
        if (wEnd <= wStart) return null

        return PageTextSelection(
            anchor = PageCharPoint(
                hitBoxIndex = point.hitBoxIndex,
                paragraphIndex = box.paragraphIndex,
                charOffsetInSlice = wStart,
                charOffsetInParagraph = box.charStartInParagraph + wStart
            ),
            focus = PageCharPoint(
                hitBoxIndex = point.hitBoxIndex,
                paragraphIndex = box.paragraphIndex,
                charOffsetInSlice = wEnd,
                charOffsetInParagraph = box.charStartInParagraph + wEnd
            )
        )
    }

    /**
     * Menghitung kotak sorotan per baris dan posisi 2 handle (kiri & kanan) dari seleksi aktif.
     */
    fun computeSelectionGeometry(
        hitBoxes: List<RenderedTextHitBox>,
        selection: PageTextSelection
    ): SelectionGeometry? {
        if (hitBoxes.isEmpty()) return null
        val start = selection.start
        val end = selection.end
        if (start.hitBoxIndex !in hitBoxes.indices || end.hitBoxIndex !in hitBoxes.indices) return null

        val paths = mutableListOf<Path>()
        val paragraphRanges = mutableListOf<ParagraphHighlightRange>()
        val combinedText = StringBuilder()

        var startHandlePos: Offset? = null
        var endHandlePos: Offset? = null
        var startLineHeight = 42f
        var endLineHeight = 42f
        var minTop = Float.MAX_VALUE
        var maxBottom = Float.MIN_VALUE

        for (boxIdx in start.hitBoxIndex..end.hitBoxIndex) {
            val box = hitBoxes[boxIdx]
            val text = box.fullSliceText
            if (text.isEmpty()) continue

            val localStart = if (boxIdx == start.hitBoxIndex) {
                start.charOffsetInSlice.coerceIn(0, text.length)
            } else {
                0
            }
            val localEnd = if (boxIdx == end.hitBoxIndex) {
                end.charOffsetInSlice.coerceIn(localStart, text.length)
            } else {
                text.length
            }

            if (localEnd <= localStart) continue

            val selectedChunk = text.substring(localStart, localEnd)
            if (combinedText.isNotEmpty()) combinedText.append("\n")
            combinedText.append(selectedChunk)

            paragraphRanges += ParagraphHighlightRange(
                paragraphIndex = box.paragraphIndex,
                startOffset = box.charStartInParagraph + localStart,
                endOffset = box.charStartInParagraph + localEnd,
                text = selectedChunk
            )

            val layout = box.layoutResult
            // Gunakan getPathForRange (Android StaticLayout.getSelectionPath) agar 100% presisi pada teks Justify & Indent
            val rangePath = layout.getPathForRange(localStart, localEnd)
            rangePath.translate(box.topLeft)
            paths += rangePath

            val pathBounds = rangePath.getBounds()
            if (pathBounds.height > 0f) {
                if (pathBounds.top < minTop) minTop = pathBounds.top
                if (pathBounds.bottom > maxBottom) maxBottom = pathBounds.bottom
            }

            val firstCharIdx = localStart.coerceIn(0, text.lastIndex)
            val lastCharIdx = (localEnd - 1).coerceIn(firstCharIdx, text.lastIndex)
            val startLine = layout.getLineForOffset(firstCharIdx)
            val endLine = layout.getLineForOffset(lastCharIdx)

            if (startHandlePos == null) {
                val startCharBounds = layout.getPathForRange(
                    firstCharIdx,
                    (firstCharIdx + 1).coerceAtMost(text.length)
                ).getBounds()
                val startX = if (startCharBounds.width > 0f) {
                    startCharBounds.left
                } else {
                    layout.getLineLeft(startLine)
                }
                startHandlePos = Offset(
                    x = box.topLeft.x + startX,
                    y = box.topLeft.y + layout.getLineBottom(startLine)
                )
                startLineHeight = (layout.getLineBottom(startLine) - layout.getLineTop(startLine)).coerceAtLeast(24f)
            }

            val endCharBounds = layout.getPathForRange(
                lastCharIdx,
                (lastCharIdx + 1).coerceAtMost(text.length)
            ).getBounds()
            val lineEndVisible = layout.getLineEnd(endLine, visibleEnd = true)
            val endX = when {
                localEnd >= lineEndVisible -> layout.getLineRight(endLine)
                endCharBounds.width > 0f -> endCharBounds.right
                else -> layout.getLineRight(endLine)
            }
            endHandlePos = Offset(
                x = box.topLeft.x + endX,
                y = box.topLeft.y + layout.getLineBottom(endLine)
            )
            endLineHeight = (layout.getLineBottom(endLine) - layout.getLineTop(endLine)).coerceAtLeast(24f)
        }

        val sPos = startHandlePos ?: return null
        val ePos = endHandlePos ?: return null
        if (paths.isEmpty() || paragraphRanges.isEmpty()) return null

        return SelectionGeometry(
            selectionPaths = paths,
            boundsTop = if (minTop < Float.MAX_VALUE) minTop else sPos.y - startLineHeight,
            boundsBottom = if (maxBottom > Float.MIN_VALUE) maxBottom else ePos.y,
            startHandlePos = sPos,
            endHandlePos = ePos,
            startLineHeight = startLineHeight,
            endLineHeight = endLineHeight,
            selectedText = combinedText.toString(),
            paragraphRanges = paragraphRanges
        )
    }
}
