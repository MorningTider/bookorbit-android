package com.bookorbit.feature.library

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bookorbit.R
import com.bookorbit.feature.library.filters.LibraryViewMode

@Composable
internal fun LibraryDisplayMenu(vm: LibrariesViewModel = hiltViewModel()) {
    val display by vm.display.collectAsStateWithLifecycle()
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Default.MoreVert, stringResource(R.string.library_view_options))
        }
        DropdownMenu(expanded, { expanded = false }) {
            LibraryViewMode.entries.forEach { mode ->
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                if (mode == LibraryViewMode.GRID) R.string.grid_view
                                else R.string.list_view
                            )
                        )
                    },
                    trailingIcon = { RadioButton(display.mode == mode, null) },
                    onClick = {
                        vm.applyDisplay(display.copy(mode = mode))
                        expanded = false
                    },
                )
            }
            if (display.mode == LibraryViewMode.GRID)
                (2..3).forEach { columns ->
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.library_columns, columns)) },
                        trailingIcon = { RadioButton(display.columns == columns, null) },
                        onClick = {
                            vm.applyDisplay(display.copy(columns = columns))
                            expanded = false
                        },
                    )
                }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.library_group_series)) },
                trailingIcon = { Checkbox(display.groupSeries, null) },
                onClick = {
                    vm.applyDisplay(display.copy(groupSeries = !display.groupSeries))
                    expanded = false
                },
            )
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.library_show_titles)) },
                trailingIcon = { Checkbox(display.showTitles, null) },
                onClick = { vm.applyDisplay(display.copy(showTitles = !display.showTitles)) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.library_show_authors)) },
                trailingIcon = { Checkbox(display.showAuthors, null) },
                onClick = { vm.applyDisplay(display.copy(showAuthors = !display.showAuthors)) },
            )
        }
    }
}
