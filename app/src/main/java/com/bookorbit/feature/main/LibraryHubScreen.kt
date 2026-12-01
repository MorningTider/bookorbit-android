package com.bookorbit.feature.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bookorbit.R
import com.bookorbit.feature.authors.AuthorsScreen
import com.bookorbit.feature.collections.CollectionsScreen
import com.bookorbit.feature.library.LibrariesScreen
import com.bookorbit.feature.scopes.SmartScopesScreen
import com.bookorbit.feature.series.SeriesScreen

private val SECTIONS =
    listOf(
        R.string.lib_chip_books,
        R.string.lib_chip_series,
        R.string.lib_chip_authors,
        R.string.lib_chip_collections,
        R.string.lib_chip_scopes,
    )

/** The Library tab: one place for every way to browse the collection, switched with chips. */
@Composable
fun LibraryHubScreen(
    onBookClick: (Int) -> Unit,
    onAuthorClick: (id: Int, name: String) -> Unit,
    onSeriesClick: (id: Int, name: String) -> Unit,
    onSearch: () -> Unit = {},
) {
    val entry =
        androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner.current
            as? androidx.navigation.NavBackStackEntry
    val refreshFlow =
        androidx.compose.runtime.remember(entry) {
            entry?.savedStateHandle?.getStateFlow("libraryRefresh", 0L)
                ?: kotlinx.coroutines.flow.MutableStateFlow(0L)
        }
    val refreshToken by refreshFlow.collectAsStateWithLifecycle()
    var section by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        var expanded by
            androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        androidx.compose.foundation.layout.Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                androidx.compose.material3.TextButton(onClick = { expanded = true }) {
                    androidx.compose.material3.Icon(
                        androidx.compose.material.icons.Icons.AutoMirrored.Outlined.LibraryBooks,
                        null,
                        tint = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        stringResource(SECTIONS[section]),
                        style = androidx.compose.material3.MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(horizontal = 10.dp),
                    )
                    androidx.compose.material3.Icon(
                        androidx.compose.material.icons.Icons.Filled.KeyboardArrowDown,
                        null,
                    )
                }
                androidx.compose.material3.DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                ) {
                    SECTIONS.forEachIndexed { index, label ->
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(stringResource(label)) },
                            onClick = {
                                section = index
                                expanded = false
                            },
                        )
                    }
                }
            }
            if (section == 0) com.bookorbit.feature.library.LibraryDisplayMenu()
            androidx.compose.material3.IconButton(onClick = onSearch) {
                androidx.compose.material3.Icon(
                    androidx.compose.material.icons.Icons.Default.Search,
                    stringResource(R.string.search_books),
                )
            }
        }
        Box(Modifier.weight(1f).fillMaxSize().padding(0.dp)) {
            when (section) {
                0 ->
                    LibrariesScreen(
                        onBookClick = onBookClick,
                        onSeriesClick = onSeriesClick,
                        refreshToken = refreshToken,
                    )
                1 -> SeriesScreen(onSeriesClick = onSeriesClick)
                2 -> AuthorsScreen(onAuthorClick = onAuthorClick)
                3 -> CollectionsScreen(onBookClick = onBookClick)
                else -> SmartScopesScreen(onBookClick = onBookClick)
            }
        }
    }
}
