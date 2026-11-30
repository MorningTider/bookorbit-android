package com.bookorbit.feature.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bookorbit.R

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun HomeFigures(
    ui: DashboardViewModel.UiState,
    style: com.bookorbit.core.settings.HomeFigureStyle =
        com.bookorbit.core.settings.HomeFigureStyle.TILES,
    onOpen: () -> Unit,
    onCustomize: () -> Unit,
) {
    Surface(
        Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .combinedClickable(onClick = onOpen, onLongClick = onCustomize),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = .85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (style == com.bookorbit.core.settings.HomeFigureStyle.WEEK) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Figure(
                            ui.weekSeconds?.let {
                                stringResource(R.string.home_week_time, it / 3600, (it % 3600) / 60)
                            } ?: "-",
                            stringResource(R.string.home_this_week),
                            Modifier.fillMaxWidth(),
                        )
                        Text(
                            ui.weekDays?.let {
                                stringResource(
                                    R.string.home_active_days,
                                    it.count { seconds -> seconds > 0 },
                                )
                            } ?: stringResource(R.string.home_stats_unavailable),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Box(Modifier.weight(1.7f)) { HomeWeekChart(ui.weekDays, style) }
                }
                HorizontalDivider()
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Figure(
                        ui.streak?.currentStreak?.toString() ?: "-",
                        stringResource(R.string.streak),
                        Modifier.weight(1f),
                    )
                    Figure(
                        ui.goal?.completedBooks?.toString() ?: "-",
                        ui.goal?.goalBooks?.let { stringResource(R.string.home_goal_of, it) }
                            ?: stringResource(R.string.no_goal_set),
                        Modifier.weight(1f),
                    )
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.ShowChart, null, Modifier.size(20.dp))
                    Text(
                        stringResource(R.string.home_your_reading),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f).padding(start = 8.dp),
                    )
                    Icon(
                        Icons.Default.ChevronRight,
                        null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (style != com.bookorbit.core.settings.HomeFigureStyle.TILES) {
                    HomeWeekChart(ui.weekDays, style)
                    HorizontalDivider()
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Figure(
                        ui.streak?.currentStreak?.toString() ?: "-",
                        stringResource(R.string.streak),
                        Modifier.weight(1f),
                    )
                    Figure(
                        ui.goal?.completedBooks?.toString() ?: "-",
                        ui.goal?.goalBooks?.let { stringResource(R.string.home_goal_of, it) }
                            ?: stringResource(R.string.no_goal_set),
                        Modifier.weight(1f),
                    )
                    Figure(
                        ui.weekSeconds?.let {
                            stringResource(R.string.home_week_time, it / 3600, (it % 3600) / 60)
                        } ?: "-",
                        stringResource(R.string.home_this_week),
                        Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun Figure(value: String, label: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HomeWeekChart(days: List<Long>?, style: com.bookorbit.core.settings.HomeFigureStyle) {
    if (days == null) {
        Text(
            stringResource(R.string.home_stats_unavailable),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val max = days.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        days.take(7).forEachIndexed { index, seconds ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.height(76.dp).fillMaxWidth(),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (style == com.bookorbit.core.settings.HomeFigureStyle.PAGES) {
                        val count =
                            if (seconds == 0L) 0
                            else (seconds.toDouble() / max * 10).toInt().coerceAtLeast(1)
                        Column(
                            Modifier.fillMaxWidth(.75f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            repeat(count) {
                                Box(
                                    Modifier.fillMaxWidth()
                                        .height(5.dp)
                                        .background(
                                            MaterialTheme.colorScheme.primary.copy(alpha = .55f)
                                        )
                                )
                            }
                        }
                    } else
                        Box(
                            Modifier.width(16.dp)
                                .height(
                                    (seconds.toDouble() / max * 72).toFloat().coerceAtLeast(3f).dp
                                )
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = .55f))
                        )
                }
                Text(
                    java.time.LocalDate.now()
                        .minusDays(6L - index)
                        .dayOfWeek
                        .getDisplayName(
                            java.time.format.TextStyle.NARROW,
                            java.util.Locale.getDefault(),
                        ),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}
