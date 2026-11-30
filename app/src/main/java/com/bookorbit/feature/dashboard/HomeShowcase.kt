package com.bookorbit.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.bookorbit.R
import com.bookorbit.core.model.BookCard
import com.bookorbit.core.model.CurrentlyReadingBook
import com.bookorbit.core.model.readingPercentage
import com.bookorbit.core.settings.HomeHeroStyle
import com.bookorbit.ui.LocalImageUrls
import kotlin.math.absoluteValue

internal data class HomeShowcaseEntry(val book: BookCard, val current: CurrentlyReadingBook?)

internal fun homeShowcaseEntries(ui: DashboardViewModel.UiState): List<HomeShowcaseEntry> {
    val fallback = (ui.continueReading + ui.continueListening).associateBy { it.id }
    val current =
        ui.current.take(12).map {
            HomeShowcaseEntry(currentReadingCard(it, fallback[it.bookId]), it)
        }
    return (current + fallback.values.take(12).map { HomeShowcaseEntry(it, null) })
        .distinctBy { it.book.id }
        .take(12)
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun HomeShowcase(
    entries: List<HomeShowcaseEntry>,
    style: HomeHeroStyle,
    onOpen: (Int) -> Unit,
    onCustomize: () -> Unit,
    onResume: (HomeResume) -> Unit,
) {
    if (entries.isEmpty()) return
    val pager = rememberPagerState(pageCount = { entries.size })
    val entry = entries[pager.currentPage.coerceIn(entries.indices)]
    if (style == HomeHeroStyle.GLASS) {
        HomeHero(entry.book, entry.current, { onOpen(entry.book.id) }, onCustomize, onResume)
        return
    }
    Column(
        Modifier.fillMaxWidth().padding(vertical = 16.dp).testTag("home-showcase-${style.name}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxWidth().height(260.dp),
            contentPadding =
                PaddingValues(horizontal = if (style == HomeHeroStyle.BOOKSHELF) 44.dp else 84.dp),
            pageSpacing = if (style == HomeHeroStyle.BOOKSHELF) 16.dp else (-32).dp,
            key = { entries[it].book.id },
            beyondViewportPageCount = 1,
        ) { index ->
            val book = entries[index].book
            val offset =
                (pager.currentPage - index + pager.currentPageOffsetFraction).coerceIn(-1f, 1f)
            val distance = offset.absoluteValue
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.width(160.dp)
                        .aspectRatio(2f / 3f)
                        .graphicsLayer {
                            scaleX = 1f - distance * .18f
                            scaleY = 1f - distance * .18f
                            rotationZ = if (style == HomeHeroStyle.FAN) offset * 14f else 0f
                            rotationY = if (style == HomeHeroStyle.ORBIT) offset * -24f else 0f
                            cameraDistance = 12f * density
                            alpha = 1f - distance * .3f
                        }
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .combinedClickable(
                            onClick = { onOpen(book.id) },
                            onLongClick = onCustomize,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (book.hasCover)
                        AsyncImage(
                            LocalImageUrls.current.cover(book.id),
                            book.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    else
                        Text(
                            book.title.orEmpty(),
                            Modifier.padding(16.dp),
                            textAlign = TextAlign.Center,
                        )
                    com.bookorbit.ui.components.SerializationBadgeView(
                        book.serializationBadge,
                        Modifier.align(Alignment.TopStart).padding(8.dp),
                    )
                }
            }
        }
        if (entries.size > 1)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                entries.indices.forEach { index ->
                    Box(
                        Modifier.size(if (index == pager.currentPage) 9.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (index == pager.currentPage) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                    )
                }
            }
        Text(
            entry.book.title ?: stringResource(R.string.home_untitled),
            Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            entry.book.authors.joinToString(", "),
            Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            stringResource(
                R.string.shelf_read_progress,
                readingPercentage((entry.book.readingProgress ?: 0.0).coerceIn(0.0, 100.0)),
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
        val modes = homeModes(entry.book, entry.current)
        if (modes.isNotEmpty())
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                modes.forEach { mode ->
                    FilledTonalButton(
                        onClick = { onResume(mode) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 12.dp),
                    ) {
                        Text(
                            stringResource(
                                when {
                                    mode.listen -> R.string.listen
                                    mode.readAlong -> R.string.read_along
                                    else -> R.string.read
                                }
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
    }
}
