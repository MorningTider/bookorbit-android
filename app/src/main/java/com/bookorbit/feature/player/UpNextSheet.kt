package com.bookorbit.feature.player

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bookorbit.R

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun UpNextSheet(queue: UpNextState, vm: PlayerViewModel, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(Modifier.fillMaxWidth().padding(20.dp)) {
            item {
                Text(
                    stringResource(R.string.up_next_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Row {
                    Text(stringResource(R.string.up_next_series), modifier = Modifier.weight(1f))
                    Switch(checked = queue.autoSeries, onCheckedChange = vm::setAutoSeries)
                }
                if (queue.books.isEmpty()) Text(stringResource(R.string.up_next_empty))
            }
            itemsIndexed(queue.books, key = { _, book -> book.id }) { index, book ->
                OutlinedCard(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(book.title)
                        FlowRow {
                            TextButton(
                                onClick = {
                                    vm.loadAndPlay(book.id)
                                    onDismiss()
                                }
                            ) {
                                Text(stringResource(R.string.read_along_play))
                            }
                            TextButton(
                                onClick = { vm.moveQueued(book.id, -1) },
                                enabled = index > 0,
                            ) {
                                Text(stringResource(R.string.up_next_move_up))
                            }
                            TextButton(
                                onClick = { vm.moveQueued(book.id, 1) },
                                enabled = index < queue.books.lastIndex,
                            ) {
                                Text(stringResource(R.string.up_next_move_down))
                            }
                            TextButton(onClick = { vm.removeQueued(book.id) }) {
                                Text(stringResource(R.string.delete))
                            }
                        }
                    }
                }
            }
        }
    }
}
