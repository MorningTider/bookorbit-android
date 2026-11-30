package com.bookorbit.feature.bookdetail

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bookorbit.R
import com.bookorbit.core.model.BookDetail

@Composable
internal fun BookEmailSheet(
    book: BookDetail,
    onDismiss: () -> Unit,
    vm: BookEmailViewModel = hiltViewModel(),
) {
    val state by vm.ui.collectAsStateWithLifecycle()
    DisposableEffect(book.id) {
        vm.open(book)
        onDispose { vm.close() }
    }
    AlertDialog(
        onDismissRequest = { if (!state.busy) onDismiss() },
        title = { Text(stringResource(R.string.detail_email_book)) },
        text = {
            Column(
                Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(book.title.orEmpty())
                if (state.loading || state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (state.failed && state.recipients.isEmpty())
                    TextButton(onClick = { vm.open(book) }) { Text(stringResource(R.string.retry)) }
                if (state.failed)
                    Text(
                        stringResource(R.string.email_book_failed),
                        color = MaterialTheme.colorScheme.error,
                    )
                if (state.queued != null)
                    Text(stringResource(R.string.email_book_queued, state.queued!!))
                else {
                    if (!state.loading && state.recipients.isEmpty())
                        Text(stringResource(R.string.email_book_no_recipients))
                    state.recipients.forEach { recipient ->
                        Row(
                            Modifier.fillMaxWidth()
                                .toggleable(
                                    recipient.id in state.selected,
                                    enabled = !state.busy,
                                    role = Role.Checkbox,
                                    onValueChange = { vm.toggle(recipient.id) },
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(recipient.id in state.selected, null)
                            Column {
                                Text(recipient.name)
                                Text(recipient.email, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(state.fileId == null, { vm.file(null) }, enabled = !state.busy)
                        Text(stringResource(R.string.email_book_auto_file))
                    }
                    emailBookFiles(book).forEach { file ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                state.fileId == file.id,
                                { vm.file(file.id) },
                                enabled = !state.busy,
                            )
                            Text(file.filename ?: file.format.orEmpty())
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (state.queued == null)
                TextButton(
                    onClick = vm::send,
                    enabled = !state.loading && !state.busy && state.selected.isNotEmpty(),
                ) {
                    Text(stringResource(R.string.email_book_send))
                }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.busy) {
                Text(stringResource(if (state.queued != null) R.string.close else R.string.cancel))
            }
        },
    )
}
