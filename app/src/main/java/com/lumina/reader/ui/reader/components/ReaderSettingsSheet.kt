package com.lumina.reader.ui.reader.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumina.reader.data.preferences.AppLanguage
import com.lumina.reader.data.preferences.ReaderSettings
import com.lumina.reader.data.preferences.ReadingMode
import com.lumina.reader.ui.theme.CustomFontEntry
import com.lumina.reader.ui.i18n.LocalStrings
import com.lumina.reader.ui.theme.LocalReaderPalette
import com.lumina.reader.ui.theme.LuminaPalettes
import com.lumina.reader.ui.theme.ReaderFontFamily
import com.lumina.reader.ui.theme.ReaderThemeMode
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderSettingsSheet(
    settings: ReaderSettings,
    customFonts: List<CustomFontEntry>,
    onDismiss: () -> Unit,
    onThemeChange: (ReaderThemeMode) -> Unit,
    onWarmthTintChange: (Float) -> Unit,
    onFontFamilyChange: (ReaderFontFamily) -> Unit,
    onSelectCustomFont: (String) -> Unit,
    onImportCustomFontClick: () -> Unit,
    onDeleteCustomFont: (CustomFontEntry) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onMarginChange: (Float) -> Unit,
    onReadingModeChange: (ReadingMode) -> Unit,
    onTwoColumnLandscapeChange: (Boolean) -> Unit,
    onTextAlignJustifyChange: (Boolean) -> Unit,
    onParagraphIndentChange: (Boolean) -> Unit,
    onDropCapChange: (Boolean) -> Unit,
    onImmersiveFullscreenChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onShowBottomProgressBarChange: (Boolean) -> Unit,
    onVolumeKeyPagingChange: (Boolean) -> Unit,
    onHapticFeedbackChange: (Boolean) -> Unit,
    onBrightnessGestureChange: (Boolean) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit
) {
    val palette = LocalReaderPalette.current
    val strings = LocalStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = strings.readerDisplayTitle,
                style = MaterialTheme.typography.titleLarge,
                color = palette.onBackground
            )

            // Mode Baca
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel(strings.readingModeSection)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ReadingMode.entries.forEach { mode ->
                        val selected = settings.readingMode == mode
                        SegmentChip(
                            label = strings.readingModeName(mode),
                            selected = selected,
                            onClick = { onReadingModeChange(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Tema
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel(strings.themeSection)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ReaderThemeMode.entries.forEach { mode ->
                        val preview = LuminaPalettes.fromMode(mode)
                        val selected = settings.themeMode == mode
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onThemeChange(mode) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(preview.background)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) palette.accent else palette.divider,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Aa",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = preview.onBackground
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.themeName(mode),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) palette.onBackground else palette.onSurfaceSecondary
                            )
                        }
                    }
                }
            }

            // Slider Filter Hangat (Warmth Tint)
            val warmthPercent = ((settings.warmthTint / 0.42f) * 100f).roundToInt().coerceIn(0, 100)
            SliderSettingRow(
                label = strings.warmthTintLabel,
                valueText = if (warmthPercent == 0) strings.offLabel else "$warmthPercent%",
                value = settings.warmthTint,
                valueRange = 0f..0.42f,
                steps = 0,
                onValueChange = onWarmthTintChange
            )

            // Jenis Huruf (Bawaan + Font Kustom .ttf/.otf)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel(strings.fontFamilySection)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReaderFontFamily.entries.forEach { font ->
                        val selected = settings.customFontPath == null && settings.fontFamily == font
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) palette.surfaceVariant else palette.background)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) palette.accent else palette.divider,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onFontFamilyChange(font) }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = font.displayName,
                                fontFamily = font.fontFamily,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = palette.onBackground
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    customFonts.forEach { entry ->
                        val selected = settings.customFontPath == entry.filePath
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) palette.surfaceVariant else palette.background)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) palette.accent else palette.divider,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onSelectCustomFont(entry.filePath) }
                                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = entry.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                color = palette.onBackground
                            )
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .clickable { onDeleteCustomFont(entry) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = strings.deleteFontCd(entry.displayName),
                                    tint = palette.onSurfaceSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surfaceVariant.copy(alpha = 0.7f))
                            .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
                            .clickable(onClick = onImportCustomFontClick)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = strings.importFontLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accent
                        )
                    }
                }
            }

            // Tipografi Buku Cetak: Perataan, Gaya Paragraf & Drop Cap
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel(strings.textAlignSection)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SegmentChip(
                        label = strings.alignLeftLabel,
                        selected = !settings.textAlignJustify,
                        onClick = { onTextAlignJustifyChange(false) },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentChip(
                        label = strings.alignJustifyLabel,
                        selected = settings.textAlignJustify,
                        onClick = { onTextAlignJustifyChange(true) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel(strings.paragraphStyleSection)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SegmentChip(
                        label = strings.paragraphSpacedLabel,
                        selected = !settings.paragraphIndent,
                        onClick = { onParagraphIndentChange(false) },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentChip(
                        label = strings.paragraphIndentLabel,
                        selected = settings.paragraphIndent,
                        onClick = { onParagraphIndentChange(true) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            ToggleSettingRow(
                title = strings.dropCapTitle,
                subtitle = strings.dropCapSubtitle,
                checked = settings.dropCapEnabled,
                onCheckedChange = onDropCapChange
            )

            // Slider Ukuran Huruf
            SliderSettingRow(
                label = strings.fontSizeLabel,
                valueText = "${settings.fontSizeSp.roundToInt()} sp",
                value = settings.fontSizeSp,
                valueRange = 13f..28f,
                steps = 14,
                onValueChange = onFontSizeChange
            )

            // Slider Spasi Baris
            SliderSettingRow(
                label = strings.lineHeightLabel,
                valueText = String.format("%.1fx", settings.lineHeightMultiplier),
                value = settings.lineHeightMultiplier,
                valueRange = 1.2f..2.2f,
                steps = 9,
                onValueChange = onLineHeightChange
            )

            // Slider Margin
            SliderSettingRow(
                label = strings.marginLabel,
                valueText = "${settings.horizontalMarginDp.roundToInt()} dp",
                value = settings.horizontalMarginDp,
                valueRange = 12f..44f,
                steps = 7,
                onValueChange = onMarginChange
            )

            HorizontalDivider(color = palette.divider.copy(alpha = 0.7f))

            SectionLabel(strings.controlsSection)

            ToggleSettingRow(
                title = strings.immersiveTitle,
                subtitle = strings.immersiveSubtitle,
                checked = settings.immersiveFullscreen,
                onCheckedChange = onImmersiveFullscreenChange
            )

            ToggleSettingRow(
                title = strings.keepScreenOnTitle,
                subtitle = strings.keepScreenOnSubtitle,
                checked = settings.keepScreenOn,
                onCheckedChange = onKeepScreenOnChange
            )

            ToggleSettingRow(
                title = strings.bottomProgressTitle,
                subtitle = strings.bottomProgressSubtitle,
                checked = settings.showBottomProgressBar,
                onCheckedChange = onShowBottomProgressBarChange
            )

            ToggleSettingRow(
                title = strings.twoColumnTitle,
                subtitle = strings.twoColumnSubtitle,
                checked = settings.twoColumnLandscape,
                onCheckedChange = onTwoColumnLandscapeChange
            )

            ToggleSettingRow(
                title = strings.volumeKeyTitle,
                subtitle = strings.volumeKeySubtitle,
                checked = settings.volumeKeyPaging,
                onCheckedChange = onVolumeKeyPagingChange
            )

            ToggleSettingRow(
                title = strings.hapticTitle,
                subtitle = strings.hapticSubtitle,
                checked = settings.hapticFeedbackEnabled,
                onCheckedChange = onHapticFeedbackChange
            )

            ToggleSettingRow(
                title = strings.brightnessGestureTitle,
                subtitle = strings.brightnessGestureSubtitle,
                checked = settings.brightnessGestureEnabled,
                onCheckedChange = onBrightnessGestureChange
            )

            HorizontalDivider(color = palette.divider.copy(alpha = 0.7f))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel(strings.languageLabel)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        val selected = settings.appLanguage == lang
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) palette.accent else palette.surfaceVariant)
                                .clickable { onLanguageChange(lang) }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.languageOptionName(lang),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) palette.onAccent else palette.onBackground
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalReaderPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.onSurfaceSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.onSurfaceSecondary,
                uncheckedTrackColor = palette.surfaceVariant
            )
        )
    }
}

@Composable
private fun SegmentChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalReaderPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) palette.accent else palette.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) palette.onAccent else palette.onBackground
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    val palette = LocalReaderPalette.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = palette.onSurfaceSecondary
    )
}

@Composable
private fun SliderSettingRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit
) {
    val palette = LocalReaderPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionLabel(label)
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = palette.onBackground
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = palette.accent,
                activeTrackColor = palette.accent,
                inactiveTrackColor = palette.surfaceVariant
            )
        )
    }
}
