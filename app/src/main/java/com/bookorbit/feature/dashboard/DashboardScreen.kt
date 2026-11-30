package com.bookorbit.feature.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bookorbit.R
import com.bookorbit.ui.components.HorizontalBookScroller
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    userName: String,
    onOpenProfile: () -> Unit,
    onBookClick: (Int) -> Unit,
    onShortcut: (HomeShortcut) -> Unit = {},
    onResume: (HomeResume) -> Unit = {},
    vm: DashboardViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val options by vm.options.collectAsStateWithLifecycle()
    var customize by remember { mutableStateOf(false) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        if (!ui.loading) vm.refresh()
    }
    val current = ui.current.firstOrNull()
    val hero =
        current?.let {
            currentReadingCard(
                it,
                (ui.continueReading + ui.continueListening).firstOrNull { book ->
                    book.id == it.bookId
                },
            )
        } ?: ui.continueReading.firstOrNull() ?: ui.continueListening.firstOrNull()
    val empty = !ui.loading && hero == null && ui.recentlyAdded.isEmpty()
    PullToRefreshBox(
        isRefreshing = ui.loading,
        onRefresh = vm::refresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Row(
                Modifier.fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.home_greeting_user, greeting(), userName),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = .6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    IconButton(onClick = { customize = true }, modifier = Modifier.size(44.dp)) {
                        Icon(
                            Icons.Outlined.Tune,
                            stringResource(R.string.home_customize),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            if (options.shortcuts) HomeShortcuts(onShortcut)
            when {
                ui.error ->
                    Column(
                        Modifier.fillMaxWidth().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            stringResource(R.string.couldn_t_load_your_dashboard),
                            color = MaterialTheme.colorScheme.error,
                        )
                        Button(onClick = vm::refresh) { Text(stringResource(R.string.retry)) }
                    }
                empty ->
                    Text(
                        stringResource(R.string.nothing_here_yet_add_books),
                        modifier = Modifier.padding(32.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                else -> {
                    if (hero != null)
                        HomeHero(
                            hero,
                            current,
                            onOpen = { onBookClick(hero.id) },
                            onCustomize = { customize = true },
                            onResume = onResume,
                        )
                    if (
                        options.figures &&
                            (ui.streak != null || ui.goal != null || ui.weekSeconds != null)
                    )
                        HomeFigures(
                            ui,
                            onOpen = { onShortcut(HomeShortcut.STATS) },
                            onCustomize = { customize = true },
                        )
                    if (ui.continueReading.isNotEmpty())
                        HorizontalBookScroller(
                            stringResource(R.string.home_continue_reading),
                            ui.continueReading,
                            onBookClick,
                            compact = true,
                        )
                    if (ui.continueListening.isNotEmpty())
                        HorizontalBookScroller(
                            stringResource(R.string.continue_listening),
                            ui.continueListening,
                            onBookClick,
                            compact = true,
                        )
                    if (ui.recentlyAdded.isNotEmpty())
                        HorizontalBookScroller(
                            stringResource(R.string.recently_added),
                            ui.recentlyAdded,
                            onBookClick,
                            compact = true,
                        )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (customize)
        ModalBottomSheet(onDismissRequest = { customize = false }) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.home_customize),
                    style = MaterialTheme.typography.titleLarge,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.home_show_figures), modifier = Modifier.weight(1f))
                    Switch(checked = options.figures, onCheckedChange = vm::setFigures)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.home_show_shortcuts),
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = options.shortcuts, onCheckedChange = vm::setShortcuts)
                }
                TextButton(
                    onClick = {
                        customize = false
                        onOpenProfile()
                    }
                ) {
                    Text(stringResource(R.string.home_account_settings))
                }
            }
        }
}

@Composable
private fun greeting(): String =
    stringResource(
        when (LocalTime.now().hour) {
            in 5..11 -> R.string.home_good_morning
            in 12..17 -> R.string.home_good_afternoon
            else -> R.string.home_good_evening
        }
    )
