package com.lumina.reader.ui.i18n

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.lumina.reader.data.preferences.AppLanguage
import com.lumina.reader.data.preferences.LibrarySortOrder
import com.lumina.reader.data.preferences.ReadingMode
import com.lumina.reader.ui.library.LibraryFilter
import com.lumina.reader.ui.theme.HighlightColor
import com.lumina.reader.ui.theme.ReaderThemeMode
import java.util.Locale

@Immutable
data class LuminaStrings(
    val languageTag: String,

    // Enum display labels
    val themeLight: String,
    val themeSepia: String,
    val themeDark: String,
    val themeAmoled: String,
    val modePaged: String,
    val modeScroll: String,
    val sortLastRead: String,
    val sortTitle: String,
    val sortNewest: String,
    val filterAll: String,
    val filterReading: String,
    val filterFinished: String,
    val colorAmber: String,
    val colorSage: String,
    val colorSky: String,
    val colorRose: String,

    // Bahasa / Language
    val languageLabel: String,
    val languageSystem: String,
    val chooseLanguageTitle: String,

    // Library TopBar & Menu
    val searchBooksCd: String,
    val rescanEpubsCd: String,
    val readingStatsCd: String,
    val switchThemeCd: (String) -> String,
    val sortAndMoreCd: String,
    val backupDataMenu: String,
    val restoreBackupMenu: String,
    val languageMenu: String,

    // Library FAB, Search, Filters, Shelves
    val importingLabel: String,
    val importEpubLabel: String,
    val searchLibraryPlaceholder: String,
    val clearCd: String,
    val createShelfCd: String,
    val shelfChipAddLabel: String,
    val noMatchingBooksTitle: String,
    val noMatchingBooksSubtitle: String,
    val showAllButton: String,

    // Library Dialogs
    val createShelfTitle: String,
    val createShelfPlaceholder: String,
    val createButton: String,
    val cancelButton: String,
    val deleteShelfTitle: (String) -> String,
    val deleteShelfMessage: String,
    val deleteButton: String,
    val manageShelvesTitle: String,
    val noShelvesYet: String,
    val newShelfPlaceholder: String,
    val addButton: String,
    val doneButton: String,
    val deleteBookTitle: String,
    val deleteBookMessage: (String) -> String,

    // Library Banners, Cards, Empty State
    val autoDetectTitle: String,
    val autoDetectSubtitle: String,
    val enableButton: String,
    val bookOptionsCd: String,
    val manageShelvesMenu: String,
    val removeFromLibraryMenu: String,
    val emptyLibraryTitle: String,
    val emptyLibraryWithPerm: String,
    val emptyLibraryNoPerm: String,
    val enableAutoDetectButton: String,

    // Library ViewModel Status Messages
    val shelfDeletedMsg: (String) -> String,
    val backupSavedMsg: (Int) -> String,
    val backupSaveFailedMsg: String,
    val backupRestoredMsg: (progress: Int, highlights: Int, bookmarks: Int, shelves: Int) -> String,
    val backupRestoreFailedMsg: String,
    val newEpubsDetectedMsg: (Int) -> String,
    val allEpubsRegisteredMsg: String,
    val scanFailedMsg: String,
    val importFailedMsg: String,

    // Reading Stats Sheet
    val readingStatsTitle: String,
    val totalReadingTimeLabel: String,
    val dailyStreakLabel: String,
    val daysCount: (Int) -> String,
    val estimatedTimeLeftHeading: String,
    val percentFinished: (Int) -> String,

    // Time Formatters
    val endOfChapter: String,
    val finishedLabel: String,
    val hourShort: String,
    val minuteShort: String,
    val chapterRemainingSuffix: String,
    val remainingSuffix: String,

    // Reader Screen & Overlay
    val backCd: String,
    val searchInBookCd: String,
    val bookmarkCd: String,
    val tocAndNotesCd: String,
    val displaySettingsCd: String,
    val brightnessCd: String,
    val textCopiedToast: String,
    val highlightsExportedToast: (Int) -> String,
    val exportMarkdownFailedToast: String,
    val fontActiveToast: (String) -> String,
    val fontImportFailedToast: String,
    val chapterShort: (Int, Int) -> String,
    val pageShortSingle: (Int, Int) -> String,
    val pageShortSpread: (Int, Int, Int) -> String,
    val bookTotalPrefix: (String) -> String,
    val chapterFallback: (Int) -> String,
    val bookNotFoundError: String,
    val openBookFailedError: String,
    val previousChapterButton: String,
    val nextChapterButton: String,
    val markdownDefaultSuffix: String,

    // Reader Settings Sheet
    val readerDisplayTitle: String,
    val readingModeSection: String,
    val themeSection: String,
    val warmthTintLabel: String,
    val offLabel: String,
    val fontFamilySection: String,
    val deleteFontCd: (String) -> String,
    val importFontLabel: String,
    val textAlignSection: String,
    val alignLeftLabel: String,
    val alignJustifyLabel: String,
    val paragraphStyleSection: String,
    val paragraphSpacedLabel: String,
    val paragraphIndentLabel: String,
    val dropCapTitle: String,
    val dropCapSubtitle: String,
    val fontSizeLabel: String,
    val lineHeightLabel: String,
    val marginLabel: String,
    val controlsSection: String,
    val immersiveTitle: String,
    val immersiveSubtitle: String,
    val keepScreenOnTitle: String,
    val keepScreenOnSubtitle: String,
    val bottomProgressTitle: String,
    val bottomProgressSubtitle: String,
    val twoColumnTitle: String,
    val twoColumnSubtitle: String,
    val volumeKeyTitle: String,
    val volumeKeySubtitle: String,
    val hapticTitle: String,
    val hapticSubtitle: String,
    val brightnessGestureTitle: String,
    val brightnessGestureSubtitle: String,

    // TOC & Notes Sheet
    val tocTabLabel: String,
    val bookmarksTabLabel: (Int) -> String,
    val highlightsTabLabel: (Int) -> String,
    val emptyTocPlaceholder: String,
    val emptyBookmarksPlaceholder: String,
    val emptyHighlightsPlaceholder: String,
    val deleteBookmarkCd: String,
    val deleteHighlightCd: String,
    val exportMarkdownButton: String,
    val chapterParagraphMeta: (Int, Int) -> String,

    // In-Book Search Sheet
    val searchInBookTitle: String,
    val searchInBookPlaceholder: String,
    val searchCd: String,
    val searchMinCharsHint: String,
    val searchNoResults: (String) -> String,
    val searchMatchesFound: (Int) -> String,
    val chapterParagraphSearchMeta: (String, Int) -> String,

    // Footnote, Image Zoom, Highlight Edit, Text Selection
    val footnoteTitle: String,
    val closeFootnoteCd: String,
    val closeImagePreviewCd: String,
    val editHighlightTitle: String,
    val copyQuoteCd: String,
    val deleteHighlightDialogCd: String,
    val activeColorCd: String,
    val addNotePlaceholder: String,
    val closeButton: String,
    val saveButton: String,
    val copyTextCd: String,
    val personalNoteCd: String,
    val writeNoteHint: String,
    val saveNoteButton: String,

    // Markdown Export
    val mdAuthorLabel: String,
    val mdSeriesLabel: String,
    val mdExportedLabel: String,
    val mdTotalHighlightsLabel: String,
    val mdNoteLabel: String,
    val mdOpenOutputError: String
) {
    fun themeName(mode: ReaderThemeMode): String = when (mode) {
        ReaderThemeMode.LIGHT -> themeLight
        ReaderThemeMode.SEPIA -> themeSepia
        ReaderThemeMode.DARK -> themeDark
        ReaderThemeMode.AMOLED -> themeAmoled
    }

    fun readingModeName(mode: ReadingMode): String = when (mode) {
        ReadingMode.PAGE_CURL -> modePaged
        ReadingMode.VERTICAL_SCROLL -> modeScroll
    }

    fun sortOrderName(order: LibrarySortOrder): String = when (order) {
        LibrarySortOrder.LAST_READ -> sortLastRead
        LibrarySortOrder.TITLE -> sortTitle
        LibrarySortOrder.NEWEST -> sortNewest
    }

    fun libraryFilterName(filter: LibraryFilter): String = when (filter) {
        LibraryFilter.ALL -> filterAll
        LibraryFilter.READING -> filterReading
        LibraryFilter.FINISHED -> filterFinished
    }

    fun highlightColorName(color: HighlightColor): String = when (color) {
        HighlightColor.AMBER -> colorAmber
        HighlightColor.SAGE -> colorSage
        HighlightColor.SKY -> colorSky
        HighlightColor.ROSE -> colorRose
    }

    fun languageOptionName(lang: AppLanguage): String = when (lang) {
        AppLanguage.SYSTEM -> languageSystem
        AppLanguage.INDONESIAN -> "Bahasa Indonesia"
        AppLanguage.ENGLISH -> "English"
        AppLanguage.SPANISH -> "Español"
        AppLanguage.JAPANESE -> "日本語"
        AppLanguage.KOREAN -> "한국어"
        AppLanguage.CHINESE_SIMPLIFIED -> "中文 (简体)"
        AppLanguage.FRENCH -> "Français"
        AppLanguage.GERMAN -> "Deutsch"
        AppLanguage.PORTUGUESE -> "Português"
        AppLanguage.MALAY -> "Bahasa Melayu"
    }

    fun formatDuration(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        return when {
            hours > 0L && minutes > 0L -> "${hours}$hourShort ${minutes}$minuteShort"
            hours > 0L -> "${hours}$hourShort"
            minutes > 0L -> "${minutes}$minuteShort"
            safe > 0L -> "< 1$minuteShort"
            else -> "0$minuteShort"
        }
    }

    fun formatRemainingMinutes(minutes: Int): String {
        if (minutes <= 0) return finishedLabel
        val hours = minutes / 60
        val mins = minutes % 60
        return when {
            hours > 0 && mins > 0 -> "~${hours}$hourShort ${mins}$minuteShort $remainingSuffix"
            hours > 0 -> "~${hours}$hourShort $remainingSuffix"
            else -> "~${mins}$minuteShort $remainingSuffix"
        }
    }

    fun formatChapterRemainingShort(minutes: Int): String {
        if (minutes <= 0) return endOfChapter
        val hours = minutes / 60
        val mins = minutes % 60
        return when {
            hours > 0 && mins > 0 -> "~${hours}$hourShort ${mins}$minuteShort $chapterRemainingSuffix"
            hours > 0 -> "~${hours}$hourShort $chapterRemainingSuffix"
            else -> "~${mins}$minuteShort $chapterRemainingSuffix"
        }
    }
}

