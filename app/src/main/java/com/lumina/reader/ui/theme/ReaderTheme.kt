package com.lumina.reader.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class ReaderThemeMode(val displayName: String) {
    LIGHT("Terang"),
    SEPIA("Sepia"),
    DARK("Gelap"),
    AMOLED("AMOLED")
}

enum class HighlightColor(val displayName: String, val hex: Long) {
    AMBER("Kuning", 0x55E9C46A),
    SAGE("Hijau", 0x558AB17D),
    SKY("Biru", 0x557EA8BE),
    ROSE("Mawar", 0x55D48C8C);

    val color: Color get() = Color(hex)
    val swatch: Color get() = Color(hex or 0xFF000000L)
}

@Immutable
data class ReaderPalette(
    val mode: ReaderThemeMode,
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val onBackground: Color,
    val onSurfaceSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val divider: Color,
    val pageCurlBack: Color,
    val pageCurlShadow: Color
)

object LuminaPalettes {
    val Light = ReaderPalette(
        mode = ReaderThemeMode.LIGHT,
        isDark = false,
        background = Color(0xFFFAF9F6),
        surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFF1EFEA),
        onBackground = Color(0xFF1F1E1C),
        onSurfaceSecondary = Color(0xFF6E6A63),
        accent = Color(0xFF3E4C59),
        onAccent = Color(0xFFFFFFFF),
        divider = Color(0xFFE5E2DC),
        pageCurlBack = Color(0xFFF2F0EB),
        pageCurlShadow = Color(0x4D000000)
    )

    val Sepia = ReaderPalette(
        mode = ReaderThemeMode.SEPIA,
        isDark = false,
        background = Color(0xFFF5EFE2),
        surface = Color(0xFFFAF5E9),
        surfaceVariant = Color(0xFFEBE2CF),
        onBackground = Color(0xFF3B2F23),
        onSurfaceSecondary = Color(0xFF7A6A58),
        accent = Color(0xFF7D5A3B),
        onAccent = Color(0xFFFFFBF2),
        divider = Color(0xFFDFD5C0),
        pageCurlBack = Color(0xFFECE3D0),
        pageCurlShadow = Color(0x523B2F23)
    )

    val Dark = ReaderPalette(
        mode = ReaderThemeMode.DARK,
        isDark = true,
        background = Color(0xFF18191B),
        surface = Color(0xFF212326),
        surfaceVariant = Color(0xFF2B2E33),
        onBackground = Color(0xFFDCD9D0),
        onSurfaceSecondary = Color(0xFF93969C),
        accent = Color(0xFFA7B8C9),
        onAccent = Color(0xFF141618),
        divider = Color(0xFF31343A),
        pageCurlBack = Color(0xFF24262A),
        pageCurlShadow = Color(0x88000000)
    )

    val Amoled = ReaderPalette(
        mode = ReaderThemeMode.AMOLED,
        isDark = true,
        background = Color(0xFF000000),
        surface = Color(0xFF0D0D0E),
        surfaceVariant = Color(0xFF1A1B1D),
        onBackground = Color(0xFFCECCC4),
        onSurfaceSecondary = Color(0xFF83858A),
        accent = Color(0xFFA2B3C4),
        onAccent = Color(0xFF000000),
        divider = Color(0xFF222326),
        pageCurlBack = Color(0xFF111214),
        pageCurlShadow = Color(0xB3000000)
    )

    fun fromMode(mode: ReaderThemeMode): ReaderPalette = when (mode) {
        ReaderThemeMode.LIGHT -> Light
        ReaderThemeMode.SEPIA -> Sepia
        ReaderThemeMode.DARK -> Dark
        ReaderThemeMode.AMOLED -> Amoled
    }
}
