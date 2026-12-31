package com.lumina.reader.ui.reader

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lumina.reader.data.local.entity.BookEntity
import com.lumina.reader.data.local.entity.BookmarkEntity
import com.lumina.reader.data.local.entity.HighlightEntity
import com.lumina.reader.data.preferences.AppLanguage
import com.lumina.reader.data.preferences.ReaderSettings
import com.lumina.reader.data.preferences.ReadingMode
import com.lumina.reader.data.preferences.SettingsDataStore
import com.lumina.reader.data.repository.BookRepository
import com.lumina.reader.epub.model.ContentBlock
import com.lumina.reader.epub.model.ParsedChapter
import com.lumina.reader.epub.model.SpineItem
import com.lumina.reader.epub.model.TocItem
import com.lumina.reader.ui.reader.components.InBookSearchResult
import com.lumina.reader.ui.reader.curl.ParagraphHighlightRange
import com.lumina.reader.ui.theme.HighlightColor
import com.lumina.reader.ui.theme.ReaderFontFamily
import com.lumina.reader.ui.i18n.resolveStrings
import com.lumina.reader.ui.theme.ReaderThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ChapterBundle(
    val chapterIndex: Int,
    val title: String,
    val blocks: List<ContentBlock>,
    val images: Map<String, ImageBitmap>,
    val footnotes: Map<String, String> = emptyMap(),
    val wordCount: Int = 0
)

data class ReaderUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val book: BookEntity? = null,
    val spine: List<SpineItem> = emptyList(),
    val toc: List<TocItem> = emptyList(),
    val currentChapterIndex: Int = 0,
    val currentChapterTitle: String = "",
    val blocks: List<ContentBlock> = emptyList(),
    val chapterImages: Map<String, ImageBitmap> = emptyMap(),
    val chapterFootnotes: Map<String, String> = emptyMap(),
    val currentChapterWordCount: Int = 0,
    val previousChapter: ChapterBundle? = null,
    val nextChapter: ChapterBundle? = null,
    val currentParagraphIndex: Int = 0,
    val currentCharOffset: Int = 0,
    val jumpToEndOfChapter: Boolean = false,
    val navigationId: Long = 0,
    val progressPercent: Float = 0f,
    val bookmarks: List<BookmarkEntity> = emptyList(),
    val chapterHighlights: List<HighlightEntity> = emptyList(),
    val allHighlights: List<HighlightEntity> = emptyList(),
    val settings: ReaderSettings = ReaderSettings(),
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchResults: List<InBookSearchResult> = emptyList()
) {
    val canGoPreviousChapter: Boolean get() = currentChapterIndex > 0
    val canGoNextChapter: Boolean get() = spine.isNotEmpty() && currentChapterIndex < spine.lastIndex
    val isCurrentPositionBookmarked: Boolean
        get() = bookmarks.any {
            it.chapterIndex == currentChapterIndex && it.paragraphIndex == currentParagraphIndex
        }
}