val IndonesianStrings = LuminaStrings(
    languageTag = "id",
    themeLight = "Terang",
    themeSepia = "Sepia",
    themeDark = "Gelap",
    themeAmoled = "AMOLED",
    modePaged = "Halaman",
    modeScroll = "Gulir",
    sortLastRead = "Terakhir dibaca",
    sortTitle = "Judul",
    sortNewest = "Terbaru",
    filterAll = "Semua",
    filterReading = "Sedang Dibaca",
    filterFinished = "Selesai",
    colorAmber = "Kuning",
    colorSage = "Hijau",
    colorSky = "Biru",
    colorRose = "Mawar",

    languageLabel = "Bahasa",
    languageSystem = "Sistem",
    chooseLanguageTitle = "Pilih Bahasa",

    searchBooksCd = "Cari buku",
    rescanEpubsCd = "Pindai ulang EPUB",
    readingStatsCd = "Statistik baca",
    switchThemeCd = { theme -> "Ganti tema ($theme)" },
    sortAndMoreCd = "Urutkan & lainnya",
    backupDataMenu = "Backup Data (.json)",
    restoreBackupMenu = "Pulihkan Backup (.json)",
    languageMenu = "Bahasa",

    importingLabel = "Mengimpor...",
    importEpubLabel = "Import EPUB",
    searchLibraryPlaceholder = "Cari judul, penulis, atau seri...",
    clearCd = "Bersihkan",
    createShelfCd = "Buat rak baru",
    shelfChipAddLabel = "Rak",
    noMatchingBooksTitle = "Tidak ada buku yang cocok",
    noMatchingBooksSubtitle = "Ubah kata kunci pencarian, status baca, atau rak yang dipilih.",
    showAllButton = "Tampilkan Semua",

    createShelfTitle = "Buat Rak Baru",
    createShelfPlaceholder = "Misal: Fiksi, Favorit, Riset",
    createButton = "Buat",
    cancelButton = "Batal",
    deleteShelfTitle = { name -> "Hapus rak \"$name\"?" },
    deleteShelfMessage = "Buku di dalam rak ini tidak akan dihapus dari perpustakaan.",
    deleteButton = "Hapus",
    manageShelvesTitle = "Atur Rak",
    noShelvesYet = "Belum ada rak. Buat rak baru di bawah ini.",
    newShelfPlaceholder = "Rak baru...",
    addButton = "Tambah",
    doneButton = "Selesai",
    deleteBookTitle = "Hapus buku?",
    deleteBookMessage = { title -> "\"$title\" beserta bookmark dan highlight-nya akan dihapus dari Lumina. File asli di penyimpanan perangkat tidak terpengaruh." },

    autoDetectTitle = "Deteksi EPUB otomatis",
    autoDetectSubtitle = "Izinkan akses folder agar semua EPUB muncul otomatis tanpa import.",
    enableButton = "Aktifkan",
    bookOptionsCd = "Opsi buku",
    manageShelvesMenu = "Atur rak",
    removeFromLibraryMenu = "Hapus dari perpustakaan",
    emptyLibraryTitle = "Belum ada buku EPUB",
    emptyLibraryWithPerm = "Simpan file .epub di folder mana pun lalu ketuk muat ulang, atau import manual lewat tombol di bawah.",
    emptyLibraryNoPerm = "Aktifkan deteksi otomatis untuk memindai seluruh folder perangkat, atau import manual lewat tombol di bawah.",
    enableAutoDetectButton = "Aktifkan Deteksi Otomatis",

    shelfDeletedMsg = { name -> "Rak \"$name\" dihapus." },
    backupSavedMsg = { count -> "Backup berhasil disimpan ($count buku)." },
    backupSaveFailedMsg = "Gagal menyimpan backup JSON.",
    backupRestoredMsg = { p, h, b, s -> "Dipulihkan: $p progres, $h sorotan, $b bookmark, $s rak." },
    backupRestoreFailedMsg = "Gagal memulihkan backup JSON.",
    newEpubsDetectedMsg = { count -> "$count buku EPUB baru terdeteksi." },
    allEpubsRegisteredMsg = "Semua file EPUB di perangkat sudah terdaftar.",
    scanFailedMsg = "Gagal memindai folder penyimpanan.",
    importFailedMsg = "Gagal mengimpor file EPUB.",

    readingStatsTitle = "Statistik Baca",
    totalReadingTimeLabel = "Total Waktu Baca",
    dailyStreakLabel = "Streak Harian",
    daysCount = { days -> "$days hari" },
    estimatedTimeLeftHeading = "Estimasi Sisa Waktu Tamat",
    percentFinished = { pct -> "$pct% selesai" },

    endOfChapter = "Akhir bab",
    finishedLabel = "Selesai",
    hourShort = "j",
    minuteShort = "m",
    chapterRemainingSuffix = "bab",
    remainingSuffix = "tersisa",

    backCd = "Kembali",
    searchInBookCd = "Cari dalam buku",
    bookmarkCd = "Bookmark",
    tocAndNotesCd = "Daftar isi & catatan",
    displaySettingsCd = "Pengaturan tampilan",
    brightnessCd = "Kecerahan",
    textCopiedToast = "Teks disalin",
    highlightsExportedToast = { count -> "$count sorotan diekspor ke Markdown" },
    exportMarkdownFailedToast = "Gagal mengekspor Markdown",
    fontActiveToast = { name -> "Font $name aktif" },
    fontImportFailedToast = "Gagal mengimpor font",
    chapterShort = { cur, total -> "Bab $cur/$total" },
    pageShortSingle = { cur, total -> "Hal. $cur/$total" },
    pageShortSpread = { left, right, total -> "Hal. $left-$right/$total" },
    bookTotalPrefix = { rem -> "Total buku: $rem" },
    chapterFallback = { num -> "Bab $num" },
    bookNotFoundError = "Buku tidak ditemukan di perpustakaan.",
    openBookFailedError = "Gagal membuka buku EPUB.",
    previousChapterButton = "Bab Sebelumnya",
    nextChapterButton = "Bab Berikutnya",
    markdownDefaultSuffix = "Catatan",

    readerDisplayTitle = "Tampilan Baca",
    readingModeSection = "Mode Baca",
    themeSection = "Tema",
    warmthTintLabel = "Filter Hangat (Malam)",
    offLabel = "Mati",
    fontFamilySection = "Jenis Huruf",
    deleteFontCd = { name -> "Hapus font $name" },
    importFontLabel = "Impor Font (.ttf/.otf)",
    textAlignSection = "Perataan Teks",
    alignLeftLabel = "Rata Kiri",
    alignJustifyLabel = "Justify",
    paragraphStyleSection = "Gaya Paragraf",
    paragraphSpacedLabel = "Berjarak",
    paragraphIndentLabel = "Indentasi Novel",
    dropCapTitle = "Huruf Awal Besar (Drop Cap)",
    dropCapSubtitle = "Perbesar huruf pertama pada paragraf pembuka bab",
    fontSizeLabel = "Ukuran Huruf",
    lineHeightLabel = "Spasi Baris",
    marginLabel = "Margin Tepi",
    controlsSection = "Kontrol & Kenyamanan",
    immersiveTitle = "Layar Penuh Imersif",
    immersiveSubtitle = "Sembunyikan status bar saat membaca",
    keepScreenOnTitle = "Layar Tetap Menyala",
    keepScreenOnSubtitle = "Cegah layar tidur otomatis selama membaca",
    bottomProgressTitle = "Bilah Progres Bawah",
    bottomProgressSubtitle = "Tampilkan garis progres tipis di tepi bawah layar",
    twoColumnTitle = "Mode 2 Halaman (Lanskap)",
    twoColumnSubtitle = "Tampilkan 2 halaman berdampingan saat layar lebar atau lanskap",
    volumeKeyTitle = "Tombol Volume",
    volumeKeySubtitle = "Ganti halaman dengan Volume Atas/Bawah",
    hapticTitle = "Getaran Halus (Haptic)",
    hapticSubtitle = "Umpan balik getar ringan saat membalik halaman",
    brightnessGestureTitle = "Kecerahan Tepi Kiri",
    brightnessGestureSubtitle = "Geser naik/turun di tepi kiri untuk mengatur terang layar",

    tocTabLabel = "Daftar Isi",
    bookmarksTabLabel = { count -> "Bookmark ($count)" },
    highlightsTabLabel = { count -> "Highlight ($count)" },
    emptyTocPlaceholder = "Daftar isi tidak tersedia untuk buku ini.",
    emptyBookmarksPlaceholder = "Belum ada bookmark. Ketuk ikon bookmark di bilah atas saat membaca.",
    emptyHighlightsPlaceholder = "Belum ada highlight. Tahan kata mana pun saat membaca untuk menstabilo.",
    deleteBookmarkCd = "Hapus bookmark",
    deleteHighlightCd = "Hapus highlight",
    exportMarkdownButton = "Ekspor semua sorotan & catatan (.md)",
    chapterParagraphMeta = { ch, p -> "Bab $ch · Paragraf $p" },

    searchInBookTitle = "Cari dalam Buku",
    searchInBookPlaceholder = "Ketik kata atau frasa...",
    searchCd = "Cari",
    searchMinCharsHint = "Masukkan minimal 2 huruf untuk mencari di seluruh bab buku ini.",
    searchNoResults = { q -> "Tidak ada hasil untuk \"$q\"." },
    searchMatchesFound = { count -> "$count kecocokan ditemukan" },
    chapterParagraphSearchMeta = { chTitle, p -> "$chTitle · Paragraf $p" },

    footnoteTitle = "Catatan Kaki",
    closeFootnoteCd = "Tutup catatan kaki",
    closeImagePreviewCd = "Tutup pratinjau gambar",
    editHighlightTitle = "Edit Sorotan",
    copyQuoteCd = "Salin kutipan",
    deleteHighlightDialogCd = "Hapus sorotan",
    activeColorCd = "Warna aktif",
    addNotePlaceholder = "Tambahkan catatan pribadi...",
    closeButton = "Tutup",
    saveButton = "Simpan",
    copyTextCd = "Salin teks",
    personalNoteCd = "Catatan pribadi",
    writeNoteHint = "Tulis catatan lalu ketuk warna stabilo...",
    saveNoteButton = "Simpan Catatan",

    mdAuthorLabel = "Penulis",
    mdSeriesLabel = "Seri",
    mdExportedLabel = "Diekspor dari Lumina",
    mdTotalHighlightsLabel = "Total Sorotan",
    mdNoteLabel = "Catatan",
    mdOpenOutputError = "Tidak dapat membuka file tujuan ekspor."
)

