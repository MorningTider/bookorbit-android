package com.bookorbit.feature.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bookorbit.R
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun InsightsPanel(ui: StatsViewModel.UiState) {
    var year by remember { mutableIntStateOf(LocalDate.now().year) }
    var month by remember { mutableStateOf(YearMonth.now()) }
    var day by remember { mutableStateOf<LocalDate?>(null) }
    var showAchievements by remember { mutableStateOf(false) }
    val review = remember(ui.history, year) { yearInsights(ui.history, year) }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.insights_review), style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(LocalDate.now().year - 1, LocalDate.now().year).forEach { y ->
                FilterChip(
                    selected = year == y,
                    onClick = {
                        year = y
                        month = YearMonth.of(y, minOf(month.monthValue, 12))
                    },
                    label = { Text(y.toString()) },
                )
            }
        }
        if (ui.historyAvailable) {
            Text(
                stringResource(
                    R.string.insights_year_summary,
                    review.totalSeconds / 60,
                    review.activeDays,
                    review.longestStreak,
                )
            )
            if (ui.completions != null)
                Text(
                    stringResource(
                        R.string.insights_completed,
                        ui.completions?.filter { it.year == year }?.sumOf { it.count } ?: 0,
                    )
                )
            review.bestDay?.let {
                Text(
                    stringResource(
                        R.string.insights_best_day,
                        it.format(
                            DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)
                        ),
                        review.bestDaySeconds / 60,
                    )
                )
            }
            Text(
                stringResource(
                    R.string.insights_active_average,
                    if (review.activeDays > 0) review.totalSeconds / 60 / review.activeDays else 0,
                )
            )
            Text(
                stringResource(R.string.insights_monthly),
                style = MaterialTheme.typography.titleMedium,
            )
            review.monthlySeconds.forEachIndexed { i, seconds ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text((i + 1).toString(), Modifier.width(28.dp))
                    LinearProgressIndicator(
                        progress = {
                            seconds.toFloat() /
                                (review.monthlySeconds.maxOrNull() ?: 1).coerceAtLeast(1)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        stringResource(R.string.insights_minutes, seconds / 60),
                        Modifier.widthIn(min = 56.dp),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            Text(
                stringResource(R.string.insights_calendar),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                month.format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale.getDefault())),
                style = MaterialTheme.typography.titleMedium,
            )
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                (1..12).forEach { m ->
                    FilterChip(
                        selected = month.monthValue == m,
                        onClick = { month = YearMonth.of(year, m) },
                        label = {
                            Text(
                                java.time.Month.of(m)
                                    .getDisplayName(TextStyle.SHORT, Locale.getDefault())
                            )
                        },
                    )
                }
            }
            Row(Modifier.fillMaxWidth()) {
                (1..7).forEach { weekday ->
                    Text(
                        java.time.DayOfWeek.of(weekday)
                            .getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                    )
                }
            }
            val offset = month.atDay(1).dayOfWeek.value - 1
            val cells =
                List<LocalDate?>(offset) { null } + (1..month.lengthOfMonth()).map(month::atDay)
            cells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    (0..6).forEach { i ->
                        val date = week.getOrNull(i)
                        val seconds = ui.history[date] ?: 0
                        Box(
                            Modifier.weight(1f)
                                .heightIn(min = 44.dp)
                                .background(
                                    if (seconds > 0) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainer,
                                    MaterialTheme.shapes.small,
                                )
                                .clickable(enabled = date != null) { day = date }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(date?.dayOfMonth?.toString().orEmpty())
                        }
                    }
                }
            }
        } else Text(stringResource(R.string.insights_history_unavailable))
        ui.achievements?.let { catalogue ->
            OutlinedButton(
                onClick = { showAchievements = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    stringResource(
                        R.string.insights_achievements,
                        catalogue.totalEarned,
                        catalogue.totalAvailable,
                    )
                )
            }
        }
            ?: Text(
                stringResource(R.string.insights_achievements_unavailable),
                style = MaterialTheme.typography.bodySmall,
            )
    }
    day?.let { selected ->
        AlertDialog(
            onDismissRequest = { day = null },
            title = { Text(selected.toString()) },
            text = {
                Text(stringResource(R.string.insights_minutes, (ui.history[selected] ?: 0) / 60))
            },
            confirmButton = {
                TextButton(onClick = { day = null }) { Text(stringResource(R.string.close)) }
            },
        )
    }
    if (showAchievements)
        AlertDialog(
            onDismissRequest = { showAchievements = false },
            title = { Text(stringResource(R.string.insights_achievements_title)) },
            text = {
                LazyColumn(
                    Modifier.heightIn(max = 480.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ui.achievements?.categories?.forEach { category ->
                        item(key = category.key) {
                            Text(category.label, style = MaterialTheme.typography.titleMedium)
                        }
                        items(category.achievements, key = { it.key }) { entry ->
                            Column {
                                Text((if (entry.earned) "✓ " else "") + entry.name)
                                Text(entry.description, style = MaterialTheme.typography.bodySmall)
                                val threshold = entry.threshold
                                if (!entry.earned && threshold != null && threshold > 0)
                                    LinearProgressIndicator(
                                        progress = {
                                            ((entry.currentProgress ?: 0.0) / threshold)
                                                .coerceIn(0.0, 1.0)
                                                .toFloat()
                                        },
                                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                    )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAchievements = false }) {
                    Text(stringResource(R.string.close))
                }
            },
        )
}
