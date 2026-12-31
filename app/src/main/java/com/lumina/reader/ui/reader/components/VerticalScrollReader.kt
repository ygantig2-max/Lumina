package com.lumina.reader.ui.reader.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.lumina.reader.data.local.entity.HighlightEntity
import com.lumina.reader.data.preferences.ReaderSettings
import com.lumina.reader.epub.model.ContentBlock
import com.lumina.reader.epub.model.FOOTNOTE_ANNOTATION_TAG
import com.lumina.reader.ui.reader.textLength
import com.lumina.reader.ui.reader.curl.PageBitmapRenderer
import com.lumina.reader.ui.reader.curl.PageTextSelection
import com.lumina.reader.ui.reader.curl.RenderedTextHitBox
import com.lumina.reader.ui.reader.pagination.PaginationEngine
import com.lumina.reader.ui.reader.pagination.SliceKind
import com.lumina.reader.ui.i18n.LocalStrings
import com.lumina.reader.ui.theme.ReaderPalette
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun VerticalScrollReader(
    chapterIndex: Int,
    blocks: List<ContentBlock>,
    chapterImages: Map<String, ImageBitmap>,
    highlights: List<HighlightEntity>,
    initialParagraphIndex: Int,
    initialCharOffset: Int,
    navigationId: Long,
    settings: ReaderSettings,
    palette: ReaderPalette,
    canGoPreviousChapter: Boolean,
    canGoNextChapter: Boolean,
    onParagraphVisible: (Int, Int, Boolean) -> Unit,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onToggleOverlay: () -> Unit,
    onFootnoteClick: (String) -> Unit,
    onHighlightClick: (HighlightEntity) -> Unit,
    onImageClick: (entryPath: String, altText: String?) -> Unit,
    onStartSelection: (hitBoxes: List<RenderedTextHitBox>, selection: PageTextSelection) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val listState = rememberLazyListState()
    val highlightsByParagraph = remember(highlights) { highlights.groupBy { it.paragraphIndex } }
    val paragraphGapDp = PaginationEngine.paragraphGapDp(settings).dp
    var containerOriginInRoot by remember { mutableStateOf(Offset.Zero) }

    val dropCapTargetIndex = remember(blocks, settings.dropCapEnabled) {
        if (settings.dropCapEnabled) {
            blocks.firstOrNull { b ->
                b is ContentBlock.Paragraph && b.text.text.firstOrNull()?.isLetter() == true
            }?.index
        } else {
            null
        }
    }

    LaunchedEffect(chapterIndex, blocks, navigationId) {
        if (blocks.isEmpty()) return@LaunchedEffect
        val target = initialParagraphIndex.coerceIn(0, blocks.lastIndex)
        listState.scrollToItem(target)
        // Estimate the character position from the measured block height after reflow.
        val height = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == target }?.size ?: 0
        val length = blocks[target].textLength().coerceAtLeast(1)
        if (initialCharOffset > 0 && height > 0) {
            listState.scrollToItem(target, (height.toLong() * initialCharOffset.coerceAtMost(length) / length).toInt())
        }
        snapshotFlow {
            val index = listState.firstVisibleItemIndex
            val block = blocks.getOrNull(index) ?: return@snapshotFlow null
            val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
                ?: return@snapshotFlow null
            val offset = listState.firstVisibleItemScrollOffset.toLong() * block.textLength() / info.size.coerceAtLeast(1)
            Triple(block.index, offset.coerceAtMost(block.textLength().toLong()).toInt(), !listState.canScrollForward)
        }.distinctUntilChanged().collect { position ->
            position?.let { onParagraphVisible(it.first, it.second, it.third) }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .onGloballyPositioned { coords ->
                containerOriginInRoot = coords.positionInRoot()
            }
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onToggleOverlay() })
            },
        contentPadding = PaddingValues(
            start = settings.horizontalMarginDp.dp,
            end = settings.horizontalMarginDp.dp,
            top = 56.dp,
            bottom = 72.dp
        ),
        verticalArrangement = Arrangement.spacedBy(paragraphGapDp)
    ) {
        items(
            items = blocks,
            key = { "${chapterIndex}_${it.index}" }
        ) { block ->
            when (block) {
                is ContentBlock.Image -> {
                    val bmp = chapterImages[block.entryPath]
                    if (bmp != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = bmp,
                                contentDescription = block.altText,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 560.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onImageClick(block.entryPath, block.altText) }
                            )
                        }
                    }
                }

                is ContentBlock.Divider -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        HorizontalDivider(
                            modifier = Modifier.width(84.dp),
                            color = palette.divider
                        )
                    }
                }

                is ContentBlock.Heading -> {
                    val kind = if (block.level <= 2) SliceKind.HEADING_LARGE else SliceKind.HEADING_MEDIUM
                    val styled = PaginationEngine.applyHighlights(
                        block.text,
                        highlightsByParagraph[block.index].orEmpty()
                    )
                    HighlightableTextBlock(
                        paragraphIndex = block.index,
                        styledText = styled,
                        style = PaginationEngine.textStyleFor(kind, settings, palette),
                        containerOriginInRoot = containerOriginInRoot,
                        onTap = onToggleOverlay,
                        paragraphHighlights = highlightsByParagraph[block.index].orEmpty(),
                        onFootnoteClick = onFootnoteClick,
                        onHighlightClick = onHighlightClick,
                        onStartSelection = onStartSelection,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp, bottom = 8.dp)
                    )
                }

                is ContentBlock.Quote -> {
                    val styled = PaginationEngine.applyHighlights(
                        block.text,
                        highlightsByParagraph[block.index].orEmpty()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp, top = 8.dp, bottom = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .height(24.dp)
                                .background(palette.accent.copy(alpha = 0.45f))
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        HighlightableTextBlock(
                            paragraphIndex = block.index,
                            styledText = styled,
                            style = PaginationEngine.textStyleFor(SliceKind.QUOTE, settings, palette),
                            containerOriginInRoot = containerOriginInRoot,
                            onTap = onToggleOverlay,
                            paragraphHighlights = highlightsByParagraph[block.index].orEmpty(),
                        onFootnoteClick = onFootnoteClick,
                        onHighlightClick = onHighlightClick,
                            onStartSelection = onStartSelection,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is ContentBlock.ListItem -> {
                    val styled = PaginationEngine.applyHighlights(
                        block.text,
                        highlightsByParagraph[block.index].orEmpty()
                    )
                    val listStyle = PaginationEngine.textStyleFor(SliceKind.LIST_ITEM, settings, palette)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.depth * 16).dp)
                    ) {
                        Text(
                            text = block.marker,
                            style = listStyle.copy(color = palette.onSurfaceSecondary),
                            modifier = Modifier
                                .widthIn(min = 22.dp)
                                .padding(end = 6.dp)
                        )
                        HighlightableTextBlock(
                            paragraphIndex = block.index,
                            styledText = styled,
                            style = listStyle,
                            containerOriginInRoot = containerOriginInRoot,
                            onTap = onToggleOverlay,
                            paragraphHighlights = highlightsByParagraph[block.index].orEmpty(),
                        onFootnoteClick = onFootnoteClick,
                        onHighlightClick = onHighlightClick,
                            onStartSelection = onStartSelection,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is ContentBlock.Paragraph -> {
                    val isDropCap = block.index == dropCapTargetIndex
                    val decorated = if (isDropCap) {
                        PaginationEngine.applyDropCap(block.text, settings.fontSizeSp)
                    } else {
                        block.text
                    }
                    val styled = PaginationEngine.applyHighlights(
                        decorated,
                        highlightsByParagraph[block.index].orEmpty()
                    )
                    HighlightableTextBlock(
                        paragraphIndex = block.index,
                        styledText = styled,
                        style = PaginationEngine.textStyleFor(
                            kind = SliceKind.PARAGRAPH,
                            settings = settings,
                            palette = palette,
                            isContinuation = isDropCap
                        ),
                        containerOriginInRoot = containerOriginInRoot,
                        onTap = onToggleOverlay,
                        paragraphHighlights = highlightsByParagraph[block.index].orEmpty(),
                        onFootnoteClick = onFootnoteClick,
                        onHighlightClick = onHighlightClick,
                        onStartSelection = onStartSelection,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item(key = "chapter_nav_footer") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 28.dp)
            ) {
                HorizontalDivider(color = palette.divider)
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (canGoPreviousChapter) {
                        OutlinedButton(onClick = onPreviousChapter) {
                            Text(
                                text = strings.previousChapterButton,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }
                    if (canGoNextChapter) {
                        OutlinedButton(onClick = onNextChapter) {
                            Text(
                                text = strings.nextChapterButton,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HighlightableTextBlock(
    paragraphIndex: Int,
    styledText: AnnotatedString,
    style: TextStyle,
    containerOriginInRoot: Offset,
    paragraphHighlights: List<HighlightEntity>,
    onTap: () -> Unit,
    onFootnoteClick: (String) -> Unit,
    onHighlightClick: (HighlightEntity) -> Unit,
    onStartSelection: (hitBoxes: List<RenderedTextHitBox>, selection: PageTextSelection) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    var blockOriginInRoot by remember { mutableStateOf(Offset.Zero) }

    Text(
        text = styledText,
        style = style,
        onTextLayout = { layoutResult = it },
        modifier = modifier
            .onGloballyPositioned { coords ->
                blockOriginInRoot = coords.positionInRoot()
            }
            .pointerInput(paragraphIndex, styledText, paragraphHighlights) {
                detectTapGestures(
                    onTap = { offset ->
                        val layout = layoutResult
                        if (layout != null && styledText.isNotEmpty()) {
                            val idx = layout.getOffsetForPosition(offset)
                                .coerceIn(0, (styledText.length - 1).coerceAtLeast(0))
                            val fn = styledText.getStringAnnotations(
                                tag = FOOTNOTE_ANNOTATION_TAG,
                                start = (idx - 1).coerceAtLeast(0),
                                end = (idx + 1).coerceAtMost(styledText.length)
                            ).firstOrNull()?.item
                            if (fn != null) {
                                onFootnoteClick(fn)
                                return@detectTapGestures
                            }
                            val hl = paragraphHighlights.firstOrNull { idx in it.startOffset until it.endOffset }
                            if (hl != null) {
                                onHighlightClick(hl)
                                return@detectTapGestures
                            }
                        }
                        onTap()
                    },
                    onLongPress = { offset ->
                        val layout = layoutResult ?: return@detectTapGestures
                        val topLeft = blockOriginInRoot - containerOriginInRoot
                        val hitBox = RenderedTextHitBox(
                            paragraphIndex = paragraphIndex,
                            charStartInParagraph = 0,
                            fullSliceText = styledText.text,
                            topLeft = topLeft,
                            layoutResult = layout,
                            annotatedText = styledText
                        )
                        val hitBoxes = listOf(hitBox)
                        val point = PageBitmapRenderer.findCharAt(
                            hitBoxes = hitBoxes,
                            touchOffset = topLeft + offset,
                            strictHit = false
                        ) ?: return@detectTapGestures
                        val initialSelection = PageBitmapRenderer.expandToWordSelection(
                            hitBoxes = hitBoxes,
                            point = point
                        ) ?: return@detectTapGestures
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onStartSelection(hitBoxes, initialSelection)
                    }
                )
            }
    )
}
