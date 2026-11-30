package com.bookorbit.feature.requests

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bookorbit.R

@Composable
internal fun RequestDiscoveryContent(
    state: RequestDiscoveryViewModel.State,
    busy: Boolean,
    onQuery: (String) -> Unit,
    onProvider: (String) -> Unit,
    onAudio: (Boolean) -> Unit,
    onSearch: () -> Unit,
    onReload: () -> Unit,
    onChoose: (RequestCandidate, Boolean) -> Unit,
    onBook: (Int) -> Unit,
    onMine: () -> Unit,
    onBoth: () -> Unit = {},
    onAuthor: (String) -> Unit = {},
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            state.query,
            onQuery,
            label = { Text(stringResource(R.string.requests_find_query)) },
            singleLine = true,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            state.author,
            onAuthor,
            label = { Text(stringResource(R.string.requests_find_author)) },
            singleLine = true,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        )
        RequestBarcodeButton(enabled = !busy && !state.loading, onIsbn = onQuery)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.providers, key = { it.key }) { provider ->
                FilterChip(
                    state.provider == provider.key,
                    { onProvider(provider.key) },
                    label = { Text(provider.label) },
                    enabled = !busy,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                !state.audio && !state.both,
                { onAudio(false) },
                label = { Text(stringResource(R.string.requests_ebook)) },
                enabled = !busy,
            )
            FilterChip(
                state.audio && !state.both,
                { onAudio(true) },
                label = { Text(stringResource(R.string.requests_audio)) },
                enabled = !busy,
            )
        }
        FilterChip(
            state.both,
            onBoth,
            label = { Text(stringResource(R.string.requests_media_all)) },
            enabled = !busy,
        )
        Button(
            onSearch,
            enabled =
                !busy &&
                    !state.loading &&
                    (state.query.isNotBlank() || state.author.isNotBlank()) &&
                    state.provider != null,
        ) {
            Text(stringResource(R.string.requests_find_search))
        }
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.failed || state.providers.isEmpty() && !state.loading) {
            Text(
                stringResource(R.string.requests_find_failed),
                color = MaterialTheme.colorScheme.error,
            )
            TextButton(onReload, enabled = !busy && !state.loading) {
                Text(stringResource(R.string.retry))
            }
        }
        if (state.incomplete)
            Text(
                stringResource(R.string.requests_find_incomplete),
                color = MaterialTheme.colorScheme.error,
            )
        if (state.availabilityFailed)
            Text(
                stringResource(R.string.requests_find_unverified),
                color = MaterialTheme.colorScheme.error,
            )
        if (state.searched && !state.loading && !state.failed && state.rows.isEmpty())
            Text(stringResource(R.string.requests_find_empty))
        state.rows.forEach { row ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(row.candidate.title, style = MaterialTheme.typography.titleMedium)
                    if (state.both)
                        Text(
                            stringResource(
                                if (row.audio) R.string.requests_audio else R.string.requests_ebook
                            ),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    if (row.candidate.authors.isNotEmpty())
                        Text(row.candidate.authors.joinToString(", "))
                    listOfNotNull(
                            row.candidate.publisher,
                            row.candidate.publishedYear?.toString(),
                            row.candidate.isbn13 ?: row.candidate.isbn10,
                        )
                        .takeIf { it.isNotEmpty() }
                        ?.let {
                            Text(it.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                        }
                    Text(
                        state.providers.firstOrNull { it.key == row.candidate.provider }?.label
                            ?: row.candidate.provider,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    val availability = row.availability
                    if (availability?.ownedBookId != null) {
                        Text(stringResource(R.string.requests_find_owned))
                        TextButton({ onBook(availability.ownedBookId) }) {
                            Text(stringResource(R.string.requests_open_book))
                        }
                    } else if (availability?.alreadySubscribed == true) {
                        Text(stringResource(R.string.requests_find_following))
                        TextButton(onMine) { Text(stringResource(R.string.requests_mine)) }
                    } else {
                        if (availability?.existingRequestId != null)
                            Text(stringResource(R.string.requests_find_existing))
                        if (availability == null && !state.loading)
                            Text(
                                stringResource(R.string.requests_find_unverified),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        TextButton(
                            { onChoose(row.candidate, row.audio) },
                            modifier =
                                Modifier.testTag(
                                    "request-choose-${row.audio}-${row.candidate.providerId}"
                                ),
                            enabled = !busy && !state.loading,
                        ) {
                            Text(stringResource(R.string.requests_find_choose))
                        }
                    }
                }
            }
        }
        Text(stringResource(R.string.requests_manual), style = MaterialTheme.typography.titleMedium)
    }
}