class ReaderViewModel(
    private val bookId: String,
    private val repository: BookRepository,
    private val settingsDataStore: SettingsDataStore
) : ViewModel() {

    private val chapterCache = LinkedHashMap<Int, ParsedChapter>()
    private val chapterImageCache = LinkedHashMap<Int, Map<String, ImageBitmap>>()

    private val isLoading = MutableStateFlow(true)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val bookState = MutableStateFlow<BookEntity?>(null)
    private val spineState = MutableStateFlow<List<SpineItem>>(emptyList())
    private val tocState = MutableStateFlow<List<TocItem>>(emptyList())
    private val currentChapterIndex = MutableStateFlow(0)
    private val currentChapterTitle = MutableStateFlow("")
    private val blocksState = MutableStateFlow<List<ContentBlock>>(emptyList())
    private val chapterImagesState = MutableStateFlow<Map<String, ImageBitmap>>(emptyMap())
    private val chapterFootnotesState = MutableStateFlow<Map<String, String>>(emptyMap())
    private val chapterWordCountState = MutableStateFlow(0)
    private val previousChapterState = MutableStateFlow<ChapterBundle?>(null)
    private val nextChapterState = MutableStateFlow<ChapterBundle?>(null)
    private val currentParagraphIndex = MutableStateFlow(0)
    private val currentCharOffset = MutableStateFlow(0)
    private val navigationId = MutableStateFlow(0L)
    private val jumpToEndOfChapter = MutableStateFlow(false)
    private val progressPercent = MutableStateFlow(0f)

    private val searchQueryState = MutableStateFlow("")
    private val isSearchingState = MutableStateFlow(false)
    private val searchResultsState = MutableStateFlow<List<InBookSearchResult>>(emptyList())

    private var chapterJob: Job? = null
    private val navigationErrors = Channel<String>(Channel.CONFLATED)
    val navigationFailures = navigationErrors.receiveAsFlow()
    private var saveProgressJob: Job? = null
    private var preloadNeighborsJob: Job? = null
    private var sessionTickerJob: Job? = null
    private var searchJob: Job? = null

    private data class CoreReaderData(
        val isLoading: Boolean,
        val error: String?,
        val book: BookEntity?,
        val spine: List<SpineItem>,
        val toc: List<TocItem>
    )

    private data class ChapterPositionData(
        val chapterIndex: Int,
        val chapterTitle: String,
        val blocks: List<ContentBlock>,
        val chapterImages: Map<String, ImageBitmap>,
        val chapterFootnotes: Map<String, String>,
        val chapterWordCount: Int,
        val previousChapter: ChapterBundle?,
        val nextChapter: ChapterBundle?,
        val paragraphIndex: Int,
        val charOffset: Int,
        val navigationId: Long,
        val jumpToEnd: Boolean
    )

    private data class SearchUiData(
        val query: String,
        val isSearching: Boolean,
        val results: List<InBookSearchResult>
    )

    private val coreFlow = combine(
        isLoading,
        errorMessage,
        bookState,
        spineState,
        tocState
    ) { loading, err, book, spine, toc ->
        CoreReaderData(loading, err, book, spine, toc)
    }

    private val chapterMediaFlow = combine(
        chapterImagesState,
        chapterFootnotesState,
        chapterWordCountState
    ) { images, footnotes, wordCount -> Triple(images, footnotes, wordCount) }

    private val neighborsFlow = combine(
        previousChapterState,
        nextChapterState
    ) { prev, next -> prev to next }

    private val searchFlow = combine(
        searchQueryState,
        isSearchingState,
        searchResultsState
    ) { q, searching, results ->
        SearchUiData(q, searching, results)
    }

    private val positionFlow = combine(
        currentChapterIndex,
        currentChapterTitle,
        blocksState,
        chapterMediaFlow,
        neighborsFlow,
        currentParagraphIndex,
        currentCharOffset,
        jumpToEndOfChapter,
        navigationId
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        val media = args[3] as Triple<Map<String, ImageBitmap>, Map<String, String>, Int>
        @Suppress("UNCHECKED_CAST")
        val neighbors = args[4] as Pair<ChapterBundle?, ChapterBundle?>
        @Suppress("UNCHECKED_CAST")
        ChapterPositionData(
            chapterIndex = args[0] as Int,
            chapterTitle = args[1] as String,
            blocks = args[2] as List<ContentBlock>,
            chapterImages = media.first,
            chapterFootnotes = media.second,
            chapterWordCount = media.third,
            previousChapter = neighbors.first,
            nextChapter = neighbors.second,
            paragraphIndex = args[5] as Int,
            charOffset = args[6] as Int,
            navigationId = args[8] as Long,
            jumpToEnd = args[7] as Boolean
        )
    }

    val uiState: StateFlow<ReaderUiState> = combine(
        coreFlow,
        positionFlow,
        progressPercent,
        repository.observeBookmarks(bookId),
        repository.observeHighlights(bookId),
        settingsDataStore.settingsFlow,
        searchFlow
    ) { args ->
        val core = args[0] as CoreReaderData
        val pos = args[1] as ChapterPositionData
        val progress = args[2] as Float
        @Suppress("UNCHECKED_CAST")
        val bookmarks = args[3] as List<BookmarkEntity>
        @Suppress("UNCHECKED_CAST")
        val allHighlights = args[4] as List<HighlightEntity>
        val settings = args[5] as ReaderSettings
        val search = args[6] as SearchUiData

        ReaderUiState(
            isLoading = core.isLoading,
            errorMessage = core.error,
            book = core.book,
            spine = core.spine,
            toc = core.toc,
            currentChapterIndex = pos.chapterIndex,
            currentChapterTitle = pos.chapterTitle,
            blocks = pos.blocks,
            chapterImages = pos.chapterImages,
            chapterFootnotes = pos.chapterFootnotes,
            currentChapterWordCount = pos.chapterWordCount,
            previousChapter = pos.previousChapter,
            nextChapter = pos.nextChapter,
            currentParagraphIndex = pos.paragraphIndex,
            currentCharOffset = pos.charOffset,
            navigationId = pos.navigationId,
            jumpToEndOfChapter = pos.jumpToEnd,
            progressPercent = progress,
            bookmarks = bookmarks,
            chapterHighlights = allHighlights.filter { it.chapterIndex == pos.chapterIndex },
            allHighlights = allHighlights,
            settings = settings,
            searchQuery = search.query,
            isSearching = search.isSearching,
            searchResults = search.results
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReaderUiState()
    )

    init {
        loadBook()
    }

    private fun loadBook() {
        viewModelScope.launch {
            isLoading.value = true
            errorMessage.value = null
            try {
                val book = repository.getBook(bookId)
                    ?: throw IllegalStateException(resolveStrings(uiState.value.settings.appLanguage).bookNotFoundError)
                bookState.value = book

                val parsed = repository.loadParsedBook(book)
                require(parsed.spine.isNotEmpty()) { resolveStrings(uiState.value.settings.appLanguage).openBookFailedError }
                spineState.value = parsed.spine
                tocState.value = parsed.toc

                val targetChapter = book.currentChapterIndex.coerceIn(0, (parsed.spine.lastIndex).coerceAtLeast(0))
                val targetParagraph = book.currentParagraphIndex.coerceAtLeast(0)
                val targetCharOffset = book.currentCharOffset.coerceAtLeast(0)
                progressPercent.value = book.progressPercent

                loadChapterInternal(
                    book = book,
                    chapterIndex = targetChapter,
                    initialParagraphIndex = targetParagraph,
                    initialCharOffset = targetCharOffset,
                    jumpToEnd = false
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage.value = e.message ?: resolveStrings(uiState.value.settings.appLanguage).openBookFailedError
            } finally {
                isLoading.value = false
            }
        }
    }

    private suspend fun getOrLoadBundle(book: BookEntity, index: Int): ChapterBundle? {
        val spine = spineState.value
        if (index !in spine.indices) return null
        val spineItem = spine[index]
        val tocTitle = tocState.value.firstOrNull { it.chapterIndex == index }?.title
        val chapter = chapterCache[index] ?: repository.loadChapter(
            book = book,
            spineItem = spineItem,
            fallbackTitle = tocTitle ?: resolveStrings(uiState.value.settings.appLanguage).chapterFallback(index + 1)
        ).also { chapterCache[index] = it }

        val images = chapterImageCache[index] ?: repository.loadChapterImages(
            book = book,
            blocks = chapter.blocks
        ).also { chapterImageCache[index] = it }

        return ChapterBundle(
            chapterIndex = index,
            title = tocTitle ?: chapter.title ?: resolveStrings(uiState.value.settings.appLanguage).chapterFallback(index + 1),
            blocks = chapter.blocks,
            images = images,
            footnotes = chapter.footnotes,
            wordCount = chapter.wordCount
        )
    }

    private suspend fun loadChapterInternal(
        book: BookEntity,
        chapterIndex: Int,
        initialParagraphIndex: Int,
        initialCharOffset: Int = 0,
        jumpToEnd: Boolean
    ) {
        val spine = spineState.value
        if (spine.isEmpty()) return
        val safeIndex = chapterIndex.coerceIn(0, spine.lastIndex)
        val bundle = getOrLoadBundle(book, safeIndex) ?: return

        currentCoroutineContext().ensureActive()
        chapterCache.keys.removeAll { kotlin.math.abs(it - safeIndex) > 1 }
        chapterImageCache.keys.removeAll { kotlin.math.abs(it - safeIndex) > 1 }
        val clampedParagraph = if (jumpToEnd) {
            bundle.blocks.lastOrNull()?.index ?: 0
        } else {
            initialParagraphIndex.coerceIn(0, (bundle.blocks.lastOrNull()?.index ?: 0).coerceAtLeast(0))
        }

        currentChapterIndex.value = safeIndex
        currentChapterTitle.value = bundle.title
        blocksState.value = bundle.blocks
        chapterImagesState.value = bundle.images
        chapterFootnotesState.value = bundle.footnotes
        chapterWordCountState.value = bundle.wordCount
        val safeCharOffset = if (jumpToEnd) 0 else initialCharOffset.coerceAtLeast(0)
        currentParagraphIndex.value = clampedParagraph
        currentCharOffset.value = safeCharOffset
        jumpToEndOfChapter.value = jumpToEnd
        navigationId.value++

        previousChapterState.value = chapterCache[safeIndex - 1]?.let { ch ->
            ChapterBundle(
                chapterIndex = safeIndex - 1,
                title = tocState.value.firstOrNull { it.chapterIndex == safeIndex - 1 }?.title
                    ?: ch.title ?: resolveStrings(uiState.value.settings.appLanguage).chapterFallback(safeIndex),
                blocks = ch.blocks,
                images = chapterImageCache[safeIndex - 1].orEmpty(),
                footnotes = ch.footnotes,
                wordCount = ch.wordCount
            )
        }
        nextChapterState.value = chapterCache[safeIndex + 1]?.let { ch ->
            ChapterBundle(
                chapterIndex = safeIndex + 1,
                title = tocState.value.firstOrNull { it.chapterIndex == safeIndex + 1 }?.title
                    ?: ch.title ?: resolveStrings(uiState.value.settings.appLanguage).chapterFallback(safeIndex + 2),
                blocks = ch.blocks,
                images = chapterImageCache[safeIndex + 1].orEmpty(),
                footnotes = ch.footnotes,
                wordCount = ch.wordCount
            )
        }

        recalculateAndPersistProgress(safeIndex, clampedParagraph, safeCharOffset, jumpToEnd)
        preloadAdjacentChapters(book, safeIndex)
    }

    private fun preloadAdjacentChapters(book: BookEntity, centerIndex: Int) {
        preloadNeighborsJob?.cancel()
        preloadNeighborsJob = viewModelScope.launch {
            suspend fun neighbor(index: Int) = try {
                getOrLoadBundle(book, index)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            val next = neighbor(centerIndex + 1)
            if (currentChapterIndex.value == centerIndex) {
                nextChapterState.value = next
            }
            val prev = neighbor(centerIndex - 1)
            if (currentChapterIndex.value == centerIndex) {
                previousChapterState.value = prev
            }
        }
    }

    fun consumeJumpToEnd() {
        jumpToEndOfChapter.value = false
    }

    fun onReadingPositionChanged(paragraphIndex: Int, charOffset: Int, atEnd: Boolean) {
        val blocks = blocksState.value
        if (blocks.isEmpty()) return
        val clampedParagraph = paragraphIndex.coerceIn(0, blocks.last().index)
        val clampedChar = charOffset.coerceAtLeast(0)
        currentParagraphIndex.value = clampedParagraph
        currentCharOffset.value = clampedChar
        recalculateAndPersistProgress(currentChapterIndex.value, clampedParagraph, clampedChar, atEnd)
    }

    fun goToChapter(chapterIndex: Int, paragraphIndex: Int = 0, jumpToEnd: Boolean = false) {
        val book = bookState.value ?: return
        chapterJob?.cancel()
        chapterJob = viewModelScope.launch {
            try {
                loadChapterInternal(book, chapterIndex, paragraphIndex, jumpToEnd = jumpToEnd)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                navigationErrors.trySend(resolveStrings(uiState.value.settings.appLanguage).openBookFailedError)
            }
        }
    }

    fun goToNextChapter() {
        val next = currentChapterIndex.value + 1
        if (next < spineState.value.size) {
            goToChapter(chapterIndex = next, paragraphIndex = 0, jumpToEnd = false)
        }
    }

    fun goToPreviousChapter(jumpToEnd: Boolean = true) {
        val prev = currentChapterIndex.value - 1
        if (prev >= 0) {
            goToChapter(chapterIndex = prev, paragraphIndex = 0, jumpToEnd = jumpToEnd)
        }
    }

    // Fase 3: In-Book Search lintas bab
    fun onSearchQueryChange(newQuery: String) {
        searchQueryState.value = newQuery
        searchJob?.cancel()
        val trimmed = newQuery.trim()
        if (trimmed.length < 2) {
            isSearchingState.value = false
            searchResultsState.value = emptyList()
            return
        }
        searchJob = viewModelScope.launch {
            delay(280)
            executeSearchInternal(trimmed)
        }
    }

    fun runSearchNow() {
        val trimmed = searchQueryState.value.trim()
        if (trimmed.length < 2) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            executeSearchInternal(trimmed)
        }
    }

    private suspend fun executeSearchInternal(query: String) {
        val book = bookState.value ?: return
        val spine = spineState.value
        val toc = tocState.value
        if (spine.isEmpty()) return

        isSearchingState.value = true
        val cached = chapterCache.toMap()
        val hits = withContext(Dispatchers.IO) {
            val found = mutableListOf<InBookSearchResult>()
            val lowerQuery = query.lowercase()
            val maxResults = 80

            for (chIdx in spine.indices) {
                if (found.size >= maxResults) break
                val tocTitle = toc.firstOrNull { it.chapterIndex == chIdx }?.title
                ensureActive()
                val chapter = cached[chIdx] ?: try {
                    repository.loadChapter(
                        book = book,
                        spineItem = spine[chIdx],
                        fallbackTitle = tocTitle ?: "Bab ${chIdx + 1}"
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    continue
                }

                val chTitle = tocTitle ?: chapter.title ?: "Bab ${chIdx + 1}"
                for (block in chapter.blocks) {
                    if (found.size >= maxResults) break
                    val rawText = when (block) {
                        is ContentBlock.Heading -> block.text.text
                        is ContentBlock.Paragraph -> block.text.text
                        is ContentBlock.Quote -> block.text.text
                        is ContentBlock.ListItem -> block.text.text
                        is ContentBlock.Image, is ContentBlock.Divider -> continue
                    }
                    val matchIdx = rawText.lowercase().indexOf(lowerQuery)
                    if (matchIdx >= 0) {
                        val snippetStart = (matchIdx - 40).coerceAtLeast(0)
                        val snippetEnd = (matchIdx + query.length + 70).coerceAtMost(rawText.length)
                        val prefix = if (snippetStart > 0) "…" else ""
                        val suffix = if (snippetEnd < rawText.length) "…" else ""
                        val snippet = prefix + rawText.substring(snippetStart, snippetEnd) + suffix
                        val adjustedStart = prefix.length + (matchIdx - snippetStart)
                        val adjustedEnd = adjustedStart + query.length
                        found.add(
                            InBookSearchResult(
                                chapterIndex = chIdx,
                                chapterTitle = chTitle,
                                paragraphIndex = block.index,
                                snippet = snippet,
                                matchStart = adjustedStart,
                                matchEnd = adjustedEnd
                            )
                        )
                    }
                }
            }
            found
        }
        searchResultsState.value = hits
        isSearchingState.value = false
    }

    private fun recalculateAndPersistProgress(
        chapterIndex: Int,
        paragraphIndex: Int,
        charOffset: Int,
        atEnd: Boolean
    ) {
        val totalChapters = spineState.value.size.coerceAtLeast(1)
        val blocks = blocksState.value
        val withinChapter = chapterFraction(
            paragraphIndex, blocks.size, charOffset, blocks.getOrNull(paragraphIndex).textLength(), atEnd
        )
        val percent = (((chapterIndex + withinChapter) / totalChapters.toFloat()) * 100f)
            .coerceIn(0f, 100f)
        progressPercent.value = percent

        saveProgressJob?.cancel()
        saveProgressJob = viewModelScope.launch {
            delay(120)
            repository.updateProgress(
                bookId = bookId,
                chapterIndex = chapterIndex,
                paragraphIndex = paragraphIndex,
                charOffset = charOffset,
                progressPercent = percent
            )
        }
    }

    fun flushProgressImmediately() {
        saveProgressJob?.cancel()
        if (isLoading.value || errorMessage.value != null || bookState.value == null || spineState.value.isEmpty()) return
        repository.flushProgressPersistent(
            bookId = bookId,
            chapterIndex = currentChapterIndex.value,
            paragraphIndex = currentParagraphIndex.value,
            charOffset = currentCharOffset.value,
            progressPercent = progressPercent.value
        )
    }

    fun toggleBookmarkAtCurrentPosition() {
        val currentState = uiState.value
        val existing = currentState.bookmarks.firstOrNull {
            it.chapterIndex == currentState.currentChapterIndex &&
                it.paragraphIndex == currentState.currentParagraphIndex
        }
        viewModelScope.launch {
            if (existing != null) {
                repository.deleteBookmark(existing)
            } else {
                val excerpt = currentState.blocks
                    .firstOrNull { it.index == currentState.currentParagraphIndex }
                    ?.let { block ->
                        when (block) {
                            is ContentBlock.Heading -> block.text.text
                            is ContentBlock.Paragraph -> block.text.text
                            is ContentBlock.Quote -> block.text.text
                            is ContentBlock.ListItem -> "${block.marker} ${block.text.text}"
                            is ContentBlock.Image -> block.altText ?: "Gambar"
                            is ContentBlock.Divider -> ""
                        }
                    }
                    .orEmpty()
                    .take(120)
                repository.addBookmark(
                    BookmarkEntity(
                        bookId = bookId,
                        chapterIndex = currentState.currentChapterIndex,
                        paragraphIndex = currentState.currentParagraphIndex,
                        chapterTitle = currentState.currentChapterTitle.ifBlank {
                            "Bab ${currentState.currentChapterIndex + 1}"
                        },
                        excerpt = excerpt,
                        createdAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun deleteBookmark(bookmark: BookmarkEntity) {
        viewModelScope.launch { repository.deleteBookmark(bookmark) }
    }

    fun addHighlightRange(
        paragraphIndex: Int,
        startOffset: Int,
        endOffset: Int,
        selectedText: String,
        color: HighlightColor,
        note: String? = null
    ) {
        if (selectedText.isBlank() || endOffset <= startOffset) return
        viewModelScope.launch {
            repository.addHighlight(
                HighlightEntity(
                    bookId = bookId,
                    chapterIndex = currentChapterIndex.value,
                    paragraphIndex = paragraphIndex,
                    startOffset = startOffset,
                    endOffset = endOffset,
                    selectedText = selectedText.take(240),
                    colorName = color.name,
                    createdAt = System.currentTimeMillis(),
                    note = note
                )
            )
        }
    }

    fun addHighlightsBatch(
        ranges: List<ParagraphHighlightRange>,
        color: HighlightColor,
        note: String? = null
    ) {
        if (ranges.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val chIdx = currentChapterIndex.value
            ranges.forEachIndexed { idx, r ->
                if (r.text.isNotBlank() && r.endOffset > r.startOffset) {
                    repository.addHighlight(
                        HighlightEntity(
                            bookId = bookId,
                            chapterIndex = chIdx,
                            paragraphIndex = r.paragraphIndex,
                            startOffset = r.startOffset,
                            endOffset = r.endOffset,
                            selectedText = r.text.take(240),
                            colorName = color.name,
                            createdAt = now + idx,
                            note = if (idx == 0) note else null
                        )
                    )
                }
            }
        }
    }

    fun updateHighlightNote(highlightId: Long, note: String?) {
        viewModelScope.launch {
            repository.updateHighlightNote(highlightId, note)
        }
    }

    fun updateHighlightColor(highlightId: Long, color: HighlightColor) {
        viewModelScope.launch {
            repository.updateHighlightColor(highlightId, color.name)
        }
    }

    fun deleteHighlight(highlight: HighlightEntity) {
        viewModelScope.launch { repository.deleteHighlight(highlight) }
    }

    fun updateAppLanguage(language: AppLanguage) {
        viewModelScope.launch { settingsDataStore.updateAppLanguage(language) }
    }

    fun updateThemeMode(mode: ReaderThemeMode) {
        viewModelScope.launch { settingsDataStore.updateThemeMode(mode) }
    }

    fun updateFontFamily(fontFamily: ReaderFontFamily) {
        viewModelScope.launch { settingsDataStore.updateFontFamily(fontFamily) }
    }

    fun updateFontSize(sizeSp: Float) {
        viewModelScope.launch { settingsDataStore.updateFontSize(sizeSp) }
    }

    fun updateLineHeight(multiplier: Float) {
        viewModelScope.launch { settingsDataStore.updateLineHeight(multiplier) }
    }

    fun updateHorizontalMargin(marginDp: Float) {
        viewModelScope.launch { settingsDataStore.updateHorizontalMargin(marginDp) }
    }

    fun updateReadingMode(mode: ReadingMode) {
        viewModelScope.launch { settingsDataStore.updateReadingMode(mode) }
    }

    fun updateTextAlignJustify(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.updateTextAlignJustify(enabled) }
    }

    fun updateParagraphIndent(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.updateParagraphIndent(enabled) }
    }

    fun updateDropCapEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.updateDropCapEnabled(enabled) }
    }

    fun updateCustomFontPath(path: String?) {
        viewModelScope.launch { settingsDataStore.updateCustomFontPath(path) }
    }

    fun updateWarmthTint(tint: Float) {
        viewModelScope.launch { settingsDataStore.updateWarmthTint(tint) }
    }

    fun updateKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.updateKeepScreenOn(enabled) }
    }

    fun updateShowBottomProgressBar(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.updateShowBottomProgressBar(enabled) }
    }

    fun updateTwoColumnLandscape(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.updateTwoColumnLandscape(enabled) }
    }

    fun updateImmersiveFullscreen(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.updateImmersiveFullscreen(enabled) }
    }

    fun updateVolumeKeyPaging(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.updateVolumeKeyPaging(enabled) }
    }

    fun updateHapticFeedbackEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.updateHapticFeedbackEnabled(enabled) }
    }

    fun updateBrightnessGestureEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.updateBrightnessGestureEnabled(enabled) }
    }

    fun setReadingActive(active: Boolean) {
        sessionTickerJob?.cancel()
        if (!active) return
        sessionTickerJob = viewModelScope.launch {
            while (true) {
                delay(15_000)
                if (!isLoading.value && errorMessage.value == null) {
                    repository.recordReadingDuration(bookId, 15L)
                }
            }
        }
    }

    override fun onCleared() {
        flushProgressImmediately()
        preloadNeighborsJob?.cancel()
        sessionTickerJob?.cancel()
        searchJob?.cancel()
        super.onCleared()
    }

    companion object {
        fun factory(
            bookId: String,
            repository: BookRepository,
            settingsDataStore: SettingsDataStore
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ReaderViewModel(bookId, repository, settingsDataStore) as T
            }
        }
    }
}

internal fun ContentBlock?.textLength() = when (this) {
    is ContentBlock.Heading -> text.length
    is ContentBlock.Paragraph -> text.length
    is ContentBlock.ListItem -> text.length
    is ContentBlock.Quote -> text.length
    else -> 0
}

internal fun chapterFraction(index: Int, count: Int, offset: Int, length: Int, atEnd: Boolean): Float {
    if (atEnd) return 1f
    val fraction = (offset.toFloat() / length.coerceAtLeast(1)).coerceIn(0f, 1f)
    return ((index + fraction) / count.coerceAtLeast(1)).coerceIn(0f, 1f)
}
