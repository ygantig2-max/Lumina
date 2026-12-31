package com.lumina.reader.data.preferences

import com.lumina.reader.ui.theme.ReaderFontFamily
import com.lumina.reader.ui.theme.ReaderThemeMode

enum class AppLanguage {
    SYSTEM,
    INDONESIAN,
    ENGLISH,
    SPANISH,
    JAPANESE,
    KOREAN,
    CHINESE_SIMPLIFIED,
    FRENCH,
    GERMAN,
    PORTUGUESE,
    MALAY
}

enum class ReadingMode(val displayName: String) {
    PAGE_CURL("Halaman"),
    VERTICAL_SCROLL("Gulir")
}

enum class LibrarySortOrder(val displayName: String) {
    LAST_READ("Terakhir dibaca"),
    TITLE("Judul"),
    NEWEST("Terbaru")
}

data class ReaderSettings(
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val themeMode: ReaderThemeMode = ReaderThemeMode.LIGHT,
    val fontFamily: ReaderFontFamily = ReaderFontFamily.LITERATA,
    val customFontPath: String? = null,
    val fontSizeSp: Float = 18f,
    val lineHeightMultiplier: Float = 1.6f,
    val horizontalMarginDp: Float = 24f,
    val readingMode: ReadingMode = ReadingMode.PAGE_CURL,
    val librarySortOrder: LibrarySortOrder = LibrarySortOrder.LAST_READ,
    val textAlignJustify: Boolean = true,
    val paragraphIndent: Boolean = false,
    val immersiveFullscreen: Boolean = true,
    val volumeKeyPaging: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val brightnessGestureEnabled: Boolean = true,
    val dropCapEnabled: Boolean = false,
    val warmthTint: Float = 0f,
    val keepScreenOn: Boolean = false,
    val showBottomProgressBar: Boolean = true,
    val twoColumnLandscape: Boolean = true
)
