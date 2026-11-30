package com.bookorbit.feature.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import coil.compose.AsyncImage
import com.bookorbit.R
import com.bookorbit.core.db.DownloadListItem
import com.bookorbit.core.storage.LocalRef
import com.bookorbit.core.storage.toUri

@Composable
fun DownloadsScreen(onBookClick: (Int) -> Unit, vm: DownloadsViewModel = hiltViewModel()) {
    val downloads = vm.downloads.collectAsLazyPagingItems()
    val suggestions by vm.suggestions.collectAsStateWithLifecycle()
    LaunchedEffect(vm) { vm.refreshSuggestions() }
    var pendingDelete by remember { mutableStateOf<DownloadListItem?>(null) }
    pendingDelete?.let { selected ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.delete)) },
            text = {
                Text(
                    stringResource(
                        R.string.download_delete_confirmation,
                        selected.title ?: stringResource(R.string.fallback_untitled),
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.delete(selected.bookId)
                        pendingDelete = null
                    }
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    val filter by vm.filter.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        LazyRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            items(4) { index ->
                FilterChip(
                    selected = filter == index,
                    onClick = { vm.filter(index) },
                    label = {
                        Text(
                            stringResource(
                                listOf(
                                    R.string.download_filter_all,
                                    R.string.download_filter_books,
                                    R.string.download_filter_audio,
                                    R.string.download_filter_failed,
                                )[index]
                            )
                        )
                    },
                )
            }
        }
        if (suggestions.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (suggestions.failed && downloads.itemCount > 0)
            TextButton(onClick = vm::refreshSuggestions) { Text(stringResource(R.string.retry)) }
        if (downloads.itemCount == 0) {
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                item {
                    when (downloads.loadState.refresh) {
                        is LoadState.Loading -> CircularProgressIndicator()
                        is LoadState.Error ->
                            TextButton(onClick = { downloads.retry() }) {
                                Text(stringResource(R.string.retry))
                            }
                        else ->
                            Text(
                                stringResource(R.string.no_downloads_yet),
                                modifier = Modifier.padding(vertical = 24.dp),
                            )
                    }
                }
                if (filter == 0) {
                    item {
                        Text(
                            stringResource(R.string.download_suggested),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    if (suggestions.loading)
                        item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                    if (suggestions.failed)
                        item {
                            TextButton(onClick = vm::refreshSuggestions) {
                                Text(stringResource(R.string.retry))
                            }
                        }
                    if (suggestions.books.isNotEmpty())
                        item {
                            TextButton(
                                onClick = {
                                    vm.downloadSuggestions(suggestions.books.map { it.id })
                                },
                                enabled = !suggestions.busy,
                            ) {
                                Text(stringResource(R.string.download_all_suggested))
                            }
                        }
                    items(suggestions.books.size, key = { suggestions.books[it].id }) { index ->
                        val book = suggestions.books[index]
                        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                            Text(
                                book.title ?: stringResource(R.string.fallback_untitled),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                book.authors.joinToString(", "),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            val selectedFiles =
                                com.bookorbit.core.model.BookFiles.downloadableFiles(book.files)
                            val known =
                                selectedFiles.isNotEmpty() &&
                                    selectedFiles.all { it.sizeBytes != null && it.sizeBytes >= 0 }
                            Text(
                                if (known)
                                    stringResource(
                                        R.string.download_estimated_size,
                                        android.text.format.Formatter.formatFileSize(
                                            androidx.compose.ui.platform.LocalContext.current,
                                            selectedFiles.fold(0L) { total, file ->
                                                total +
                                                    (file.sizeBytes ?: 0).coerceIn(
                                                        0,
                                                        Long.MAX_VALUE - total,
                                                    )
                                            },
                                        ),
                                    )
                                else stringResource(R.string.download_size_unknown),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            TextButton(
                                onClick = { vm.downloadSuggestions(listOf(book.id)) },
                                enabled = !suggestions.busy,
                            ) {
                                Text(stringResource(R.string.download))
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(count = downloads.itemCount, key = downloads.itemKey { it.bookId }) { index ->
                    val item = downloads[index] ?: return@items
                    Row(
                        modifier =
                            Modifier.fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(
                                    MaterialTheme.colorScheme.surfaceContainer.copy(alpha = .75f)
                                )
                                .clickable { onBookClick(item.bookId) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val coverModel = item.coverLocalPath?.let { LocalRef.parse(it).toUri() }
                        AsyncImage(
                            model = coverModel,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier =
                                Modifier.size(width = 48.dp, height = 72.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                        )
                        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(
                                item.title ?: stringResource(R.string.fallback_untitled),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                item.authors.ifBlank { item.format?.uppercase() ?: "" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (item.status == DownloadStatus.COMPLETE_FALLBACK.name) {
                                Text(
                                    stringResource(R.string.saved_to_app_storage_chosen),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (item.status == DownloadStatus.DOWNLOADING.name) {
                                LinearProgressIndicator(
                                    progress = { item.progress },
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                )
                            }
                            if (item.status == DownloadStatus.FAILED.name) {
                                Text(
                                    item.lastError ?: stringResource(R.string.download_failed),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                androidx.compose.material3.TextButton(
                                    onClick = { vm.retry(item.bookId) },
                                    contentPadding =
                                        androidx.compose.foundation.layout.PaddingValues(0.dp),
                                ) {
                                    Text(stringResource(R.string.retry))
                                }
                            }
                        }
                        IconButton(onClick = { pendingDelete = item }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.delete),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    HorizontalDivider()
                }
                item {
                    when (downloads.loadState.append) {
                        is LoadState.Loading ->
                            Box(
                                Modifier.fillMaxWidth().padding(16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        is LoadState.Error ->
                            TextButton(onClick = { downloads.retry() }) {
                                Text(stringResource(R.string.couldn_t_load_more_retry))
                            }
                        else -> Unit
                    }
                }
            }
        }
    }
}
