package com.lumina.reader.ui.reader.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumina.reader.data.local.entity.BookmarkEntity
import com.lumina.reader.data.local.entity.HighlightEntity
import com.lumina.reader.epub.model.TocItem
import com.lumina.reader.ui.theme.HighlightColor
import com.lumina.reader.ui.i18n.LocalStrings
import com.lumina.reader.ui.theme.LocalReaderPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TocNotesSheet(
    toc: List<TocItem>,
    currentChapterIndex: Int,
    bookmarks: List<BookmarkEntity>,
    highlights: List<HighlightEntity>,
    onSelectChapter: (chapterIndex: Int, paragraphIndex: Int) -> Unit,
    onDeleteBookmark: (BookmarkEntity) -> Unit,
    onDeleteHighlight: (HighlightEntity) -> Unit,
    onExportMarkdown: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val palette = LocalReaderPalette.current
    val strings = LocalStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(strings.tocTabLabel, strings.bookmarksTabLabel(bookmarks.size), strings.highlightsTabLabel(highlights.size))

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.onBackground,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.76f)
        ) {
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = palette.surface,
                contentColor = palette.onBackground,
                indicator = {
                    TabRowDefaults.PrimaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(selectedTab, matchContentSize = false),
                        color = palette.accent
                    )
                },
                divider = { HorizontalDivider(color = palette.divider) }
            ) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (selectedTab == idx) palette.onBackground else palette.onSurfaceSecondary
                            )
                        }
                    )
                }
            }

            when (selectedTab) {
                0 -> TocTabList(
                    toc = toc,
                    currentChapterIndex = currentChapterIndex,
                    onClickItem = { item ->
                        onSelectChapter(item.chapterIndex, 0)
                        onDismiss()
                    }
                )

                1 -> BookmarksTabList(
                    bookmarks = bookmarks,
                    onClickItem = { bm ->
                        onSelectChapter(bm.chapterIndex, bm.paragraphIndex)
                        onDismiss()
                    },
                    onDelete = onDeleteBookmark
                )

                2 -> HighlightsTabList(
                    highlights = highlights,
                    onClickItem = { hl ->
                        onSelectChapter(hl.chapterIndex, hl.paragraphIndex)
                        onDismiss()
                    },
                    onDelete = onDeleteHighlight,
                    onExportMarkdown = onExportMarkdown
                )
            }
        }
    }
}

@Composable
private fun TocTabList(
    toc: List<TocItem>,
    currentChapterIndex: Int,
    onClickItem: (TocItem) -> Unit
) {
    val palette = LocalReaderPalette.current
    val strings = LocalStrings.current
    if (toc.isEmpty()) {
        EmptySheetPlaceholder(strings.emptyTocPlaceholder)
        return
    }
    LazyColumn(modifier = Modifier.fillMaxWidth()) {
        items(toc) { item ->
            val isActive = item.chapterIndex == currentChapterIndex
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClickItem(item) }
                    .background(if (isActive) palette.surfaceVariant.copy(alpha = 0.65f) else palette.surface)
                    .padding(
                        start = (20 + item.depth.coerceAtMost(3) * 16).dp,
                        end = 20.dp,
                        top = 14.dp,
                        bottom = 14.dp
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    color = if (isActive) palette.accent else palette.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HorizontalDivider(
                color = palette.divider.copy(alpha = 0.6f),
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }
}

@Composable
private fun BookmarksTabList(
    bookmarks: List<BookmarkEntity>,
    onClickItem: (BookmarkEntity) -> Unit,
    onDelete: (BookmarkEntity) -> Unit
) {
    val palette = LocalReaderPalette.current
    val strings = LocalStrings.current
    if (bookmarks.isEmpty()) {
        EmptySheetPlaceholder(strings.emptyBookmarksPlaceholder)
        return
    }
    LazyColumn(modifier = Modifier.fillMaxWidth()) {
        items(bookmarks, key = { it.id }) { bm ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClickItem(bm) }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bm.chapterTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (bm.excerpt.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = bm.excerpt,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onBackground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = { onDelete(bm) }) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = strings.deleteBookmarkCd,
                        tint = palette.onSurfaceSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            HorizontalDivider(
                color = palette.divider.copy(alpha = 0.6f),
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }
}

@Composable
private fun HighlightsTabList(
    highlights: List<HighlightEntity>,
    onClickItem: (HighlightEntity) -> Unit,
    onDelete: (HighlightEntity) -> Unit,
    onExportMarkdown: (() -> Unit)?
) {
    val palette = LocalReaderPalette.current
    val strings = LocalStrings.current
    if (highlights.isEmpty()) {
        EmptySheetPlaceholder(strings.emptyHighlightsPlaceholder)
        return
    }
    LazyColumn(modifier = Modifier.fillMaxWidth()) {
        if (onExportMarkdown != null) {
            item(key = "export_markdown_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onExportMarkdown)
                        .background(palette.surfaceVariant.copy(alpha = 0.45f))
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FileDownload,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = strings.exportMarkdownButton,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accent
                    )
                }
                HorizontalDivider(color = palette.divider)
            }
        }
        items(highlights, key = { it.id }) { hl ->
            val hlColor = runCatching { HighlightColor.valueOf(hl.colorName).color }
                .getOrDefault(HighlightColor.AMBER.color)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClickItem(hl) }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(hlColor.copy(alpha = 0.95f))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = hl.selectedText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onBackground,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!hl.note.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = hl.note,
                            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                            color = palette.accent,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = strings.chapterParagraphMeta(hl.chapterIndex + 1, hl.paragraphIndex + 1),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onSurfaceSecondary
                    )
                }
                IconButton(onClick = { onDelete(hl) }) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = strings.deleteHighlightCd,
                        tint = palette.onSurfaceSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            HorizontalDivider(
                color = palette.divider.copy(alpha = 0.6f),
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }
}

@Composable
private fun EmptySheetPlaceholder(message: String) {
    val palette = LocalReaderPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.onSurfaceSecondary
        )
    }
}