val EnglishStrings = LuminaStrings(
    languageTag = "en",
    themeLight = "Light",
    themeSepia = "Sepia",
    themeDark = "Dark",
    themeAmoled = "AMOLED",
    modePaged = "Paged",
    modeScroll = "Scroll",
    sortLastRead = "Recently read",
    sortTitle = "Title",
    sortNewest = "Newest",
    filterAll = "All",
    filterReading = "Reading",
    filterFinished = "Finished",
    colorAmber = "Yellow",
    colorSage = "Green",
    colorSky = "Blue",
    colorRose = "Rose",

    languageLabel = "Language",
    languageSystem = "System",
    chooseLanguageTitle = "Choose Language",

    searchBooksCd = "Search books",
    rescanEpubsCd = "Rescan EPUBs",
    readingStatsCd = "Reading stats",
    switchThemeCd = { theme -> "Switch theme ($theme)" },
    sortAndMoreCd = "Sort & more",
    backupDataMenu = "Backup Data (.json)",
    restoreBackupMenu = "Restore Backup (.json)",
    languageMenu = "Language",

    importingLabel = "Importing...",
    importEpubLabel = "Import EPUB",
    searchLibraryPlaceholder = "Search title, author, or series...",
    clearCd = "Clear",
    createShelfCd = "Create new shelf",
    shelfChipAddLabel = "Shelf",
    noMatchingBooksTitle = "No matching books",
    noMatchingBooksSubtitle = "Try a different search query, reading status, or shelf filter.",
    showAllButton = "Show All",

    createShelfTitle = "Create New Shelf",
    createShelfPlaceholder = "e.g., Fiction, Favorites, Research",
    createButton = "Create",
    cancelButton = "Cancel",
    deleteShelfTitle = { name -> "Delete shelf \"$name\"?" },
    deleteShelfMessage = "Books inside this shelf will not be removed from your library.",
    deleteButton = "Delete",
    manageShelvesTitle = "Manage Shelves",
    noShelvesYet = "No shelves yet. Create one below.",
    newShelfPlaceholder = "New shelf...",
    addButton = "Add",
    doneButton = "Done",
    deleteBookTitle = "Remove book?",
    deleteBookMessage = { title -> "\"$title\" along with its bookmarks and highlights will be removed from Lumina. The original file on your device will not be affected." },

    autoDetectTitle = "Auto-detect EPUBs",
    autoDetectSubtitle = "Allow storage access so all EPUB files appear automatically without importing.",
    enableButton = "Enable",
    bookOptionsCd = "Book options",
    manageShelvesMenu = "Manage shelves",
    removeFromLibraryMenu = "Remove from library",
    emptyLibraryTitle = "No EPUB books yet",
    emptyLibraryWithPerm = "Save .epub files in any folder and tap refresh, or import manually with the button below.",
    emptyLibraryNoPerm = "Enable auto-detect to scan all device folders, or import manually with the button below.",
    enableAutoDetectButton = "Enable Auto-Detect",

    shelfDeletedMsg = { name -> "Shelf \"$name\" deleted." },
    backupSavedMsg = { count -> "Backup saved ($count books)." },
    backupSaveFailedMsg = "Failed to save JSON backup.",
    backupRestoredMsg = { p, h, b, s -> "Restored: $p progress, $h highlights, $b bookmarks, $s shelves." },
    backupRestoreFailedMsg = "Failed to restore JSON backup.",
    newEpubsDetectedMsg = { count -> "$count new EPUB book(s) detected." },
    allEpubsRegisteredMsg = "All EPUB files on device are already in your library.",
    scanFailedMsg = "Failed to scan storage folders.",
    importFailedMsg = "Failed to import EPUB file.",

    readingStatsTitle = "Reading Stats",
    totalReadingTimeLabel = "Total Reading Time",
    dailyStreakLabel = "Daily Streak",
    daysCount = { days -> if (days == 1) "1 day" else "$days days" },
    estimatedTimeLeftHeading = "Estimated Time to Finish",
    percentFinished = { pct -> "$pct% done" },

    endOfChapter = "End of chapter",
    finishedLabel = "Finished",
    hourShort = "h",
    minuteShort = "m",
    chapterRemainingSuffix = "left",
    remainingSuffix = "left",

    backCd = "Back",
    searchInBookCd = "Search in book",
    bookmarkCd = "Bookmark",
    tocAndNotesCd = "Contents & notes",
    displaySettingsCd = "Display settings",
    brightnessCd = "Brightness",
    textCopiedToast = "Text copied",
    highlightsExportedToast = { count -> "$count highlight(s) exported to Markdown" },
    exportMarkdownFailedToast = "Failed to export Markdown",
    fontActiveToast = { name -> "Font $name active" },
    fontImportFailedToast = "Failed to import font",
    chapterShort = { cur, total -> "Ch. $cur/$total" },
    pageShortSingle = { cur, total -> "P. $cur/$total" },
    pageShortSpread = { left, right, total -> "P. $left-$right/$total" },
    bookTotalPrefix = { rem -> "Book total: $rem" },
    chapterFallback = { num -> "Chapter $num" },
    bookNotFoundError = "Book not found in library.",
    openBookFailedError = "Failed to open EPUB book.",
    previousChapterButton = "Previous Chapter",
    nextChapterButton = "Next Chapter",
    markdownDefaultSuffix = "Notes",

    readerDisplayTitle = "Reading Appearance",
    readingModeSection = "Reading Mode",
    themeSection = "Theme",
    warmthTintLabel = "Warmth Filter (Night)",
    offLabel = "Off",
    fontFamilySection = "Font Family",
    deleteFontCd = { name -> "Delete font $name" },
    importFontLabel = "Import Font (.ttf/.otf)",
    textAlignSection = "Text Alignment",
    alignLeftLabel = "Left Align",
    alignJustifyLabel = "Justify",
    paragraphStyleSection = "Paragraph Style",
    paragraphSpacedLabel = "Spaced",
    paragraphIndentLabel = "Book Indent",
    dropCapTitle = "Drop Cap",
    dropCapSubtitle = "Enlarge the first letter of a chapter's opening paragraph",
    fontSizeLabel = "Font Size",
    lineHeightLabel = "Line Spacing",
    marginLabel = "Side Margin",
    controlsSection = "Controls & Comfort",
    immersiveTitle = "Immersive Fullscreen",
    immersiveSubtitle = "Hide system status bar while reading",
    keepScreenOnTitle = "Keep Screen On",
    keepScreenOnSubtitle = "Prevent the screen from sleeping while reading",
    bottomProgressTitle = "Bottom Progress Bar",
    bottomProgressSubtitle = "Show a thin progress line along the bottom edge",
    twoColumnTitle = "2-Page Spread (Landscape)",
    twoColumnSubtitle = "Show 2 pages side by side on wide or landscape screens",
    volumeKeyTitle = "Volume Keys",
    volumeKeySubtitle = "Turn pages using Volume Up/Down",
    hapticTitle = "Haptic Feedback",
    hapticSubtitle = "Subtle vibration feedback when turning pages",
    brightnessGestureTitle = "Left-Edge Brightness",
    brightnessGestureSubtitle = "Swipe up or down along the left edge to adjust brightness",

    tocTabLabel = "Contents",
    bookmarksTabLabel = { count -> "Bookmarks ($count)" },
    highlightsTabLabel = { count -> "Highlights ($count)" },
    emptyTocPlaceholder = "Table of contents is unavailable for this book.",
    emptyBookmarksPlaceholder = "No bookmarks yet. Tap the bookmark icon in the top bar while reading.",
    emptyHighlightsPlaceholder = "No highlights yet. Long-press any word while reading to highlight.",
    deleteBookmarkCd = "Delete bookmark",
    deleteHighlightCd = "Delete highlight",
    exportMarkdownButton = "Export all highlights & notes (.md)",
    chapterParagraphMeta = { ch, p -> "Chapter $ch · Paragraph $p" },

    searchInBookTitle = "Search in Book",
    searchInBookPlaceholder = "Type a word or phrase...",
    searchCd = "Search",
    searchMinCharsHint = "Enter at least 2 characters to search across all chapters.",
    searchNoResults = { q -> "No results for \"$q\"." },
    searchMatchesFound = { count -> if (count == 1) "1 match found" else "$count matches found" },
    chapterParagraphSearchMeta = { chTitle, p -> "$chTitle · Paragraph $p" },

    footnoteTitle = "Footnote",
    closeFootnoteCd = "Close footnote",
    closeImagePreviewCd = "Close image preview",
    editHighlightTitle = "Edit Highlight",
    copyQuoteCd = "Copy quote",
    deleteHighlightDialogCd = "Delete highlight",
    activeColorCd = "Active color",
    addNotePlaceholder = "Add a personal note...",
    closeButton = "Close",
    saveButton = "Save",
    copyTextCd = "Copy text",
    personalNoteCd = "Personal note",
    writeNoteHint = "Write a note then tap a highlight color...",
    saveNoteButton = "Save Note",

    mdAuthorLabel = "Author",
    mdSeriesLabel = "Series",
    mdExportedLabel = "Exported from Lumina",
    mdTotalHighlightsLabel = "Total Highlights",
    mdNoteLabel = "Note",
    mdOpenOutputError = "Could not open destination file for export."
)

