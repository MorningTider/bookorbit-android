package com.bookorbit.feature.downloads

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bookorbit.R
import com.bookorbit.core.model.BookDetail
import com.bookorbit.core.model.BookFiles

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadOptionsSheet(book: BookDetail, onConfirm: (List<Int>) -> Unit, onDismiss: () -> Unit) {
    val files = remember(book) { DownloadSelection.candidates(book) }
    val chapters = remember(book) { DownloadSelection.chapters(book) }
    var selected by
        rememberSaveable(book.id) {
            mutableStateOf(BookFiles.downloadableFiles(book).map { it.id })
        }
    var byChapter by rememberSaveable(book.id) { mutableStateOf(false) }
    val selectedSet = remember(selected) { selected.toSet() }
    fun toggle(ids: Set<Int>) {
        selected =
            if (selectedSet.containsAll(ids)) selected.filter { it !in ids }
            else (selected + ids).distinct()
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).padding(horizontal = 20.dp)) {
            Text(
                stringResource(R.string.download_choose_files),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                stringResource(R.string.download_keep_existing),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            if (chapters.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth()
                        .toggleable(
                            value = byChapter,
                            role = Role.Switch,
                            onValueChange = { byChapter = it },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Switch(checked = byChapter, onCheckedChange = null)
                    Text(
                        stringResource(R.string.download_by_chapter),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
                if (byChapter)
                    Text(
                        stringResource(R.string.download_audio_container),
                        style = MaterialTheme.typography.bodySmall,
                    )
            } else if (book.audioMetadata?.chapters?.isNotEmpty() == true) {
                Text(
                    stringResource(R.string.download_chapter_duration_missing),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Row {
                TextButton(onClick = { selected = files.map { it.id } }) {
                    Text(stringResource(R.string.download_select_all))
                }
                TextButton(onClick = { selected = emptyList() }) {
                    Text(stringResource(R.string.download_select_none))
                }
            }
            LazyColumn(Modifier.weight(1f, fill = false)) {
                if (byChapter)
                    itemsIndexed(chapters, key = { index, _ -> index }) { _, chapter ->
                        val checked = selectedSet.containsAll(chapter.fileIds)
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { toggle(chapter.fileIds) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = checked, onCheckedChange = null)
                            Text(
                                chapter.title,
                                modifier = Modifier.padding(start = 8.dp),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                else
                    itemsIndexed(files, key = { _, file -> file.id }) { index, file ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { toggle(setOf(file.id)) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = file.id in selectedSet, onCheckedChange = null)
                            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                                Text(
                                    file.filename
                                        ?: "${file.format?.uppercase().orEmpty()} ${index + 1}",
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                file.sizeBytes?.let {
                                    Text(
                                        android.text.format.Formatter.formatShortFileSize(
                                            androidx.compose.ui.platform.LocalContext.current,
                                            it,
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
            }
            Button(
                onClick = { onConfirm(selected) },
                enabled = selected.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            ) {
                Text(stringResource(R.string.download_selected_files, selected.size))
            }
        }
    }
}
