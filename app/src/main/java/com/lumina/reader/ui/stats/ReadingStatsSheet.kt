package com.lumina.reader.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import com.lumina.reader.data.local.entity.BookEntity
import com.lumina.reader.ui.theme.LiterataFontFamily
import com.lumina.reader.ui.i18n.LocalStrings
import com.lumina.reader.ui.theme.LocalReaderPalette
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingStatsSheet(
    stats: ReadingStatsSummary,
    books: List<BookEntity>,
    onDismiss: () -> Unit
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
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = strings.readingStatsTitle,
                style = MaterialTheme.typography.titleLarge,
                color = palette.onBackground
            )

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatMetricCard(
                    label = strings.totalReadingTimeLabel,
                    value = strings.formatDuration(stats.totalReadingSeconds),
                    modifier = Modifier.weight(1f)
                )
                StatMetricCard(
                    label = strings.dailyStreakLabel,
                    value = strings.daysCount(stats.currentStreakDays),
                    modifier = Modifier.weight(1f)
                )
            }

            if (books.isNotEmpty()) {
                Spacer(modifier = Modifier.height(22.dp))
                Text(
                    text = strings.estimatedTimeLeftHeading,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.onSurfaceSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(books.take(6), key = { it.id }) { book ->
                        val minutesLeft = ReadingStatsCalculator.estimateRemainingMinutes(
                            estimatedTotalWords = book.estimatedTotalWords,
                            progressPercent = book.progressPercent
                        )
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = book.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = palette.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = strings.percentFinished(book.progressPercent.roundToInt()),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.onSurfaceSecondary
                                    )
                                }
                                Text(
                                    text = strings.formatRemainingMinutes(minutesLeft),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.accent
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = palette.divider)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalReaderPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surfaceVariant)
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Text(
            text = value,
            fontFamily = LiterataFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            color = palette.onBackground
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.onSurfaceSecondary
        )
    }
}
