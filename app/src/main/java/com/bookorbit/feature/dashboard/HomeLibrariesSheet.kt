package com.bookorbit.feature.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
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

@Composable
internal fun HomeLibrariesSheet(
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    vm: HomeLibrariesViewModel = hiltViewModel(),
) {
    val state by vm.ui.collectAsStateWithLifecycle()
    DisposableEffect(vm) {
        vm.open()
        onDispose { vm.close() }
    }
    LaunchedEffect(state.saved) { if (state.saved) onSaved() }
    AlertDialog(
        onDismissRequest = { if (!state.busy) onDismiss() },
        title = { Text(stringResource(R.string.home_libraries)) },
        text = {
            Column {
                Text(stringResource(R.string.home_libraries_description))
                if (state.loading || state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (state.failed)
                    TextButton(onClick = vm::open) { Text(stringResource(R.string.retry)) }
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(state.libraries, key = { it.id }) { library ->
                        Row(
                            Modifier.fillMaxWidth()
                                .toggleable(
                                    value = library.id in state.selected,
                                    enabled = !state.busy && !state.loading,
                                    role = Role.Checkbox,
                                    onValueChange = { vm.toggle(library.id) },
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(library.name, Modifier.weight(1f))
                            Checkbox(
                                library.id in state.selected,
                                null,
                                enabled = !state.busy && !state.loading,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = vm::save,
                enabled = !state.loading && !state.busy && !state.failed,
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.busy) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
