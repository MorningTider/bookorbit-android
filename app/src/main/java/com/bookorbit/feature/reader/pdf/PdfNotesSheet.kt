package com.bookorbit.feature.reader.pdf

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bookorbit.R
import com.bookorbit.core.model.BookAnnotation

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun PdfNotesSheet(
    ui: PdfReaderViewModel.UiState,
    vm: PdfReaderViewModel,
    onDismiss: () -> Unit,
) {
    var editing by remember { mutableStateOf<BookAnnotation?>(null) }
    var deleting by remember { mutableStateOf<BookAnnotation?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text(
                    stringResource(R.string.pdf_notes),
                    style = MaterialTheme.typography.titleLarge,
                )
                Button(onClick = vm::addBookmark) {
                    Text(stringResource(R.string.pdf_bookmark_page))
                }
                if (ui.noteError)
                    Text(
                        stringResource(R.string.pdf_notes_error),
                        color = MaterialTheme.colorScheme.error,
                    )
            }
            items(ui.bookmarks, key = { "bookmark-${it.id}" }) { bookmark ->
                Row {
                    TextButton(
                        onClick = {
                            vm.jumpBookmark(bookmark)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(bookmark.title)
                    }
                    TextButton(onClick = { vm.deleteBookmark(bookmark.id) }) {
                        Text(stringResource(R.string.delete))
                    }
                }
            }
            items(ui.annotations, key = { "annotation-${it.id}" }) { annotation ->
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            stringResource(R.string.pdf_note_page, (annotation.pdf?.page ?: 0) + 1)
                        )
                        Text(annotation.note ?: annotation.text)
                        FlowRow {
                            TextButton(
                                onClick = {
                                    annotation.pdf?.page?.let(vm::jumpTo)
                                    onDismiss()
                                }
                            ) {
                                Text(stringResource(R.string.pdf_note_jump))
                            }
                            TextButton(onClick = { editing = annotation }) {
                                Text(stringResource(R.string.pdf_note_edit))
                            }
                            TextButton(onClick = { deleting = annotation }) {
                                Text(stringResource(R.string.delete))
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(32.dp)) }
        }
    }
    editing?.let { annotation ->
        PdfAnnotationDialog(
            initialNote = annotation.note.orEmpty(),
            initialColor = annotation.color,
            onSave = { note, color ->
                vm.editNote(annotation.id, note)
                vm.recolorAnnotation(annotation.id, color)
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
    deleting?.let { annotation ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.delete)) },
            text = { Text(stringResource(R.string.pdf_delete_note_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteAnnotation(annotation.id)
                        deleting = null
                    }
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PdfAnnotationDialog(
    initialNote: String = "",
    initialColor: String = "#FACC15",
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var note by remember { mutableStateOf(initialNote) }
    var color by remember { mutableStateOf(initialColor) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pdf_annotate)) },
        text = {
            Column {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.pdf_note_edit)) },
                    minLines = 3,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("#FACC15", "#4ADE80", "#38BDF8", "#F472B6").forEachIndexed { index, value
                        ->
                        FilterChip(
                            selected = color.equals(value, true),
                            onClick = { color = value },
                            label = {
                                Text(
                                    stringResource(
                                        listOf(
                                            R.string.pdf_color_yellow,
                                            R.string.pdf_color_green,
                                            R.string.pdf_color_blue,
                                            R.string.pdf_color_pink,
                                        )[index]
                                    )
                                )
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(note, color) }) {
                Text(stringResource(R.string.pdf_note_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
