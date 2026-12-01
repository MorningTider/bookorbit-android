package com.bookorbit.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bookorbit.core.model.BookCard
import com.bookorbit.core.model.BookFiles

@Composable
internal fun LibraryBookRow(
    book: BookCard,
    showTitle: Boolean,
    showAuthor: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BookCard(
            book,
            onClick,
            Modifier.width(64.dp),
            compact = true,
            libraryStyle = true,
            showTitle = false,
            showAuthor = false,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (showTitle)
                Text(
                    book.title.orEmpty(),
                    modifier = Modifier.testTag("book-title-${book.id}"),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            if (showAuthor && book.authors.isNotEmpty())
                Text(
                    book.authors.joinToString(", "),
                    modifier = Modifier.testTag("book-author-${book.id}"),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            BookFiles.badgeFormat(book.files)?.let {
                Text(
                    it.uppercase(java.util.Locale.ROOT),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
