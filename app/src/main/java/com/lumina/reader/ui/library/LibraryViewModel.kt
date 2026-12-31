package com.lumina.reader.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lumina.reader.data.local.entity.BookEntity
import com.lumina.reader.data.local.entity.BookShelfCrossRef
import com.lumina.reader.data.local.entity.ShelfEntity
import com.lumina.reader.data.preferences.AppLanguage
import com.lumina.reader.data.preferences.LibrarySortOrder
import com.lumina.reader.data.preferences.ReaderSettings
import com.lumina.reader.data.preferences.SettingsDataStore
import com.lumina.reader.data.repository.BookRepository
import com.lumina.reader.ui.stats.ReadingStatsCalculator
import com.lumina.reader.ui.stats.ReadingStatsSummary
import com.lumina.reader.ui.i18n.resolveStrings
import com.lumina.reader.ui.theme.ReaderThemeMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryFilter(val label: String) {
    ALL("Semua"),
    READING("Sedang Dibaca"),
    FINISHED("Selesai")
}

data class LibraryUiState(
    val books: List<BookEntity> = emptyList(),
    val filteredBooks: List<BookEntity> = emptyList(),
    val shelves: List<ShelfEntity> = emptyList(),
    val bookShelfMap: Map<String, Set<Long>> = emptyMap(),
    val selectedShelfId: Long? = null,
    val searchQuery: String = "",
    val selectedFilter: LibraryFilter = LibraryFilter.ALL,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val sortOrder: LibrarySortOrder = LibrarySortOrder.LAST_READ,
    val themeMode: ReaderThemeMode = ReaderThemeMode.LIGHT,
    val isImporting: Boolean = false,
    val isScanning: Boolean = false,
    val bookPendingDelete: BookEntity? = null,
    val statusMessage: String? = null,
    val stats: ReadingStatsSummary = ReadingStatsSummary()
)

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(
    private val repository: BookRepository,
    private val settingsDataStore: SettingsDataStore
) : ViewModel() {

    private val isImporting = MutableStateFlow(false)
    private val isScanning = MutableStateFlow(false)
    private val bookPendingDelete = MutableStateFlow<BookEntity?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val searchQueryState = MutableStateFlow("")
    private val selectedFilterState = MutableStateFlow(LibraryFilter.ALL)
    private val selectedShelfIdState = MutableStateFlow<Long?>(null)

    private val sortOrderFlow = settingsDataStore.settingsFlow
        .map { it.librarySortOrder }
        .distinctUntilChanged()

    private val booksFlow = sortOrderFlow.flatMapLatest { order ->
        repository.observeBooks(order)
    }

    private val filterFlow = combine(
        searchQueryState,
        selectedFilterState,
        selectedShelfIdState
    ) { query, filter, shelfId -> Triple(query, filter, shelfId) }

    private val shelvesFlow = combine(
        repository.observeShelves(),
        repository.observeBookShelfCrossRefs()
    ) { shelves, refs -> shelves to refs }

    private val statsFlow = combine(
        repository.observeTotalReadingSeconds(),
        repository.observeActiveReadingDays()
    ) { totalSeconds, activeDays ->
        ReadingStatsSummary(
            totalReadingSeconds = totalSeconds,
            currentStreakDays = ReadingStatsCalculator.calculateStreakDays(activeDays)
        )
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        booksFlow,
        settingsDataStore.settingsFlow,
        isImporting,
        isScanning,
        bookPendingDelete,
        statusMessage,
        statsFlow,
        filterFlow,
        shelvesFlow
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        val books = args[0] as List<BookEntity>
        val settings = args[1] as ReaderSettings
        val importing = args[2] as Boolean
        val scanning = args[3] as Boolean
        val pendingDelete = args[4] as BookEntity?
        val message = args[5] as String?
        val stats = args[6] as ReadingStatsSummary
        @Suppress("UNCHECKED_CAST")
        val filterTriple = args[7] as Triple<String, LibraryFilter, Long?>
        val (query, filter, selectedShelfId) = filterTriple
        @Suppress("UNCHECKED_CAST")
        val shelfPair = args[8] as Pair<List<ShelfEntity>, List<BookShelfCrossRef>>
        val (shelves, crossRefs) = shelfPair

        val bookShelfMap = crossRefs
            .groupBy { it.bookId }
            .mapValues { (_, list) -> list.map { it.shelfId }.toSet() }

        val activeShelfId = selectedShelfId?.takeIf { sid -> shelves.any { it.id == sid } }
        val normalizedQuery = query.trim().lowercase()
        val filtered = books.filter { book ->
            val matchesQuery = normalizedQuery.isEmpty() ||
                book.title.lowercase().contains(normalizedQuery) ||
                book.author.lowercase().contains(normalizedQuery) ||
                (book.seriesName?.lowercase()?.contains(normalizedQuery) == true)
            val matchesFilter = when (filter) {
                LibraryFilter.ALL -> true
                LibraryFilter.READING -> book.progressPercent >= 0.5f && book.progressPercent < 99.5f
                LibraryFilter.FINISHED -> book.progressPercent >= 99.5f
            }
            val matchesShelf = activeShelfId == null ||
                (bookShelfMap[book.id]?.contains(activeShelfId) == true)
            matchesQuery && matchesFilter && matchesShelf
        }

        LibraryUiState(
            books = books,
            filteredBooks = filtered,
            shelves = shelves,
            bookShelfMap = bookShelfMap,
            selectedShelfId = activeShelfId,
            searchQuery = query,
            selectedFilter = filter,
            appLanguage = settings.appLanguage,
            sortOrder = settings.librarySortOrder,
            themeMode = settings.themeMode,
            isImporting = importing,
            isScanning = scanning,
            bookPendingDelete = pendingDelete,
            statusMessage = message,
            stats = stats
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState()
    )

    fun onSearchQueryChange(query: String) {
        searchQueryState.value = query
    }

    fun onFilterChange(filter: LibraryFilter) {
        selectedFilterState.value = filter
    }

    fun onShelfSelect(shelfId: Long?) {
        selectedShelfIdState.value = if (selectedShelfIdState.value == shelfId) null else shelfId
    }

    fun resetFilters() {
        searchQueryState.value = ""
        selectedFilterState.value = LibraryFilter.ALL
        selectedShelfIdState.value = null
    }

    fun createShelf(name: String, assignBookId: String? = null) {
        viewModelScope.launch {
            val newId = repository.createShelf(name)
            if (newId != null && assignBookId != null) {
                repository.setBookInShelf(assignBookId, newId, included = true)
            }
        }
    }

    fun deleteShelf(shelf: ShelfEntity) {
        viewModelScope.launch {
            if (selectedShelfIdState.value == shelf.id) {
                selectedShelfIdState.value = null
            }
            repository.deleteShelf(shelf)
            statusMessage.value = resolveStrings(uiState.value.appLanguage).shelfDeletedMsg(shelf.name)
        }
    }

    fun setBookInShelf(bookId: String, shelfId: Long, included: Boolean) {
        viewModelScope.launch {
            repository.setBookInShelf(bookId, shelfId, included)
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val s = resolveStrings(uiState.value.appLanguage)
            repository.exportBackupToUri(uri)
                .onSuccess { bookCount ->
                    statusMessage.value = s.backupSavedMsg(bookCount)
                }
                .onFailure { err ->
                    statusMessage.value = err.message ?: s.backupSaveFailedMsg
                }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            val s = resolveStrings(uiState.value.appLanguage)
            repository.importBackupFromUri(uri)
                .onSuccess { summary ->
                    statusMessage.value = s.backupRestoredMsg(
                        summary.progressRestored,
                        summary.highlightsRestored,
                        summary.bookmarksRestored,
                        summary.shelvesRestored
                    )
                }
                .onFailure { err ->
                    statusMessage.value = err.message ?: s.backupRestoreFailedMsg
                }
        }
    }

    fun scanDeviceEpubs(showFeedbackIfNone: Boolean = false) {
        if (isScanning.value) return
        viewModelScope.launch {
            isScanning.value = true
            try {
                val s = resolveStrings(uiState.value.appLanguage)
                val added = repository.scanAndImportDeviceEpubs()
                if (added > 0) {
                    statusMessage.value = s.newEpubsDetectedMsg(added)
                } else if (showFeedbackIfNone) {
                    statusMessage.value = s.allEpubsRegisteredMsg
                }
            } catch (e: Exception) {
                statusMessage.value = e.message ?: resolveStrings(uiState.value.appLanguage).scanFailedMsg
            } finally {
                isScanning.value = false
            }
        }
    }

    fun importEpub(uri: Uri) {
        if (isImporting.value) return
        viewModelScope.launch {
            isImporting.value = true
            statusMessage.value = null
            repository.importEpub(uri).onFailure { err ->
                statusMessage.value = err.message ?: resolveStrings(uiState.value.appLanguage).importFailedMsg
            }
            isImporting.value = false
        }
    }

    fun updateSortOrder(order: LibrarySortOrder) {
        viewModelScope.launch {
            settingsDataStore.updateLibrarySortOrder(order)
        }
    }

    fun updateAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            settingsDataStore.updateAppLanguage(language)
        }
    }

    fun cycleThemeMode() {
        viewModelScope.launch {
            val modes = ReaderThemeMode.entries
            val next = modes[(uiState.value.themeMode.ordinal + 1) % modes.size]
            settingsDataStore.updateThemeMode(next)
        }
    }

    fun requestDeleteBook(book: BookEntity) {
        bookPendingDelete.value = book
    }

    fun dismissDeleteDialog() {
        bookPendingDelete.value = null
    }

    fun confirmDeleteBook() {
        val target = bookPendingDelete.value ?: return
        bookPendingDelete.value = null
        viewModelScope.launch {
            repository.deleteBook(target)
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    companion object {
        fun factory(
            repository: BookRepository,
            settingsDataStore: SettingsDataStore
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return LibraryViewModel(repository, settingsDataStore) as T
            }
        }
    }
}
