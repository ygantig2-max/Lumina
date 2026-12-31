package com.lumina.reader.ui.reader

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumina.reader.LocalVolumeKeyController
import com.lumina.reader.data.local.entity.HighlightEntity
import com.lumina.reader.data.preferences.ReadingMode
import com.lumina.reader.data.repository.MarkdownExporter
import com.lumina.reader.ui.reader.components.FootnotePopupDialog
import com.lumina.reader.ui.reader.components.HighlightEditDialog
import com.lumina.reader.ui.reader.components.ImageZoomOverlay
import com.lumina.reader.ui.reader.components.InBookSearchSheet
import com.lumina.reader.ui.reader.components.ReaderSettingsSheet
import com.lumina.reader.ui.reader.components.TextSelectionOverlay
import com.lumina.reader.ui.reader.components.TocNotesSheet
import com.lumina.reader.ui.reader.components.VerticalScrollReader
import com.lumina.reader.ui.reader.curl.PageBitmapRenderer
import com.lumina.reader.ui.reader.curl.PageCurlView
import com.lumina.reader.ui.reader.curl.PageTextSelection
import com.lumina.reader.ui.reader.curl.RenderedPageResult
import com.lumina.reader.ui.reader.curl.RenderedTextHitBox
import com.lumina.reader.ui.reader.pagination.PaginationEngine
import com.lumina.reader.ui.reader.pagination.ReaderPage
import com.lumina.reader.ui.stats.ReadingStatsCalculator
import com.lumina.reader.ui.theme.CustomFontManager
import com.lumina.reader.ui.i18n.LocalStrings
import com.lumina.reader.ui.theme.LocalReaderPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalReaderPalette.current
    val strings = LocalStrings.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val volumeKeyController = LocalVolumeKeyController.current
    val coroutineScope = rememberCoroutineScope()

    var showOverlay by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showTocSheet by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var activeFootnoteText by remember { mutableStateOf<String?>(null) }
    var zoomedImage by remember { mutableStateOf<Pair<ImageBitmap, String?>?>(null) }
    var editingHighlight by remember { mutableStateOf<HighlightEntity?>(null) }

    // Daftar font kustom lokal (.ttf/.otf)
    var customFonts by remember { mutableStateOf(CustomFontManager.listCustomFonts(context)) }

    // State seleksi seret (drag-to-select seperti copy-paste)
    var activeSelection by remember { mutableStateOf<PageTextSelection?>(null) }
    var activeSelectionHitBoxes by remember { mutableStateOf<List<RenderedTextHitBox>>(emptyList()) }
    var toastMessage by remember { mutableStateOf("") }
    var toastTrigger by remember { mutableIntStateOf(0) }
    var showToast by remember { mutableStateOf(false) }

    fun triggerToast(message: String) {
        toastMessage = message
        toastTrigger++
    }

    val markdownExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        val currentBook = state.book
        if (uri != null && currentBook != null) {
            coroutineScope.launch {
                val res = MarkdownExporter.exportHighlightsToUri(
                    context = context,
                    uri = uri,
                    book = currentBook,
                    toc = state.toc,
                    highlights = state.allHighlights,
                    strings = strings
                )
                res.onSuccess { count ->
                    triggerToast(strings.highlightsExportedToast(count))
                }.onFailure { err ->
                    triggerToast(err.message ?: strings.exportMarkdownFailedToast)
                }
            }
        }
    }

    val fontImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val result = CustomFontManager.importFont(context, uri)
                result.onSuccess { entry ->
                    customFonts = CustomFontManager.listCustomFonts(context)
                    viewModel.updateCustomFontPath(entry.filePath)
                    triggerToast(strings.fontActiveToast(entry.displayName))
                }.onFailure { err ->
                    triggerToast(err.message ?: strings.fontImportFailedToast)
                }
            }
        }
    }

    fun resolveFootnote(key: String): String? {
        val footnotes = state.chapterFootnotes
        return footnotes[key]
            ?: footnotes[key.substringAfter('#')]
            ?: footnotes[key.lowercase()]
    }

    LaunchedEffect(toastTrigger) {
        if (toastTrigger > 0) {
            showToast = true
            delay(1500)
            showToast = false
        }
    }

    // State kecerahan lokal khusus layar baca (tidak mengubah kecerahan sistem permanen)
    var brightnessLevel by remember { mutableFloatStateOf(0.55f) }
    var showBrightnessHud by remember { mutableStateOf(false) }
    var brightnessHudTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(brightnessHudTrigger) {
        if (brightnessHudTrigger > 0) {
            showBrightnessHud = true
            delay(900)
            showBrightnessHud = false
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.navigationFailures.collect { triggerToast(it) }
    }

    // Simpan posisi baca persis saat pindah app / layar mati / keluar
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.setReadingActive(true)
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                viewModel.setReadingActive(false)
                viewModel.flushProgressImmediately()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            viewModel.setReadingActive(false)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Keep Screen On saat membaca
    DisposableEffect(state.settings.keepScreenOn) {
        val window = (view.context as? Activity)?.window
        if (state.settings.keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Kontrol mode Fullscreen Imersif
    LaunchedEffect(showOverlay, state.settings.immersiveFullscreen, showSettingsSheet, showTocSheet, showSearchSheet) {
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        val shouldHideBars = state.settings.immersiveFullscreen &&
            !showOverlay &&
            !showSettingsSheet &&
            !showTocSheet &&
            !showSearchSheet
        if (shouldHideBars) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            volumeKeyController.onVolumeKey = null
            viewModel.flushProgressImmediately()
            val window = (view.context as? Activity)?.window ?: return@onDispose
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val attrs = window.attributes
            attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            window.attributes = attrs
            WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.systemBars())
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .then(
                if (state.settings.immersiveFullscreen) Modifier
                else Modifier.statusBarsPadding().navigationBarsPadding()
            )
    ) {
        when {
            state.isLoading -> {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = palette.accent,
                    strokeWidth = 2.dp
                )
            }

            state.errorMessage != null -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.onBackground
                    )
                }
            }

            else -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val viewportWidthPx = with(density) { maxWidth.roundToPx() }
                    val viewportHeightPx = with(density) { maxHeight.roundToPx() }
                    val isTwoColumnSpread = state.settings.readingMode == ReadingMode.PAGE_CURL &&
                        state.settings.twoColumnLandscape &&
                        maxWidth >= 600.dp &&
                        maxWidth > maxHeight
                    val pageWidthPx = if (isTwoColumnSpread) {
                        (viewportWidthPx / 2).coerceAtLeast(100)
                    } else {
                        viewportWidthPx
                    }
                    val pageStep = if (isTwoColumnSpread) 2 else 1

                    fun formatRemLabel(wordCount: Int, pageIdx: Int, totalPages: Int): String {
                        if (wordCount <= 0 || totalPages <= 0) return ""
                        val remFrac = ((totalPages - 1 - pageIdx).toFloat() / totalPages.toFloat()).coerceIn(0f, 1f)
                        return strings.formatChapterRemainingShort(
                            ReadingStatsCalculator.estimateChapterRemainingMinutes(wordCount, remFrac)
                        )
                    }

                    var pages by remember { mutableStateOf<List<ReaderPage>>(emptyList()) }
                    var nextChapterFirstSpread by remember { mutableStateOf<Pair<ReaderPage, ReaderPage?>?>(null) }
                    var nextChapterTotalPages by remember { mutableIntStateOf(1) }
                    var prevChapterLastSpread by remember { mutableStateOf<Pair<ReaderPage, ReaderPage?>?>(null) }
                    var prevChapterTotalPages by remember { mutableIntStateOf(1) }

                    // Paginate bab aktif di background agar UI tidak stutter
                    LaunchedEffect(
                        state.blocks,
                        state.chapterImages,
                        state.chapterHighlights,
                        state.settings.fontFamily,
                        state.settings.customFontPath,
                        state.settings.fontSizeSp,
                        state.settings.lineHeightMultiplier,
                        state.settings.horizontalMarginDp,
                        state.settings.textAlignJustify,
                        state.settings.paragraphIndent,
                        state.settings.dropCapEnabled,
                        palette.mode,
                        pageWidthPx,
                        viewportHeightPx
                    ) {
                        val computed = withContext(Dispatchers.Default) {
                            PaginationEngine.paginate(
                                blocks = state.blocks,
                                highlights = state.chapterHighlights,
                                chapterImages = state.chapterImages,
                                settings = state.settings,
                                palette = palette,
                                textMeasurer = textMeasurer,
                                density = density,
                                viewportWidthPx = pageWidthPx,
                                viewportHeightPx = viewportHeightPx
                            )
                        }
                        pages = computed
                    }

                    // Paginate halaman pertama (atau spread pertama) bab berikutnya
                    LaunchedEffect(
                        state.nextChapter,
                        state.allHighlights,
                        state.settings.fontFamily,
                        state.settings.customFontPath,
                        state.settings.fontSizeSp,
                        state.settings.lineHeightMultiplier,
                        state.settings.horizontalMarginDp,
                        state.settings.textAlignJustify,
                        state.settings.paragraphIndent,
                        state.settings.dropCapEnabled,
                        palette.mode,
                        pageWidthPx,
                        viewportHeightPx,
                        isTwoColumnSpread
                    ) {
                        val nextBundle = state.nextChapter
                        if (nextBundle == null) {
                            nextChapterFirstSpread = null
                            nextChapterTotalPages = 1
                        } else {
                            val nextHighlights = state.allHighlights.filter { it.chapterIndex == nextBundle.chapterIndex }
                            val nextPages = withContext(Dispatchers.Default) {
                                PaginationEngine.paginate(
                                    blocks = nextBundle.blocks,
                                    highlights = nextHighlights,
                                    chapterImages = nextBundle.images,
                                    settings = state.settings,
                                    palette = palette,
                                    textMeasurer = textMeasurer,
                                    density = density,
                                    viewportWidthPx = pageWidthPx,
                                    viewportHeightPx = viewportHeightPx
                                )
                            }
                            val first = nextPages.firstOrNull()
                            nextChapterFirstSpread = first?.let { it to nextPages.getOrNull(1) }
                            nextChapterTotalPages = nextPages.size.coerceAtLeast(1)
                        }
                    }

                    // Paginate halaman terakhir (atau spread terakhir) bab sebelumnya
                    LaunchedEffect(
                        state.previousChapter,
                        state.allHighlights,
                        state.settings.fontFamily,
                        state.settings.customFontPath,
                        state.settings.fontSizeSp,
                        state.settings.lineHeightMultiplier,
                        state.settings.horizontalMarginDp,
                        state.settings.textAlignJustify,
                        state.settings.paragraphIndent,
                        state.settings.dropCapEnabled,
                        palette.mode,
                        pageWidthPx,
                        viewportHeightPx,
                        isTwoColumnSpread
                    ) {
                        val prevBundle = state.previousChapter
                        if (prevBundle == null) {
                            prevChapterLastSpread = null
                            prevChapterTotalPages = 1
                        } else {
                            val prevHighlights = state.allHighlights.filter { it.chapterIndex == prevBundle.chapterIndex }
                            val prevPages = withContext(Dispatchers.Default) {
                                PaginationEngine.paginate(
                                    blocks = prevBundle.blocks,
                                    highlights = prevHighlights,
                                    chapterImages = prevBundle.images,
                                    settings = state.settings,
                                    palette = palette,
                                    textMeasurer = textMeasurer,
                                    density = density,
                                    viewportWidthPx = pageWidthPx,
                                    viewportHeightPx = viewportHeightPx
                                )
                            }
                            prevChapterLastSpread = if (prevPages.isEmpty()) {
                                null
                            } else if (isTwoColumnSpread) {
                                val startIdx = (prevPages.lastIndex / 2) * 2
                                prevPages[startIdx] to prevPages.getOrNull(startIdx + 1)
                            } else {
                                prevPages.last() to null
                            }
                            prevChapterTotalPages = prevPages.size.coerceAtLeast(1)
                        }
                    }

                    var currentPageIndex by remember { mutableIntStateOf(0) }

                    LaunchedEffect(pages, state.currentChapterIndex, state.jumpToEndOfChapter, isTwoColumnSpread) {
                        if (pages.isEmpty()) return@LaunchedEffect
                        val rawIdx = if (state.jumpToEndOfChapter) {
                            viewModel.consumeJumpToEnd()
                            pages.lastIndex.coerceAtLeast(0)
                        } else {
                            PaginationEngine.findPageIndexForPosition(
                                pages = pages,
                                paragraphIndex = state.currentParagraphIndex,
                                charOffset = state.currentCharOffset
                            )
                        }
                        val targetIdx = if (isTwoColumnSpread) (rawIdx / 2) * 2 else rawIdx
                        currentPageIndex = targetIdx
                        pages.getOrNull(targetIdx)?.let { page ->
                            viewModel.onReadingPositionChanged(page.firstParagraphIndex, page.firstCharOffset)
                        }
                    }

                    val rawSafeIdx = currentPageIndex.coerceIn(0, (pages.lastIndex).coerceAtLeast(0))
                    val safePageIndex = if (isTwoColumnSpread) (rawSafeIdx / 2) * 2 else rawSafeIdx

                    // Estimasi sisa waktu bab aktif
                    val chapterRemainingFraction = if (state.settings.readingMode == ReadingMode.PAGE_CURL && pages.isNotEmpty()) {
                        ((pages.size - 1 - safePageIndex).toFloat() / pages.size.toFloat()).coerceIn(0f, 1f)
                    } else if (state.blocks.size > 1) {
                        (1f - (state.currentParagraphIndex.toFloat() / (state.blocks.size - 1).toFloat())).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val chapterRemainingMins = ReadingStatsCalculator.estimateChapterRemainingMinutes(
                        chapterWordCount = state.currentChapterWordCount,
                        remainingFraction = chapterRemainingFraction
                    )
                    val chapterRemainingLabel = if (state.currentChapterWordCount > 0) {
                        strings.formatChapterRemainingShort(chapterRemainingMins)
                    } else {
                        ""
                    }

                    // Daftarkan kontrol tombol Volume saat sheet, modal, & seleksi tertutup
                    DisposableEffect(
                        state.settings.volumeKeyPaging,
                        state.settings.readingMode,
                        pages,
                        safePageIndex,
                        state.canGoNextChapter,
                        state.canGoPreviousChapter,
                        showSettingsSheet,
                        showTocSheet,
                        showSearchSheet,
                        activeSelection,
                        activeFootnoteText,
                        editingHighlight,
                        zoomedImage
                    ) {
                        val active = state.settings.volumeKeyPaging &&
                            !showSettingsSheet &&
                            !showTocSheet &&
                            !showSearchSheet &&
                            activeSelection == null &&
                            activeFootnoteText == null &&
                            editingHighlight == null &&
                            zoomedImage == null
                        volumeKeyController.onVolumeKey = if (active) { isDown ->
                            if (state.settings.readingMode == ReadingMode.PAGE_CURL) {
                                if (isDown) {
                                    if (safePageIndex + pageStep <= pages.lastIndex) {
                                        val nextIdx = safePageIndex + pageStep
                                        currentPageIndex = nextIdx
                                        pages.getOrNull(nextIdx)?.let {
                                            viewModel.onReadingPositionChanged(it.firstParagraphIndex, it.firstCharOffset)
                                        }
                                    } else if (state.canGoNextChapter) {
                                        viewModel.goToNextChapter()
                                    }
                                } else {
                                    if (safePageIndex - pageStep >= 0) {
                                        val prevIdx = safePageIndex - pageStep
                                        currentPageIndex = prevIdx
                                        pages.getOrNull(prevIdx)?.let {
                                            viewModel.onReadingPositionChanged(it.firstParagraphIndex, it.firstCharOffset)
                                        }
                                    } else if (state.canGoPreviousChapter) {
                                        viewModel.goToPreviousChapter(jumpToEnd = true)
                                    }
                                }
                                true
                            } else {
                                if (isDown && state.canGoNextChapter) {
                                    viewModel.goToNextChapter()
                                } else if (!isDown && state.canGoPreviousChapter) {
                                    viewModel.goToPreviousChapter(jumpToEnd = false)
                                }
                                true
                            }
                        } else {
                            null
                        }
                        onDispose {
                            volumeKeyController.onVolumeKey = null
                        }
                    }

                    if (state.settings.readingMode == ReadingMode.PAGE_CURL) {
                        val bookPercentInt = state.progressPercent.roundToInt()

                        var currentRendered by remember { mutableStateOf<RenderedPageResult?>(null) }
                        var nextRendered by remember { mutableStateOf<RenderedPageResult?>(null) }
                        var prevRendered by remember { mutableStateOf<RenderedPageResult?>(null) }

                        LaunchedEffect(
                            pages, safePageIndex, state.chapterImages, state.currentChapterTitle,
                            state.currentChapterWordCount, bookPercentInt, state.settings, palette,
                            viewportWidthPx, viewportHeightPx, isTwoColumnSpread
                        ) {
                            val page = pages.getOrNull(safePageIndex) ?: return@LaunchedEffect
                            currentRendered = withContext(Dispatchers.Default) {
                                if (isTwoColumnSpread) {
                                    val rightPage = pages.getOrNull(safePageIndex + 1)
                                    PageBitmapRenderer.renderSpread(
                                        leftPage = page,
                                        rightPage = rightPage,
                                        chapterImages = state.chapterImages,
                                        chapterTitle = state.currentChapterTitle,
                                        totalPagesInChapter = pages.size,
                                        bookProgressPercent = bookPercentInt,
                                        settings = state.settings,
                                        palette = palette,
                                        textMeasurer = textMeasurer,
                                        density = density,
                                        fullWidthPx = viewportWidthPx,
                                        heightPx = viewportHeightPx,
                                        leftRemainingLabel = "",
                                        rightRemainingLabel = formatRemLabel(state.currentChapterWordCount, safePageIndex + 1, pages.size)
                                    )
                                } else {
                                    PageBitmapRenderer.renderPage(
                                        page = page,
                                        chapterImages = state.chapterImages,
                                        chapterTitle = state.currentChapterTitle,
                                        totalPagesInChapter = pages.size,
                                        bookProgressPercent = bookPercentInt,
                                        settings = state.settings,
                                        palette = palette,
                                        textMeasurer = textMeasurer,
                                        density = density,
                                        widthPx = viewportWidthPx,
                                        heightPx = viewportHeightPx,
                                        chapterRemainingLabel = formatRemLabel(state.currentChapterWordCount, safePageIndex, pages.size)
                                    )
                                }
                            }
                        }

                        LaunchedEffect(
                            pages, safePageIndex, nextChapterFirstSpread, state.nextChapter,
                            nextChapterTotalPages, state.chapterImages, state.currentChapterTitle,
                            state.currentChapterWordCount, bookPercentInt, state.settings, palette,
                            viewportWidthPx, viewportHeightPx, isTwoColumnSpread
                        ) {
                            val nextIdx = safePageIndex + pageStep
                            val nextPageInChapter = pages.getOrNull(nextIdx)
                            nextRendered = withContext(Dispatchers.Default) {
                                when {
                                    nextPageInChapter != null -> {
                                        if (isTwoColumnSpread) {
                                            PageBitmapRenderer.renderSpread(
                                                leftPage = nextPageInChapter,
                                                rightPage = pages.getOrNull(nextIdx + 1),
                                                chapterImages = state.chapterImages,
                                                chapterTitle = state.currentChapterTitle,
                                                totalPagesInChapter = pages.size,
                                                bookProgressPercent = bookPercentInt,
                                                settings = state.settings,
                                                palette = palette,
                                                textMeasurer = textMeasurer,
                                                density = density,
                                                fullWidthPx = viewportWidthPx,
                                                heightPx = viewportHeightPx,
                                                leftRemainingLabel = "",
                                                rightRemainingLabel = formatRemLabel(state.currentChapterWordCount, nextIdx + 1, pages.size)
                                            )
                                        } else {
                                            PageBitmapRenderer.renderPage(
                                                page = nextPageInChapter,
                                                chapterImages = state.chapterImages,
                                                chapterTitle = state.currentChapterTitle,
                                                totalPagesInChapter = pages.size,
                                                bookProgressPercent = bookPercentInt,
                                                settings = state.settings,
                                                palette = palette,
                                                textMeasurer = textMeasurer,
                                                density = density,
                                                widthPx = viewportWidthPx,
                                                heightPx = viewportHeightPx,
                                                chapterRemainingLabel = formatRemLabel(state.currentChapterWordCount, nextIdx, pages.size)
                                            )
                                        }
                                    }

                                    nextChapterFirstSpread != null && state.nextChapter != null -> {
                                        val nb = state.nextChapter!!
                                        val (firstPage, secondPage) = nextChapterFirstSpread!!
                                        val nextPercent = (((nb.chapterIndex.toFloat()) / state.spine.size.coerceAtLeast(1)) * 100f)
                                            .roundToInt().coerceIn(0, 100)
                                        if (isTwoColumnSpread) {
                                            PageBitmapRenderer.renderSpread(
                                                leftPage = firstPage,
                                                rightPage = secondPage,
                                                chapterImages = nb.images,
                                                chapterTitle = nb.title,
                                                totalPagesInChapter = nextChapterTotalPages,
                                                bookProgressPercent = nextPercent,
                                                settings = state.settings,
                                                palette = palette,
                                                textMeasurer = textMeasurer,
                                                density = density,
                                                fullWidthPx = viewportWidthPx,
                                                heightPx = viewportHeightPx,
                                                leftRemainingLabel = "",
                                                rightRemainingLabel = formatRemLabel(nb.wordCount, 1, nextChapterTotalPages)
                                            )
                                        } else {
                                            PageBitmapRenderer.renderPage(
                                                page = firstPage,
                                                chapterImages = nb.images,
                                                chapterTitle = nb.title,
                                                totalPagesInChapter = nextChapterTotalPages,
                                                bookProgressPercent = nextPercent,
                                                settings = state.settings,
                                                palette = palette,
                                                textMeasurer = textMeasurer,
                                                density = density,
                                                widthPx = viewportWidthPx,
                                                heightPx = viewportHeightPx,
                                                chapterRemainingLabel = formatRemLabel(nb.wordCount, 0, nextChapterTotalPages)
                                            )
                                        }
                                    }

                                    else -> null
                                }
                            }
                        }

                        LaunchedEffect(
                            pages, safePageIndex, prevChapterLastSpread, state.previousChapter,
                            prevChapterTotalPages, state.chapterImages, state.currentChapterTitle,
                            state.currentChapterWordCount, bookPercentInt, state.settings, palette,
                            viewportWidthPx, viewportHeightPx, isTwoColumnSpread
                        ) {
                            val prevIdx = safePageIndex - pageStep
                            val prevPageInChapter = pages.getOrNull(prevIdx)
                            prevRendered = withContext(Dispatchers.Default) {
                                when {
                                    prevPageInChapter != null -> {
                                        if (isTwoColumnSpread) {
                                            PageBitmapRenderer.renderSpread(
                                                leftPage = prevPageInChapter,
                                                rightPage = pages.getOrNull(prevIdx + 1),
                                                chapterImages = state.chapterImages,
                                                chapterTitle = state.currentChapterTitle,
                                                totalPagesInChapter = pages.size,
                                                bookProgressPercent = bookPercentInt,
                                                settings = state.settings,
                                                palette = palette,
                                                textMeasurer = textMeasurer,
                                                density = density,
                                                fullWidthPx = viewportWidthPx,
                                                heightPx = viewportHeightPx,
                                                leftRemainingLabel = "",
                                                rightRemainingLabel = formatRemLabel(state.currentChapterWordCount, prevIdx + 1, pages.size)
                                            )
                                        } else {
                                            PageBitmapRenderer.renderPage(
                                                page = prevPageInChapter,
                                                chapterImages = state.chapterImages,
                                                chapterTitle = state.currentChapterTitle,
                                                totalPagesInChapter = pages.size,
                                                bookProgressPercent = bookPercentInt,
                                                settings = state.settings,
                                                palette = palette,
                                                textMeasurer = textMeasurer,
                                                density = density,
                                                widthPx = viewportWidthPx,
                                                heightPx = viewportHeightPx,
                                                chapterRemainingLabel = formatRemLabel(state.currentChapterWordCount, prevIdx, pages.size)
                                            )
                                        }
                                    }

                                    prevChapterLastSpread != null && state.previousChapter != null -> {
                                        val pb = state.previousChapter!!
                                        val (leftLast, rightLast) = prevChapterLastSpread!!
                                        val prevPercent = (((pb.chapterIndex + 0.9f) / state.spine.size.coerceAtLeast(1)) * 100f)
                                            .roundToInt().coerceIn(0, 100)
                                        if (isTwoColumnSpread) {
                                            PageBitmapRenderer.renderSpread(
                                                leftPage = leftLast,
                                                rightPage = rightLast,
                                                chapterImages = pb.images,
                                                chapterTitle = pb.title,
                                                totalPagesInChapter = prevChapterTotalPages,
                                                bookProgressPercent = prevPercent,
                                                settings = state.settings,
                                                palette = palette,
                                                textMeasurer = textMeasurer,
                                                density = density,
                                                fullWidthPx = viewportWidthPx,
                                                heightPx = viewportHeightPx,
                                                leftRemainingLabel = "",
                                                rightRemainingLabel = strings.endOfChapter
                                            )
                                        } else {
                                            PageBitmapRenderer.renderPage(
                                                page = leftLast,
                                                chapterImages = pb.images,
                                                chapterTitle = pb.title,
                                                totalPagesInChapter = prevChapterTotalPages,
                                                bookProgressPercent = prevPercent,
                                                settings = state.settings,
                                                palette = palette,
                                                textMeasurer = textMeasurer,
                                                density = density,
                                                widthPx = viewportWidthPx,
                                                heightPx = viewportHeightPx,
                                                chapterRemainingLabel = strings.endOfChapter
                                            )
                                        }
                                    }

                                    else -> null
                                }
                            }
                        }

                        val canGoNext = safePageIndex + pageStep <= pages.lastIndex || state.canGoNextChapter
                        val canGoPrevious = safePageIndex - pageStep >= 0 || state.canGoPreviousChapter

                        PageCurlView(
                            currentBitmap = currentRendered?.bitmap,
                            nextBitmap = nextRendered?.bitmap,
                            previousBitmap = prevRendered?.bitmap,
                            canGoNext = canGoNext,
                            canGoPrevious = canGoPrevious,
                            palette = palette,
                            hapticFeedbackEnabled = state.settings.hapticFeedbackEnabled,
                            selectionActive = activeSelection != null,
                            onTurnNext = {
                                activeSelection = null
                                if (safePageIndex + pageStep <= pages.lastIndex) {
                                    val nextIdx = safePageIndex + pageStep
                                    nextRendered?.let { currentRendered = it }
                                    currentPageIndex = nextIdx
                                    pages.getOrNull(nextIdx)?.let {
                                        viewModel.onReadingPositionChanged(it.firstParagraphIndex, it.firstCharOffset)
                                    }
                                } else if (state.canGoNextChapter) {
                                    nextRendered?.let { currentRendered = it }
                                    viewModel.goToNextChapter()
                                }
                            },
                            onTurnPrevious = {
                                activeSelection = null
                                if (safePageIndex - pageStep >= 0) {
                                    val prevIdx = safePageIndex - pageStep
                                    prevRendered?.let { currentRendered = it }
                                    currentPageIndex = prevIdx
                                    pages.getOrNull(prevIdx)?.let {
                                        viewModel.onReadingPositionChanged(it.firstParagraphIndex, it.firstCharOffset)
                                    }
                                } else if (state.canGoPreviousChapter) {
                                    prevRendered?.let { currentRendered = it }
                                    viewModel.goToPreviousChapter(jumpToEnd = true)
                                }
                            },
                            onTap = { offset ->
                                if (activeSelection != null) {
                                    activeSelection = null
                                    return@PageCurlView
                                }
                                val rendered = currentRendered
                                val footnoteKey = rendered?.let {
                                    PageBitmapRenderer.findFootnoteAt(it.hitBoxes, offset)
                                }
                                val footnoteBody = footnoteKey?.let { resolveFootnote(it) }
                                if (!footnoteBody.isNullOrBlank()) {
                                    showOverlay = false
                                    activeFootnoteText = footnoteBody
                                    return@PageCurlView
                                }
                                val tappedHighlight = rendered?.let {
                                    PageBitmapRenderer.findHighlightAt(
                                        hitBoxes = it.hitBoxes,
                                        highlights = state.chapterHighlights,
                                        touchOffset = offset
                                    )
                                }
                                if (tappedHighlight != null) {
                                    showOverlay = false
                                    editingHighlight = tappedHighlight
                                    return@PageCurlView
                                }
                                val imageHit = rendered?.let {
                                    PageBitmapRenderer.findImageAt(it.imageHitBoxes, offset)
                                }
                                if (imageHit != null) {
                                    val bmp = state.chapterImages[imageHit.entryPath]
                                    if (bmp != null) {
                                        showOverlay = false
                                        zoomedImage = bmp to imageHit.altText
                                        return@PageCurlView
                                    }
                                }
                                showOverlay = !showOverlay
                            },
                            onLongPress = { offset ->
                                val hitBoxes = currentRendered?.hitBoxes.orEmpty()
                                val point = PageBitmapRenderer.findCharAt(
                                    hitBoxes = hitBoxes,
                                    touchOffset = offset,
                                    strictHit = true
                                ) ?: return@PageCurlView
                                val initial = PageBitmapRenderer.expandToWordSelection(
                                    hitBoxes = hitBoxes,
                                    point = point
                                ) ?: return@PageCurlView
                                showOverlay = false
                                activeSelectionHitBoxes = hitBoxes
                                activeSelection = initial
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        VerticalScrollReader(
                            chapterIndex = state.currentChapterIndex,
                            blocks = state.blocks,
                            chapterImages = state.chapterImages,
                            highlights = state.chapterHighlights,
                            initialParagraphIndex = state.currentParagraphIndex,
                            settings = state.settings,
                            palette = palette,
                            canGoPreviousChapter = state.canGoPreviousChapter,
                            canGoNextChapter = state.canGoNextChapter,
                            onParagraphVisible = { paragraphIdx ->
                                viewModel.onReadingPositionChanged(paragraphIdx, 0)
                            },
                            onPreviousChapter = { viewModel.goToPreviousChapter(jumpToEnd = false) },
                            onNextChapter = { viewModel.goToNextChapter() },
                            onToggleOverlay = {
                                if (activeSelection != null) {
                                    activeSelection = null
                                } else {
                                    showOverlay = !showOverlay
                                }
                            },
                            onFootnoteClick = { key ->
                                val note = resolveFootnote(key)
                                if (!note.isNullOrBlank()) {
                                    showOverlay = false
                                    activeFootnoteText = note
                                }
                            },
                            onHighlightClick = { hl ->
                                showOverlay = false
                                editingHighlight = hl
                            },
                            onImageClick = { entryPath, altText ->
                                state.chapterImages[entryPath]?.let { bmp ->
                                    showOverlay = false
                                    zoomedImage = bmp to altText
                                }
                            },
                            onStartSelection = { hitBoxes, initial ->
                                showOverlay = false
                                activeSelectionHitBoxes = hitBoxes
                                activeSelection = initial
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Bilah progres tipis 2.dp di tepi bawah layar (bisa dimatikan di pengaturan)
                    if (state.settings.showBottomProgressBar && !showOverlay && zoomedImage == null) {
                        val barFraction = (state.progressPercent / 100f).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(2.5.dp)
                                .background(palette.divider.copy(alpha = 0.45f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(barFraction)
                                    .background(palette.accent.copy(alpha = 0.78f))
                            )
                        }
                    }

                    // Strip tepi kiri tak terlihat untuk gesture kecerahan vertikal
                    if (state.settings.brightnessGestureEnabled &&
                        activeSelection == null &&
                        activeFootnoteText == null &&
                        editingHighlight == null &&
                        zoomedImage == null &&
                        !showOverlay &&
                        !showSettingsSheet &&
                        !showTocSheet &&
                        !showSearchSheet
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .width(28.dp)
                                .fillMaxHeight(0.75f)
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures(
                                        onDragStart = {
                                            val window = (view.context as? Activity)?.window
                                            val cur = window?.attributes?.screenBrightness ?: -1f
                                            if (cur > 0f) brightnessLevel = cur
                                        },
                                        onVerticalDrag = { change, dragAmount ->
                                            change.consume()
                                            val window = (view.context as? Activity)?.window ?: return@detectVerticalDragGestures
                                            val delta = -dragAmount / (size.height.toFloat().coerceAtLeast(1f))
                                            val updated = (brightnessLevel + delta).coerceIn(0.05f, 1.0f)
                                            brightnessLevel = updated
                                            val attrs = window.attributes
                                            attrs.screenBrightness = updated
                                            window.attributes = attrs
                                            brightnessHudTrigger++
                                        }
                                    )
                                }
                        )
                    }

                    // Indikator kecerahan mengambang minimalis
                    AnimatedVisibility(
                        visible = showBrightnessHud,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 20.dp)
                    ) {
                        Surface(
                            color = palette.surface.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(20.dp),
                            shadowElevation = 6.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.BrightnessMedium,
                                    contentDescription = strings.brightnessCd,
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${(brightnessLevel * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.onBackground
                                )
                            }
                        }
                    }

                    // Overlay Seleksi Seret (drag-to-select handle kiri/kanan + toolbar stabilo)
                    activeSelection?.let { sel ->
                        val startPoint = sel.start
                        val endPoint = sel.end
                        val overlapping = state.chapterHighlights.firstOrNull { hl ->
                            hl.paragraphIndex in startPoint.paragraphIndex..endPoint.paragraphIndex &&
                                (hl.paragraphIndex != startPoint.paragraphIndex || hl.endOffset > startPoint.charOffsetInParagraph) &&
                                (hl.paragraphIndex != endPoint.paragraphIndex || hl.startOffset < endPoint.charOffsetInParagraph)
                        }
                        TextSelectionOverlay(
                            hitBoxes = activeSelectionHitBoxes,
                            selection = sel,
                            overlappingHighlight = overlapping,
                            viewportHeightPx = viewportHeightPx,
                            onSelectionChange = { activeSelection = it },
                            onApplyHighlights = { ranges, color, note ->
                                viewModel.addHighlightsBatch(ranges, color, note)
                            },
                            onUpdateNote = viewModel::updateHighlightNote,
                            onDeleteHighlight = viewModel::deleteHighlight,
                            onCopiedFeedback = { triggerToast(strings.textCopiedToast) },
                            onDismiss = { activeSelection = null },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Pil notifikasi singkat (salin teks / impor font)
                    AnimatedVisibility(
                        visible = showToast,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 28.dp)
                    ) {
                        Surface(
                            color = palette.accent,
                            shape = RoundedCornerShape(18.dp),
                            shadowElevation = 4.dp
                        ) {
                            Text(
                                text = toastMessage,
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.onAccent,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }

                    // Overlay Top Bar
                    AnimatedVisibility(
                        visible = showOverlay,
                        enter = fadeIn() + slideInVertically { -it },
                        exit = fadeOut() + slideOutVertically { -it },
                        modifier = Modifier.align(Alignment.TopCenter)
                    ) {
                        Surface(
                            color = palette.surface.copy(alpha = 0.96f),
                            shadowElevation = 2.dp
                        ) {
                            Column(modifier = Modifier.statusBarsPadding()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = {
                                        viewModel.flushProgressImmediately()
                                        onBack()
                                    }) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                            contentDescription = strings.backCd,
                                            tint = palette.onBackground
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = state.book?.title.orEmpty(),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = palette.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = state.currentChapterTitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.onSurfaceSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = {
                                        showOverlay = false
                                        showSearchSheet = true
                                    }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Search,
                                            contentDescription = strings.searchInBookCd,
                                            tint = palette.onBackground
                                        )
                                    }
                                    IconButton(onClick = viewModel::toggleBookmarkAtCurrentPosition) {
                                        Icon(
                                            imageVector = if (state.isCurrentPositionBookmarked) {
                                                Icons.Filled.Bookmark
                                            } else {
                                                Icons.Outlined.BookmarkBorder
                                            },
                                            contentDescription = strings.bookmarkCd,
                                            tint = if (state.isCurrentPositionBookmarked) {
                                                palette.accent
                                            } else {
                                                palette.onBackground
                                            }
                                        )
                                    }
                                    IconButton(onClick = {
                                        showOverlay = false
                                        showTocSheet = true
                                    }) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.FormatListBulleted,
                                            contentDescription = strings.tocAndNotesCd,
                                            tint = palette.onBackground
                                        )
                                    }
                                    IconButton(onClick = { showSettingsSheet = true }) {
                                        Icon(
                                            imageVector = Icons.Outlined.TextFields,
                                            contentDescription = strings.displaySettingsCd,
                                            tint = palette.onBackground
                                        )
                                    }
                                }
                                HorizontalDivider(color = palette.divider)
                            }
                        }
                    }

                    // Overlay Bottom Bar
                    AnimatedVisibility(
                        visible = showOverlay,
                        enter = fadeIn() + slideInVertically { it },
                        exit = fadeOut() + slideOutVertically { it },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        val remainingMins = ReadingStatsCalculator.estimateRemainingMinutes(
                            estimatedTotalWords = state.book?.estimatedTotalWords ?: 0,
                            progressPercent = state.progressPercent
                        )
                        Surface(
                            color = palette.surface.copy(alpha = 0.96f),
                            shadowElevation = 4.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 20.dp, vertical = 14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = buildString {
                                            append(strings.chapterShort(state.currentChapterIndex + 1, state.spine.size.coerceAtLeast(1)))
                                            if (chapterRemainingLabel.isNotBlank()) {
                                                append(" · $chapterRemainingLabel")
                                            } else {
                                                append(" · ${strings.formatRemainingMinutes(remainingMins)}")
                                            }
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.onBackground
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (state.settings.readingMode == ReadingMode.PAGE_CURL && pages.isNotEmpty()) {
                                            val pageLabel = if (isTwoColumnSpread && safePageIndex + 1 < pages.size) {
                                                strings.pageShortSpread(safePageIndex + 1, safePageIndex + 2, pages.size)
                                            } else {
                                                strings.pageShortSingle(safePageIndex + 1, pages.size)
                                            }
                                            "$pageLabel · ${state.progressPercent.roundToInt()}%"
                                        } else {
                                            "${state.progressPercent.roundToInt()}%"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.onSurfaceSecondary
                                    )
                                }
                                if (chapterRemainingLabel.isNotBlank() && remainingMins > 0) {
                                    Text(
                                        text = strings.bookTotalPrefix(strings.formatRemainingMinutes(remainingMins)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.onSurfaceSecondary,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                                if (pages.size > 1 && state.settings.readingMode == ReadingMode.PAGE_CURL) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Slider(
                                        value = safePageIndex.toFloat(),
                                        onValueChange = { newVal ->
                                            val rawTarget = newVal.roundToInt().coerceIn(0, pages.lastIndex)
                                            val target = if (isTwoColumnSpread) (rawTarget / 2) * 2 else rawTarget
                                            currentPageIndex = target
                                            pages.getOrNull(target)?.let {
                                                viewModel.onReadingPositionChanged(it.firstParagraphIndex, it.firstCharOffset)
                                            }
                                        },
                                        valueRange = 0f..pages.lastIndex.toFloat(),
                                        colors = SliderDefaults.colors(
                                            thumbColor = palette.accent,
                                            activeTrackColor = palette.accent,
                                            inactiveTrackColor = palette.surfaceVariant
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pratinjau Gambar Full-Screen (Pinch-to-Zoom & Double-Tap)
        zoomedImage?.let { (bmp, alt) ->
            ImageZoomOverlay(
                bitmap = bmp,
                altText = alt,
                onDismiss = { zoomedImage = null },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Filter Hangat (Warmth Tint / Blue-Light Filter) non-interaktif di atas seluruh layar baca
        if (state.settings.warmthTint > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFFF9800).copy(alpha = state.settings.warmthTint))
            )
        }
    }

    activeFootnoteText?.let { note ->
        FootnotePopupDialog(
            noteText = note,
            onDismiss = { activeFootnoteText = null }
        )
    }

    editingHighlight?.let { hl ->
        val liveHighlight = state.chapterHighlights.firstOrNull { it.id == hl.id } ?: hl
        HighlightEditDialog(
            highlight = liveHighlight,
            onColorChange = { newColor -> viewModel.updateHighlightColor(liveHighlight.id, newColor) },
            onSaveNote = { newNote -> viewModel.updateHighlightNote(liveHighlight.id, newNote) },
            onDelete = { viewModel.deleteHighlight(liveHighlight) },
            onCopiedFeedback = { triggerToast(strings.textCopiedToast) },
            onDismiss = { editingHighlight = null }
        )
    }

    if (showSettingsSheet) {
        ReaderSettingsSheet(
            settings = state.settings,
            customFonts = customFonts,
            onDismiss = { showSettingsSheet = false },
            onThemeChange = viewModel::updateThemeMode,
            onWarmthTintChange = viewModel::updateWarmthTint,
            onFontFamilyChange = viewModel::updateFontFamily,
            onSelectCustomFont = { path -> viewModel.updateCustomFontPath(path) },
            onImportCustomFontClick = {
                fontImportLauncher.launch(
                    arrayOf(
                        "font/ttf",
                        "font/otf",
                        "application/x-font-ttf",
                        "application/x-font-opentype",
                        "application/octet-stream",
                        "*/*"
                    )
                )
            },
            onDeleteCustomFont = { entry ->
                CustomFontManager.deleteFont(entry.filePath)
                if (state.settings.customFontPath == entry.filePath) {
                    viewModel.updateCustomFontPath(null)
                }
                customFonts = CustomFontManager.listCustomFonts(context)
            },
            onFontSizeChange = viewModel::updateFontSize,
            onLineHeightChange = viewModel::updateLineHeight,
            onMarginChange = viewModel::updateHorizontalMargin,
            onReadingModeChange = viewModel::updateReadingMode,
            onTwoColumnLandscapeChange = viewModel::updateTwoColumnLandscape,
            onTextAlignJustifyChange = viewModel::updateTextAlignJustify,
            onParagraphIndentChange = viewModel::updateParagraphIndent,
            onDropCapChange = viewModel::updateDropCapEnabled,
            onImmersiveFullscreenChange = viewModel::updateImmersiveFullscreen,
            onKeepScreenOnChange = viewModel::updateKeepScreenOn,
            onShowBottomProgressBarChange = viewModel::updateShowBottomProgressBar,
            onVolumeKeyPagingChange = viewModel::updateVolumeKeyPaging,
            onHapticFeedbackChange = viewModel::updateHapticFeedbackEnabled,
            onBrightnessGestureChange = viewModel::updateBrightnessGestureEnabled,
            onLanguageChange = viewModel::updateAppLanguage
        )
    }

    if (showTocSheet) {
        TocNotesSheet(
            toc = state.toc,
            currentChapterIndex = state.currentChapterIndex,
            bookmarks = state.bookmarks,
            highlights = state.allHighlights,
            onSelectChapter = { chIdx, pIdx ->
                viewModel.goToChapter(chapterIndex = chIdx, paragraphIndex = pIdx)
            },
            onDeleteBookmark = viewModel::deleteBookmark,
            onDeleteHighlight = viewModel::deleteHighlight,
            onExportMarkdown = {
                val safeTitle = (state.book?.title ?: "Lumina")
                    .replace(Regex("[^A-Za-z0-9._ -]"), "")
                    .trim()
                    .replace(' ', '_')
                    .ifBlank { "Lumina_Catatan" }
                markdownExportLauncher.launch("${safeTitle}_${strings.markdownDefaultSuffix}.md")
            },
            onDismiss = { showTocSheet = false }
        )
    }

    if (showSearchSheet) {
        InBookSearchSheet(
            query = state.searchQuery,
            isSearching = state.isSearching,
            results = state.searchResults,
            onQueryChange = viewModel::onSearchQueryChange,
            onSearch = viewModel::runSearchNow,
            onSelectResult = { res ->
                viewModel.goToChapter(
                    chapterIndex = res.chapterIndex,
                    paragraphIndex = res.paragraphIndex
                )
            },
            onDismiss = { showSearchSheet = false }
        )
    }
}
