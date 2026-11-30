package com.bookorbit.feature.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bookorbit.R

@Composable
internal fun SearchBrowseContent(
    state: SearchBrowseViewModel.State,
    onSelect: (SearchBrowseKind, Int) -> Unit,
    onReset: () -> Unit,
    onBook: (Int) -> Unit,
    onGenre: (SearchGenre) -> Unit = {},
    onPage: (Int) -> Unit = {},
    onGenrePage: (Int) -> Unit = {},
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.selected == null && state.selectedGenre == null) {
            item {
                Text(
                    stringResource(R.string.search_browse),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            items(SearchBrowseKind.entries.chunked(2)) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { kind ->
                        OutlinedCard(
                            onClick = { onSelect(kind, 1) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text(
                                    stringResource(browseLabel(kind)),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                state.counts[kind]?.let {
                                    Text(stringResource(R.string.search_result_count, it))
                                }
                            }
                        }
                    }
                }
            }
            item {
                Text(stringResource(R.string.genres), style = MaterialTheme.typography.titleLarge)
            }
            items(state.genres.chunked(2)) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { genre ->
                        SuggestionChip(
                            onClick = { onGenre(genre) },
                            label = { Text("${genre.name} · ${genre.bookCount}") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(
                        onClick = { onGenrePage(state.genrePage - 1) },
                        enabled = !state.loading && state.genrePage > 0,
                    ) {
                        Text(stringResource(R.string.requests_previous))
                    }
                    Text(
                        stringResource(
                            R.string.requests_page,
                            state.genrePage + 1,
                            state.genreTotal,
                        )
                    )
                    TextButton(
                        onClick = { onGenrePage(state.genrePage + 1) },
                        enabled =
                            !state.loading && (state.genrePage.toLong() + 1) * 30 < state.genreTotal,
                    ) {
                        Text(stringResource(R.string.requests_next))
                    }
                }
            }
            if (state.genresFailed)
                item {
                    TextButton(onClick = { onGenrePage(state.genrePage) }) {
                        Text(stringResource(R.string.retry))
                    }
                }
        } else {
            item { TextButton(onClick = onReset) { Text(stringResource(R.string.search_browse)) } }
            item {
                Text(
                    state.selectedGenre?.name
                        ?: stringResource(browseLabel(requireNotNull(state.selected))),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            items(state.items, key = { it.id }) { book ->
                ListItem(
                    headlineContent = {
                        Text(book.title ?: stringResource(R.string.fallback_untitled))
                    },
                    supportingContent = { Text(book.authors.joinToString(", ")) },
                    modifier = Modifier.clickable { onBook(book.id) },
                )
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(
                        onClick = { onPage(state.page - 1) },
                        enabled = !state.loading && state.page > 1,
                    ) {
                        Text(stringResource(R.string.requests_previous))
                    }
                    Text(stringResource(R.string.requests_page, state.page, state.total))
                    TextButton(
                        onClick = { onPage(state.page + 1) },
                        enabled = !state.loading && state.page.toLong() * 30 < state.total,
                    ) {
                        Text(stringResource(R.string.requests_next))
                    }
                }
            }
        }
        if (state.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (
            state.failed ||
                state.selected == null && !state.loading && state.counts.values.any { it == null }
        )
            item {
                TextButton(
                    onClick = {
                        if (state.selected != null || state.selectedGenre != null)
                            onPage(state.page)
                        else onReset()
                    }
                ) {
                    Text(stringResource(R.string.retry))
                }
            }
    }
}

internal fun browseLabel(kind: SearchBrowseKind) =
    when (kind) {
        SearchBrowseKind.READING -> R.string.status_reading
        SearchBrowseKind.FINISHED -> R.string.status_read
        SearchBrowseKind.AUDIO -> R.string.auto_audiobooks
        SearchBrowseKind.COMICS -> R.string.search_comics
    }
