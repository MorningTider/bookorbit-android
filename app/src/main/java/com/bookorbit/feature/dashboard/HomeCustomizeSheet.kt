package com.bookorbit.feature.dashboard

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.bookorbit.R
import com.bookorbit.core.settings.*
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeCustomizeSheet(
    options: HomeOptions,
    onDismiss: () -> Unit,
    onFigures: (Boolean) -> Unit,
    onShortcuts: (Boolean) -> Unit,
    onHero: (HomeHeroStyle) -> Unit,
    onFigureStyle: (HomeFigureStyle) -> Unit,
    onCaption: (HomeCaptionStyle) -> Unit,
    onAccount: () -> Unit,
    onShelfVisible: (HomeShelf, Boolean) -> Unit = { _, _ -> },
    onMoveShelf: (HomeShelf, Int) -> Unit = { _, _ -> },
    onLibraries: () -> Unit = {},
) {
    var styles by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.85f).padding(horizontal = 16.dp)) {
            Text(
                stringResource(R.string.home_customize),
                style = MaterialTheme.typography.titleLarge,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    !styles,
                    { styles = false },
                    { Text(stringResource(R.string.home_content)) },
                )
                FilterChip(
                    styles,
                    { styles = true },
                    { Text(stringResource(R.string.home_styles)) },
                    modifier = Modifier.testTag("home-styles"),
                )
            }
            LazyColumn(
                Modifier.weight(1f).testTag("home-style-list"),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!styles) {
                    item {
                        TextButton(onClick = onLibraries) {
                            Text(stringResource(R.string.home_libraries))
                        }
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.home_show_figures), Modifier.weight(1f))
                            Switch(options.figures, onFigures)
                        }
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.home_show_shortcuts), Modifier.weight(1f))
                            Switch(options.shortcuts, onShortcuts)
                        }
                    }
                    options.shelfOrder.forEachIndexed { index, shelf ->
                        item(key = shelf.name) {
                            var dragOffset by remember { mutableFloatStateOf(0f) }
                            var rowHeight by remember { mutableIntStateOf(1) }
                            val gap = with(LocalDensity.current) { 12.dp.toPx() }
                            val move by rememberUpdatedState(onMoveShelf)
                            Row(
                                modifier =
                                    Modifier.onSizeChanged { rowHeight = it.height }
                                        .zIndex(if (dragOffset != 0f) 1f else 0f)
                                        .graphicsLayer { translationY = dragOffset },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Filled.DragHandle,
                                    contentDescription = stringResource(R.string.home_drag_shelf),
                                    modifier =
                                        Modifier.size(40.dp)
                                            .testTag("home-drag-${shelf.name}")
                                            .pointerInput(shelf, rowHeight, index) {
                                                detectVerticalDragGestures(
                                                    onVerticalDrag = { change, amount ->
                                                        change.consume()
                                                        dragOffset += amount
                                                    },
                                                    onDragCancel = { dragOffset = 0f },
                                                    onDragEnd = {
                                                        val steps =
                                                            (dragOffset / (rowHeight + gap))
                                                                .roundToInt()
                                                                .coerceIn(
                                                                    -index,
                                                                    options.shelfOrder.lastIndex -
                                                                        index,
                                                                )
                                                        dragOffset = 0f
                                                        if (steps != 0) move(shelf, steps)
                                                    },
                                                )
                                            },
                                )
                                Text(stringResource(homeShelfLabel(shelf)), Modifier.weight(1f))
                                TextButton(
                                    onClick = { onMoveShelf(shelf, -1) },
                                    modifier = Modifier.testTag("home-up-${shelf.name}"),
                                    enabled = index > 0,
                                ) {
                                    Text(stringResource(R.string.home_move_up))
                                }
                                TextButton(
                                    onClick = { onMoveShelf(shelf, 1) },
                                    modifier = Modifier.testTag("home-down-${shelf.name}"),
                                    enabled = index < options.shelfOrder.lastIndex,
                                ) {
                                    Text(stringResource(R.string.home_move_down))
                                }
                                Switch(
                                    shelf !in options.hiddenShelves,
                                    { onShelfVisible(shelf, it) },
                                    modifier = Modifier.testTag("home-visible-${shelf.name}"),
                                )
                            }
                        }
                    }
                    item {
                        TextButton(onClick = onAccount) {
                            Text(stringResource(R.string.home_account_settings))
                        }
                    }
                } else {
                    item {
                        Text(
                            stringResource(R.string.home_current_style),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    item {
                        HomeStyleChoices(
                            HomeHeroStyle.entries,
                            options.heroStyle,
                            "hero",
                            onHero,
                        ) { style ->
                            stringResource(
                                when (style) {
                                    HomeHeroStyle.GLASS -> R.string.home_style_glass
                                    HomeHeroStyle.BOOKSHELF -> R.string.home_style_bookshelf
                                    HomeHeroStyle.FAN -> R.string.home_style_fan
                                    HomeHeroStyle.ORBIT -> R.string.home_style_orbit
                                }
                            )
                        }
                    }
                    item {
                        Text(
                            stringResource(R.string.home_your_reading),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    item {
                        HomeStyleChoices(
                            HomeFigureStyle.entries,
                            options.figureStyle,
                            "figure",
                            onFigureStyle,
                        ) { style ->
                            stringResource(
                                when (style) {
                                    HomeFigureStyle.WEEK -> R.string.home_style_week
                                    HomeFigureStyle.PAGES -> R.string.home_style_pages
                                    HomeFigureStyle.TILES -> R.string.home_style_tiles
                                }
                            )
                        }
                    }
                    item {
                        Text(
                            stringResource(R.string.home_cover_captions),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    item {
                        HomeStyleChoices(
                            HomeCaptionStyle.entries,
                            options.captionStyle,
                            "caption",
                            onCaption,
                        ) { style ->
                            stringResource(
                                when (style) {
                                    HomeCaptionStyle.NONE -> R.string.home_caption_none
                                    HomeCaptionStyle.TITLE -> R.string.home_caption_title
                                    HomeCaptionStyle.TITLE_AUTHOR -> R.string.home_caption_author
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T : Enum<T>> HomeStyleChoices(
    values: List<T>,
    selected: T,
    tag: String,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        values.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { value ->
                    FilterChip(
                        selected == value,
                        { onSelect(value) },
                        { Text(label(value)) },
                        modifier = Modifier.weight(1f).testTag("home-$tag-${value.name}"),
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

internal fun homeShelfLabel(shelf: HomeShelf): Int =
    when (shelf) {
        HomeShelf.READING -> R.string.home_continue_reading
        HomeShelf.LISTENING -> R.string.continue_listening
        HomeShelf.RECENT -> R.string.recently_added
    }