fun resolveStrings(language: AppLanguage): LuminaStrings = when (language) {
    AppLanguage.INDONESIAN -> IndonesianStrings
    AppLanguage.ENGLISH -> EnglishStrings
    AppLanguage.SPANISH -> SpanishStrings
    AppLanguage.JAPANESE -> JapaneseStrings
    AppLanguage.KOREAN -> KoreanStrings
    AppLanguage.CHINESE_SIMPLIFIED -> ChineseSimplifiedStrings
    AppLanguage.FRENCH -> FrenchStrings
    AppLanguage.GERMAN -> GermanStrings
    AppLanguage.PORTUGUESE -> PortugueseStrings
    AppLanguage.MALAY -> MalayStrings
    AppLanguage.SYSTEM -> {
        when (Locale.getDefault().language.lowercase(Locale.ROOT)) {
            "id", "in" -> IndonesianStrings
            "es" -> SpanishStrings
            "ja" -> JapaneseStrings
            "ko" -> KoreanStrings
            "zh" -> ChineseSimplifiedStrings
            "fr" -> FrenchStrings
            "de" -> GermanStrings
            "pt" -> PortugueseStrings
            "ms" -> MalayStrings
            else -> EnglishStrings
        }
    }
}

val LocalStrings = staticCompositionLocalOf<LuminaStrings> { IndonesianStrings }
