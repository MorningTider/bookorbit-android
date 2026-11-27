package com.bookorbit.feature.stats

import com.bookorbit.core.model.UserDailyReading
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ReadingInsightsTest {
    @Test
    fun `calendar excludes invalid future and out of range days and combines duplicates`() {
        val today = LocalDate.of(2026, 11, 28)
        val rows =
            listOf(
                UserDailyReading("2026-11-28", 60),
                UserDailyReading("2026-11-28T01:00:00Z", 120),
                UserDailyReading("2026-11-29", 400),
                UserDailyReading("bad", 90),
                UserDailyReading("2026-11-27", -20),
                UserDailyReading("2025-01-01", 999),
            )
        assertEquals(mapOf(today to 180L, today.minusDays(1) to 0L), insightDays(rows, today, 30))
    }

    @Test
    fun `review counts actual active days and leap year streaks without leaking other years`() {
        val history =
            mapOf(
                LocalDate.of(2024, 2, 28) to 60L,
                LocalDate.of(2024, 2, 29) to 120L,
                LocalDate.of(2024, 3, 1) to 180L,
                LocalDate.of(2024, 3, 3) to 0L,
                LocalDate.of(2025, 1, 1) to 9000L,
            )
        val review = yearInsights(history, 2024)
        assertEquals(360L, review.totalSeconds)
        assertEquals(3, review.activeDays)
        assertEquals(3, review.longestStreak)
        assertEquals(180L, review.monthlySeconds[1])
        assertEquals(180L, review.monthlySeconds[2])
        assertEquals(LocalDate.of(2024, 3, 1), review.bestDay)
    }

    @Test
    fun `empty review is stable`() {
        val review = yearInsights(emptyMap(), 2026)
        assertEquals(0L, review.totalSeconds)
        assertNull(review.bestDay)
        assertEquals(12, review.monthlySeconds.size)
    }
}
