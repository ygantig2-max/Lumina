package com.lumina.reader.ui.reader.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.lumina.reader.data.local.entity.HighlightEntity
import com.lumina.reader.ui.reader.curl.PageBitmapRenderer
import com.lumina.reader.ui.reader.curl.PageTextSelection
import com.lumina.reader.ui.reader.curl.ParagraphHighlightRange
import com.lumina.reader.ui.reader.curl.RenderedTextHitBox
import com.lumina.reader.ui.theme.HighlightColor
import com.lumina.reader.ui.i18n.LocalStrings
import com.lumina.reader.ui.theme.LocalReaderPalette
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class DraggingHandle {
    NONE,
    START,
    END
}

/**
 * Overlay seleksi teks ala copy-paste native:
 * - Sorotan teks real-time per baris
 * - Dua handle tetesan air (kiri & kanan) yang bisa diseret bebas lintas baris/paragraf
 * - Toolbar warna stabilo, salin, catatan pribadi, dan hapus yang mengambang di dekat teks
 */
@Composable
fun TextSelectionOverlay(
    hitBoxes: List<RenderedTextHitBox>,
    selection: PageTextSelection,
    overlappingHighlight: HighlightEntity?,
    viewportHeightPx: Int,
    onSelectionChange: (PageTextSelection) -> Unit,
    onApplyHighlights: (ranges: List<ParagraphHighlightRange>, color: HighlightColor, note: String?) -> Unit,
    onUpdateNote: (highlightId: Long, note: String?) -> Unit,
    onDeleteHighlight: (HighlightEntity) -> Unit,
    onCopiedFeedback: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalReaderPalette.current
    val strings = LocalStrings.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    val geometry = remember(hitBoxes, selection) {
        PageBitmapRenderer.computeSelectionGeometry(hitBoxes, selection)
    } ?: return

    var showNoteEditor by remember(overlappingHighlight?.id) {
        mutableStateOf(false)
    }
    var noteText by remember(overlappingHighlight?.id) {
        mutableStateOf(overlappingHighlight?.note.orEmpty())
    }

    val latestSelection by rememberUpdatedState(selection)
    val latestGeometry by rememberUpdatedState(geometry)
    val latestHitBoxes by rememberUpdatedState(hitBoxes)
    val latestOnSelectionChange by rememberUpdatedState(onSelectionChange)
    val latestOnDismiss by rememberUpdatedState(onDismiss)

    val handleHitRadiusPx = with(density) { 36.dp.toPx() }
    val teardropRadiusPx = with(density) { 9.dp.toPx() }
    val handleStemWidthPx = with(density) { 2.dp.toPx() }

    Box(modifier = modifier.fillMaxSize()) {
        // Layer 1: Sorotan teks + 2 handle tetesan air + gesture drag
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val geom = latestGeometry

                        // Pusat sentuh handle sedikit di bawah baseline (tempat bulatan tetesan air)
                        val startCenter = Offset(
                            geom.startHandlePos.x - teardropRadiusPx * 0.5f,
                            geom.startHandlePos.y + teardropRadiusPx * 1.1f
                        )
                        val endCenter = Offset(
                            geom.endHandlePos.x + teardropRadiusPx * 0.5f,
                            geom.endHandlePos.y + teardropRadiusPx * 1.1f
                        )

                        val distStart = hypot(down.position.x - startCenter.x, down.position.y - startCenter.y)
                        val distEnd = hypot(down.position.x - endCenter.x, down.position.y - endCenter.y)

                        var activeHandle = when {
                            distStart <= handleHitRadiusPx && distStart <= distEnd -> DraggingHandle.START
                            distEnd <= handleHitRadiusPx -> DraggingHandle.END
                            else -> DraggingHandle.NONE
                        }

                        if (activeHandle == DraggingHandle.NONE) {
                            // Cek apakah user mengetuk di luar handle (tap untuk tutup seleksi)
                            var moved = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: break
                                if (!change.pressed) {
                                    if (!moved) {
                                        latestOnDismiss()
                                    }
                                    break
                                }
                                if (change.positionChange().getDistance() > 14f) {
                                    moved = true
                                }
                            }
                            return@awaitEachGesture
                        }

                        down.consume()
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (!change.pressed) break
                            change.consume()

                            // Geser posisi target sedikit ke atas dari jari agar tidak tertutup jari
                            val sampleOffset = Offset(
                                x = change.position.x,
                                y = change.position.y - teardropRadiusPx * 1.8f
                            )
                            val newPoint = PageBitmapRenderer.findCharAt(
                                hitBoxes = latestHitBoxes,
                                touchOffset = sampleOffset,
                                strictHit = false
                            ) ?: continue

                            val cur = latestSelection
                            val updated = when (activeHandle) {
                                DraggingHandle.START -> {
                                    val fixedEnd = cur.end
                                    if (newPoint < fixedEnd) {
                                        PageTextSelection(anchor = newPoint, focus = fixedEnd)
                                    } else if (newPoint > fixedEnd) {
                                        // Swap mulus saat handle kiri melewati kanan
                                        activeHandle = DraggingHandle.END
                                        PageTextSelection(anchor = fixedEnd, focus = newPoint)
                                    } else {
                                        cur
                                    }
                                }
                                DraggingHandle.END -> {
                                    val fixedStart = cur.start
                                    if (newPoint > fixedStart) {
                                        PageTextSelection(anchor = fixedStart, focus = newPoint)
                                    } else if (newPoint < fixedStart) {
                                        // Swap mulus saat handle kanan melewati kiri
                                        activeHandle = DraggingHandle.START
                                        PageTextSelection(anchor = newPoint, focus = fixedStart)
                                    } else {
                                        cur
                                    }
                                }
                                DraggingHandle.NONE -> cur
                            }

                            if (updated != cur) {
                                latestOnSelectionChange(updated)
                            }
                        }
                    }
                }
        ) {
            val selectionFill = palette.accent.copy(alpha = if (palette.isDark) 0.34f else 0.24f)
            val handleColor = palette.accent

            // Gambar path sorotan presisi (mengikuti Justify & Indentasi penuh hingga tepi kanan)
            for (selPath in geometry.selectionPaths) {
                drawPath(path = selPath, color = selectionFill)
            }

            // Garis vertikal + handle tetesan air KIRI (start)
            val sPos = geometry.startHandlePos
            drawLine(
                color = handleColor,
                start = Offset(sPos.x, sPos.y - geometry.startLineHeight),
                end = Offset(sPos.x, sPos.y),
                strokeWidth = handleStemWidthPx
            )
            val startDrop = Path().apply {
                moveTo(sPos.x, sPos.y)
                lineTo(sPos.x - teardropRadiusPx, sPos.y + teardropRadiusPx * 0.45f)
                lineTo(sPos.x, sPos.y + teardropRadiusPx * 1.4f)
                close()
            }
            drawPath(path = startDrop, color = handleColor)
            drawCircle(
                color = handleColor,
                radius = teardropRadiusPx,
                center = Offset(sPos.x - teardropRadiusPx * 0.72f, sPos.y + teardropRadiusPx * 1.15f)
            )

            // Garis vertikal + handle tetesan air KANAN (end)
            val ePos = geometry.endHandlePos
            drawLine(
                color = handleColor,
                start = Offset(ePos.x, ePos.y - geometry.endLineHeight),
                end = Offset(ePos.x, ePos.y),
                strokeWidth = handleStemWidthPx
            )
            val endDrop = Path().apply {
                moveTo(ePos.x, ePos.y)
                lineTo(ePos.x + teardropRadiusPx, ePos.y + teardropRadiusPx * 0.45f)
                lineTo(ePos.x, ePos.y + teardropRadiusPx * 1.4f)
                close()
            }
            drawPath(path = endDrop, color = handleColor)
            drawCircle(
                color = handleColor,
                radius = teardropRadiusPx,
                center = Offset(ePos.x + teardropRadiusPx * 0.72f, ePos.y + teardropRadiusPx * 1.15f)
            )
        }

        // Layer 2: Toolbar warna stabilo & aksi ringkas mengambang
        val topOfSelection = geometry.boundsTop
        val bottomOfSelection = geometry.boundsBottom
        val toolbarHeightEstimatePx = with(density) { if (showNoteEditor) 170.dp.toPx() else 68.dp.toPx() }
        val safeTopMarginPx = with(density) { 56.dp.toPx() }

        val placeAbove = topOfSelection - toolbarHeightEstimatePx > safeTopMarginPx
        val desiredY = if (placeAbove) {
            (topOfSelection - toolbarHeightEstimatePx - with(density) { 12.dp.toPx() }).roundToInt()
        } else {
            (bottomOfSelection + with(density) { 34.dp.toPx() })
                .coerceAtMost((viewportHeightPx - toolbarHeightEstimatePx - with(density) { 20.dp.toPx() }).coerceAtLeast(safeTopMarginPx))
                .roundToInt()
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (showNoteEditor) {
                        Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                    } else {
                        Modifier
                            .align(Alignment.TopCenter)
                            .offset { IntOffset(0, desiredY.coerceAtLeast(safeTopMarginPx.roundToInt())) }
                            .padding(horizontal = 20.dp)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = palette.surface,
                shadowElevation = 10.dp,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .border(0.75.dp, palette.divider, RoundedCornerShape(22.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // 4 warna stabilo — sekali ketuk langsung simpan sesuai rentang seret
                        HighlightColor.entries.forEach { hlColor ->
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(hlColor.color.copy(alpha = 0.92f))
                                    .border(1.dp, palette.divider, CircleShape)
                                    .clickable {
                                        onApplyHighlights(
                                            geometry.paragraphRanges,
                                            hlColor,
                                            noteText.trim().ifBlank { null }
                                        )
                                        onDismiss()
                                    }
                            )
                        }

                        // Pemisah vertikal tipis
                        Box(
                            modifier = Modifier
                                .size(width = 1.dp, height = 22.dp)
                                .background(palette.divider)
                        )

                        // Salin teks ke clipboard
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(palette.surfaceVariant)
                                .clickable {
                                    clipboardManager.setText(AnnotatedString(geometry.selectedText))
                                    onCopiedFeedback()
                                    onDismiss()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = strings.copyTextCd,
                                tint = palette.onBackground,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        // Tambah/ubah catatan pribadi
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (showNoteEditor) palette.accent.copy(alpha = 0.18f) else palette.surfaceVariant)
                                .clickable { showNoteEditor = !showNoteEditor },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EditNote,
                                contentDescription = strings.personalNoteCd,
                                tint = if (showNoteEditor) palette.accent else palette.onBackground,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Hapus stabilo jika menumpuk stabilo yang sudah ada
                        if (overlappingHighlight != null) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(palette.surfaceVariant)
                                    .clickable {
                                        onDeleteHighlight(overlappingHighlight)
                                        onDismiss()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = strings.deleteHighlightCd,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    if (showNoteEditor) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            placeholder = {
                                Text(
                                    text = strings.writeNoteHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.onSurfaceSecondary
                                )
                            },
                            singleLine = false,
                            maxLines = 3,
                            textStyle = MaterialTheme.typography.bodySmall.copy(color = palette.onBackground),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.accent,
                                unfocusedBorderColor = palette.divider,
                                cursorColor = palette.accent
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (overlappingHighlight != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = {
                                        onUpdateNote(overlappingHighlight.id, noteText.trim().ifBlank { null })
                                        onDismiss()
                                    }
                                ) {
                                    Text(
                                        text = strings.saveNoteButton,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.accent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
