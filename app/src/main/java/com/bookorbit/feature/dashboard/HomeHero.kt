package com.bookorbit.feature.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.bookorbit.R
import com.bookorbit.core.model.*
import com.bookorbit.ui.LocalImageUrls

data class HomeResume(
    val bookId: Int,
    val fileId: Int?,
    val format: String?,
    val readAlong: Boolean = false,
    val listen: Boolean = false,
)

internal fun currentReadingCard(current: CurrentlyReadingBook, fallback: BookCard?): BookCard {
    val refs =
        listOfNotNull(
                current.fileId?.let { BookFileRef(it, current.fileFormat, "primary") },
                current.readFileId?.let {
                    BookFileRef(it, current.readFileFormat, "supplementary")
                },
                current.readAlongFileId?.let { BookFileRef(it, "epub", "supplementary") },
            )
            .distinctBy { it.id }
    return fallback?.copy(
        title = current.title ?: fallback.title,
        authors = current.authors,
        readingProgress = current.progress,
        hasCover = current.hasCover,
    )
        ?: BookCard(
            current.bookId,
            current.title,
            current.authors,
            files = refs,
            readingProgress = current.progress,
            addedAt = "",
            hasCover = current.hasCover,
        )
}

internal fun homeModes(book: BookCard, current: CurrentlyReadingBook?): List<HomeResume> {
    val readable =
        book.files.firstOrNull { BookFiles.isReadableEbook(it.format) }
            ?: book.files.firstOrNull {
                BookFiles.isPdfFormat(it.format) || BookFiles.isComicServerPaged(it.format)
            }
    val read =
        current?.readFileId?.let { HomeResume(book.id, it, current.readFileFormat) }
            ?: readable?.let { HomeResume(book.id, it.id, it.format) }
    val along = current?.readAlongFileId?.let { HomeResume(book.id, it, "epub", readAlong = true) }
    val listen =
        if (
            current?.hasAudio == true ||
                book.files.any { it.format?.lowercase() in BookFiles.AUDIO_FORMATS }
        )
            HomeResume(book.id, null, null, listen = true)
        else null
    return listOfNotNull(read, along, listen)
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun HomeHero(
    book: BookCard,
    current: CurrentlyReadingBook?,
    onOpen: () -> Unit,
    onCustomize: () -> Unit,
    onResume: (HomeResume) -> Unit,
) {
    val modes = homeModes(book, current)
    Surface(
        Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .combinedClickable(onClick = onOpen, onLongClick = onCustomize),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = .8f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        BoxWithConstraints(Modifier.padding(14.dp)) {
            val coverWidth = (maxWidth * .34f).coerceIn(84.dp, 124.dp)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row {
                    Box(
                        Modifier.width(coverWidth)
                            .height(coverWidth * 1.5f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        if (book.hasCover)
                            AsyncImage(
                                LocalImageUrls.current.cover(book.id),
                                book.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        else
                            Text(
                                book.title.orEmpty(),
                                modifier = Modifier.padding(12.dp).align(Alignment.Center),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        com.bookorbit.ui.components.SerializationBadgeView(
                            book.serializationBadge,
                            Modifier.align(Alignment.TopStart).padding(8.dp),
                        )
                    }
                    Column(
                        Modifier.weight(1f).height(coverWidth * 1.5f).padding(start = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            stringResource(R.string.home_up_next),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            book.title ?: stringResource(R.string.home_untitled),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            book.authors.joinToString(", "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.weight(1f))
                        val progress = (book.readingProgress ?: 0.0).coerceIn(0.0, 100.0)
                        Text(
                            stringResource(
                                R.string.shelf_read_progress,
                                readingPercentage(progress),
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Box(
                            Modifier.fillMaxWidth()
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = .2f))
                                .progressSemantics((progress / 100).toFloat())
                        ) {
                            Box(
                                Modifier.fillMaxWidth((progress / 100).toFloat())
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.onSurface)
                            )
                        }
                    }
                }
                if (modes.isNotEmpty())
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = .16f))
                    ) {
                        modes.forEach { resume ->
                            TextButton(
                                onClick = { onResume(resume) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(vertical = 8.dp, horizontal = 2.dp),
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        when {
                                            resume.listen -> Icons.Outlined.Headphones
                                            resume.readAlong -> Icons.Outlined.Forum
                                            else -> Icons.AutoMirrored.Outlined.MenuBook
                                        },
                                        null,
                                        Modifier.size(21.dp),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        stringResource(
                                            when {
                                                resume.listen -> R.string.listen
                                                resume.readAlong -> R.string.read_along
                                                else -> R.string.read
                                            }
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
            }
        }
    }
}
