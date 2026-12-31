package com.lumina.reader.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lumina.reader.ui.theme.ReaderFontFamily
import com.lumina.reader.ui.theme.ReaderThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.luminaDataStore: DataStore<Preferences> by preferencesDataStore(name = "lumina_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FONT_FAMILY = stringPreferencesKey("font_family")
        val CUSTOM_FONT_PATH = stringPreferencesKey("custom_font_path")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val LINE_HEIGHT = floatPreferencesKey("line_height_multiplier")
        val HORIZONTAL_MARGIN = floatPreferencesKey("horizontal_margin_dp")
        val READING_MODE = stringPreferencesKey("reading_mode")
        val LIBRARY_SORT = stringPreferencesKey("library_sort_order")
        val TEXT_ALIGN_JUSTIFY = booleanPreferencesKey("text_align_justify")
        val PARAGRAPH_INDENT = booleanPreferencesKey("paragraph_indent")
        val IMMERSIVE_FULLSCREEN = booleanPreferencesKey("immersive_fullscreen")
        val VOLUME_KEY_PAGING = booleanPreferencesKey("volume_key_paging")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback_enabled")
        val BRIGHTNESS_GESTURE = booleanPreferencesKey("brightness_gesture_enabled")
        val DROP_CAP_ENABLED = booleanPreferencesKey("drop_cap_enabled")
        val WARMTH_TINT = floatPreferencesKey("warmth_tint")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val SHOW_BOTTOM_PROGRESS_BAR = booleanPreferencesKey("show_bottom_progress_bar")
        val TWO_COLUMN_LANDSCAPE = booleanPreferencesKey("two_column_landscape")
    }

    val settingsFlow: Flow<ReaderSettings> = context.luminaDataStore.data.map { prefs ->
        ReaderSettings(
            appLanguage = prefs[Keys.APP_LANGUAGE]
                ?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                ?: AppLanguage.SYSTEM,
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { ReaderThemeMode.valueOf(it) }.getOrNull() }
                ?: ReaderThemeMode.LIGHT,
            fontFamily = prefs[Keys.FONT_FAMILY]
                ?.let { runCatching { ReaderFontFamily.valueOf(it) }.getOrNull() }
                ?: ReaderFontFamily.LITERATA,
            customFontPath = prefs[Keys.CUSTOM_FONT_PATH]?.takeIf { it.isNotBlank() },
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 18f).coerceIn(13f, 28f),
            lineHeightMultiplier = (prefs[Keys.LINE_HEIGHT] ?: 1.6f).coerceIn(1.2f, 2.2f),
            horizontalMarginDp = (prefs[Keys.HORIZONTAL_MARGIN] ?: 24f).coerceIn(12f, 44f),
            readingMode = prefs[Keys.READING_MODE]
                ?.let { runCatching { ReadingMode.valueOf(it) }.getOrNull() }
                ?: ReadingMode.PAGE_CURL,
            librarySortOrder = prefs[Keys.LIBRARY_SORT]
                ?.let { runCatching { LibrarySortOrder.valueOf(it) }.getOrNull() }
                ?: LibrarySortOrder.LAST_READ,
            textAlignJustify = prefs[Keys.TEXT_ALIGN_JUSTIFY] ?: true,
            paragraphIndent = prefs[Keys.PARAGRAPH_INDENT] ?: false,
            immersiveFullscreen = prefs[Keys.IMMERSIVE_FULLSCREEN] ?: true,
            volumeKeyPaging = prefs[Keys.VOLUME_KEY_PAGING] ?: true,
            hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            brightnessGestureEnabled = prefs[Keys.BRIGHTNESS_GESTURE] ?: true,
            dropCapEnabled = prefs[Keys.DROP_CAP_ENABLED] ?: false,
            warmthTint = (prefs[Keys.WARMTH_TINT] ?: 0f).coerceIn(0f, 0.42f),
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: false,
            showBottomProgressBar = prefs[Keys.SHOW_BOTTOM_PROGRESS_BAR] ?: true,
            twoColumnLandscape = prefs[Keys.TWO_COLUMN_LANDSCAPE] ?: true
        )
    }

    suspend fun updateAppLanguage(language: AppLanguage) {
        context.luminaDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun updateThemeMode(mode: ReaderThemeMode) {
        context.luminaDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateFontFamily(fontFamily: ReaderFontFamily) {
        context.luminaDataStore.edit {
            it[Keys.FONT_FAMILY] = fontFamily.name
            it.remove(Keys.CUSTOM_FONT_PATH)
        }
    }

    suspend fun updateCustomFontPath(path: String?) {
        context.luminaDataStore.edit {
            if (path.isNullOrBlank()) {
                it.remove(Keys.CUSTOM_FONT_PATH)
            } else {
                it[Keys.CUSTOM_FONT_PATH] = path
            }
        }
    }

    suspend fun updateFontSize(sizeSp: Float) {
        context.luminaDataStore.edit { it[Keys.FONT_SIZE_SP] = sizeSp.coerceIn(13f, 28f) }
    }

    suspend fun updateLineHeight(multiplier: Float) {
        context.luminaDataStore.edit { it[Keys.LINE_HEIGHT] = multiplier.coerceIn(1.2f, 2.2f) }
    }

    suspend fun updateHorizontalMargin(marginDp: Float) {
        context.luminaDataStore.edit { it[Keys.HORIZONTAL_MARGIN] = marginDp.coerceIn(12f, 44f) }
    }

    suspend fun updateReadingMode(mode: ReadingMode) {
        context.luminaDataStore.edit { it[Keys.READING_MODE] = mode.name }
    }

    suspend fun updateLibrarySortOrder(order: LibrarySortOrder) {
        context.luminaDataStore.edit { it[Keys.LIBRARY_SORT] = order.name }
    }

    suspend fun updateTextAlignJustify(enabled: Boolean) {
        context.luminaDataStore.edit { it[Keys.TEXT_ALIGN_JUSTIFY] = enabled }
    }

    suspend fun updateParagraphIndent(enabled: Boolean) {
        context.luminaDataStore.edit { it[Keys.PARAGRAPH_INDENT] = enabled }
    }

    suspend fun updateImmersiveFullscreen(enabled: Boolean) {
        context.luminaDataStore.edit { it[Keys.IMMERSIVE_FULLSCREEN] = enabled }
    }

    suspend fun updateVolumeKeyPaging(enabled: Boolean) {
        context.luminaDataStore.edit { it[Keys.VOLUME_KEY_PAGING] = enabled }
    }

    suspend fun updateHapticFeedbackEnabled(enabled: Boolean) {
        context.luminaDataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    }

    suspend fun updateBrightnessGestureEnabled(enabled: Boolean) {
        context.luminaDataStore.edit { it[Keys.BRIGHTNESS_GESTURE] = enabled }
    }

    suspend fun updateDropCapEnabled(enabled: Boolean) {
        context.luminaDataStore.edit { it[Keys.DROP_CAP_ENABLED] = enabled }
    }

    suspend fun updateWarmthTint(tint: Float) {
        context.luminaDataStore.edit { it[Keys.WARMTH_TINT] = tint.coerceIn(0f, 0.42f) }
    }

    suspend fun updateKeepScreenOn(enabled: Boolean) {
        context.luminaDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun updateShowBottomProgressBar(enabled: Boolean) {
        context.luminaDataStore.edit { it[Keys.SHOW_BOTTOM_PROGRESS_BAR] = enabled }
    }

    suspend fun updateTwoColumnLandscape(enabled: Boolean) {
        context.luminaDataStore.edit { it[Keys.TWO_COLUMN_LANDSCAPE] = enabled }
    }
}
