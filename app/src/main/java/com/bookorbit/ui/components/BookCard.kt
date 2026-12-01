package com.bookorbit.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.bookorbit.R
import com.bookorbit.core.model.BookCard
import com.bookorbit.core.model.BookFiles
import com.bookorbit.ui.LocalImageUrls
import com.bookorbit.ui.theme.Accent

private val FORMAT_COLORS: Map<String, Color> =
    mapOf(
        "epub" to Color(0xFF2F9E44),
        "mobi" to Color(0xFF1971C2),
        "azw" to Color(0xFFE8590C),
        "azw3" to Color(0xFFE67700),
        "cbz" to Color(0xFF7048E8),
        "cbr" to Color(0xFF7048E8),
        "fb2" to Color(0xFF1098AD),
        "pdf" to Color(0xFFC92A2A),
        "mp3" to Color(0xFF0CA678),
        "m4b" to Color(0xFF0CA678),
    )

/** Cover card used in grids and scrollers. */
@Composable
fun BookCard(
    book: BookCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    libraryStyle: Boolean = false,
    showTitle: Boolean = true,
    showAuthor: Boolean = true,
    captionStyle: com.bookorbit.core.settings.HomeCaptionStyle? = null,
) {
    val imageUrls = LocalImageUrls.current
    val primaryFormat = BookFiles.badgeFormat(book.files)
    val progress = book.readingProgress

    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(8.dp))
                .background(androidx.compose.ui.graphics.Color.Transparent)
                .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(10.dp))
        ) {
            if (book.hasCover) {
                AsyncImage(
                    model = imageUrls.cover(book.id),
                    contentDescription = book.title,
                    contentScale = if (libraryStyle) ContentScale.Fit else ContentScale.Crop,
                    alignment = if (libraryStyle) Alignment.BottomCenter else Alignment.Center,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier =
                        Modifier.fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        book.title ?: stringResource(R.string.card_unknown),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            val badge = book.serializationBadge
            if (badge?.unreadUpdate == true || badge?.status == "ongoing") {
                androidx.compose.material3.Surface(
                    modifier = Modifier.align(androidx.compose.ui.Alignment.TopStart).padding(8.dp),
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        stringResource(
                            if (badge.unreadUpdate) R.string.card_updated
                            else R.string.follow_ongoing
                        ),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            if (libraryStyle && book.seriesIndex != null && book.seriesIndex.isFinite()) {
                Text(
                    "#" +
                        java.math.BigDecimal.valueOf(book.seriesIndex)
                            .stripTrailingZeros()
                            .toPlainString(),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    modifier =
                        Modifier.align(Alignment.BottomEnd)
                            .padding(5.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = .6f))
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
            if (!compact && primaryFormat != null) {
                Text(
                    primaryFormat.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier =
                        Modifier.align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (libraryStyle) Color.Black.copy(alpha = .6f)
                                else FORMAT_COLORS[primaryFormat] ?: Accent
                            )
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
        }

        if (!compact && progress != null && progress > 0) {
            Box(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.outline)) {
                Box(
                    modifier =
                        Modifier.fillMaxWidth(
                                fraction = (progress / 100.0).coerceIn(0.0, 1.0).toFloat()
                            )
                            .background(Accent)
                            .padding(vertical = 1.5.dp)
                )
            }
        }

        Column(
            modifier =
                Modifier.padding(
                    vertical = 6.dp,
                    horizontal = if (compact || libraryStyle) 0.dp else 6.dp,
                )
        ) {
            if (
                showTitle &&
                    (!compact ||
                        (captionStyle != null &&
                            captionStyle != com.bookorbit.core.settings.HomeCaptionStyle.NONE))
            )
                Text(
                    book.title ?: stringResource(R.string.card_unknown_title),
                    modifier = Modifier.testTag("book-title-${book.id}"),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = if (libraryStyle) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            book.collapsedSeries?.let { group ->
                Text(
                    pluralStringResource(
                        R.plurals.lib_book_count,
                        group.bookCount,
                        group.bookCount,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            if (progress != null) {
                Text(
                    stringResource(
                        R.string.shelf_read_progress,
                        com.bookorbit.core.model.readingPercentage(progress),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (
                showAuthor &&
                    (!compact ||
                        captionStyle ==
                            com.bookorbit.core.settings.HomeCaptionStyle.TITLE_AUTHOR) &&
                    book.authors.isNotEmpty()
            ) {
                Text(
                    book.authors.joinToString(", "),
                    modifier = Modifier.testTag("book-author-${book.id}"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
