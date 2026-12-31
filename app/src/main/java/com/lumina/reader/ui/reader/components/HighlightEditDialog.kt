package com.lumina.reader.ui.reader.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.lumina.reader.data.local.entity.HighlightEntity
import com.lumina.reader.ui.theme.HighlightColor
import com.lumina.reader.ui.i18n.LocalStrings
import com.lumina.reader.ui.theme.LocalReaderPalette

@Composable
fun HighlightEditDialog(
    highlight: HighlightEntity,
    onColorChange: (HighlightColor) -> Unit,
    onSaveNote: (String?) -> Unit,
    onDelete: () -> Unit,
    onCopiedFeedback: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalReaderPalette.current
    val strings = LocalStrings.current
    val clipboardManager = LocalClipboardManager.current
    var activeColor by remember(highlight.id, highlight.colorName) {
        mutableStateOf(
            runCatching { HighlightColor.valueOf(highlight.colorName) }
                .getOrDefault(HighlightColor.AMBER)
        )
    }
    var noteDraft by remember(highlight.id, highlight.note) {
        mutableStateOf(highlight.note.orEmpty())
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = palette.surface,
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier
                    .border(0.75.dp, palette.divider, RoundedCornerShape(22.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.editHighlightTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onBackground
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(highlight.selectedText))
                                onCopiedFeedback()
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = strings.copyQuoteCd,
                                tint = palette.onSurfaceSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                onDelete()
                                onDismiss()
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = strings.deleteHighlightDialogCd,
                                tint = Color(0xFFD14B4B),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                // Pratinjau kutipan dengan strip warna stabilo aktif
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.surfaceVariant.copy(alpha = 0.6f))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(36.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(activeColor.swatch)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "“${highlight.selectedText}”",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onBackground,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Pilih warna stabilo
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HighlightColor.entries.forEach { hlColor ->
                        val selected = hlColor == activeColor
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(hlColor.swatch)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) palette.onBackground else Color.Black.copy(alpha = 0.14f),
                                    shape = CircleShape
                                )
                                .clickable {
                                    activeColor = hlColor
                                    onColorChange(hlColor)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = strings.activeColorCd,
                                    tint = Color(0xFF1F1F1F),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Kolom catatan
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    placeholder = {
                        Text(
                            text = strings.addNotePlaceholder,
                            color = palette.onSurfaceSecondary
                        )
                    },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.divider,
                        focusedTextColor = palette.onBackground,
                        unfocusedTextColor = palette.onBackground,
                        cursorColor = palette.accent
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(strings.closeButton, color = palette.onSurfaceSecondary)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Button(
                        onClick = {
                            onSaveNote(noteDraft.trim().ifBlank { null })
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(strings.saveButton)
                    }
                }
            }
        }
    }
}
