package com.lumina.reader.ui.stats

import java.time.LocalDate
import kotlin.math.roundToInt

data class ReadingStatsSummary(
    val totalReadingSeconds: Long = 0L,
    val currentStreakDays: Int = 0
)

object ReadingStatsCalculator {

    private const val DEFAULT_WORDS_PER_MINUTE = 220f

    fun calculateStreakDays(
        activeEpochDaysDesc: List<Long>,
        todayEpochDay: Long = LocalDate.now().toEpochDay()
    ): Int {
        if (activeEpochDaysDesc.isEmpty()) return 0
        val uniqueDays = activeEpochDaysDesc.distinct().sortedDescending()
        val latest = uniqueDays.first()
        if (latest < todayEpochDay - 1L) return 0

        var streak = 0
        var expected = latest
        for (day in uniqueDays) {
            if (day == expected) {
                streak++
                expected--
            } else if (day < expected) {
                break
            }
        }
        return streak
    }

    fun estimateRemainingMinutes(
        estimatedTotalWords: Int,
        progressPercent: Float
    ): Int {
        if (estimatedTotalWords <= 0) return 0
        val remainingFraction = (1f - (progressPercent.coerceIn(0f, 100f) / 100f))
        if (remainingFraction <= 0.005f) return 0
        val remainingWords = estimatedTotalWords * remainingFraction
        return (remainingWords / DEFAULT_WORDS_PER_MINUTE).roundToInt().coerceAtLeast(1)
    }

    fun estimateChapterRemainingMinutes(
        chapterWordCount: Int,
        remainingFraction: Float
    ): Int {
        if (chapterWordCount <= 0) return 0
        val clamped = remainingFraction.coerceIn(0f, 1f)
        if (clamped <= 0.01f) return 0
        val remainingWords = chapterWordCount * clamped
        return (remainingWords / DEFAULT_WORDS_PER_MINUTE).roundToInt().coerceAtLeast(1)
    }

    fun formatChapterRemainingShort(minutes: Int): String {
        if (minutes <= 0) return "Akhir bab"
        val hours = minutes / 60
        val mins = minutes % 60
        return when {
            hours > 0 && mins > 0 -> "~${hours}j ${mins}m bab"
            hours > 0 -> "~${hours}j bab"
            else -> "~${mins}m bab"
        }
    }

    fun formatDuration(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        return when {
            hours > 0L && minutes > 0L -> "${hours}j ${minutes}m"
            hours > 0L -> "${hours}j"
            minutes > 0L -> "${minutes}m"
            safe > 0L -> "< 1m"
            else -> "0m"
        }
    }

    fun formatRemainingMinutes(minutes: Int): String {
        if (minutes <= 0) return "Selesai"
        val hours = minutes / 60
        val mins = minutes % 60
        return when {
            hours > 0 && mins > 0 -> "~${hours}j ${mins}m tersisa"
            hours > 0 -> "~${hours}j tersisa"
            else -> "~${mins}m tersisa"
        }
    }
}
