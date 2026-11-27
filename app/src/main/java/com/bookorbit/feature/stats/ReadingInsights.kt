package com.bookorbit.feature.stats

import com.bookorbit.core.model.UserDailyReading
import java.time.LocalDate

data class YearInsights(
    val year: Int,
    val totalSeconds: Long,
    val activeDays: Int,
    val longestStreak: Int,
    val bestDay: LocalDate?,
    val bestDaySeconds: Long,
    val monthlySeconds: List<Long>,
)

fun yearInsights(rows: Map<LocalDate, Long>, year: Int): YearInsights {
    val days = rows.filterKeys { it.year == year }.mapValues { it.value.coerceAtLeast(0) }
    var streak = 0
    var longest = 0
    var date = LocalDate.of(year, 1, 1)
    while (date.year == year) {
        streak = if ((days[date] ?: 0) > 0) streak + 1 else 0
        longest = maxOf(longest, streak)
        date = date.plusDays(1)
    }
    val best = days.filterValues { it > 0 }.maxByOrNull { it.value }
    return YearInsights(
        year,
        days.values.sum(),
        days.count { it.value > 0 },
        longest,
        best?.key,
        best?.value ?: 0,
        (1..12).map { month -> days.filterKeys { it.monthValue == month }.values.sum() },
    )
}

fun insightDays(rows: List<UserDailyReading>, today: LocalDate, days: Int): Map<LocalDate, Long> {
    val first = today.minusDays(days.coerceIn(1, 732).toLong() - 1)
    return rows
        .mapNotNull { row ->
            runCatching { LocalDate.parse(row.day.take(10)) }
                .getOrNull()
                ?.takeIf { it in first..today }
                ?.let { it to row.readingSeconds.coerceAtLeast(0) }
        }
        .groupBy({ it.first }, { it.second })
        .mapValues { it.value.sum() }
}
