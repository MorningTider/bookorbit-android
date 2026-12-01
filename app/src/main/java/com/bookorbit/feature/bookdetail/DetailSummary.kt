package com.bookorbit.feature.bookdetail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bookorbit.R
import com.bookorbit.core.model.BookDetail
import com.bookorbit.ui.components.StarRating
import java.util.Locale

@Composable
internal fun DetailSummary(
    book: BookDetail,
    canRate: Boolean,
    ratingBusy: Boolean,
    onRating: (Int?) -> Unit,
    personalRatings: Boolean = false,
    halfStars: Boolean = false,
    onPersonalRating: ((Double?) -> Unit)? = null,
) {
    var ratingDialog by remember(book.id) { mutableStateOf(false) }
    val rating = book.ratingExact ?: book.rating
    val language = book.language?.takeIf { it.isNotBlank() }
    val locale = language?.let { Locale.forLanguageTag(it) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            Modifier.weight(1f)
                .then(
                    if (canRate && !ratingBusy) Modifier.clickable { ratingDialog = true }
                    else Modifier
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.rating), style = MaterialTheme.typography.labelMedium)
            StarRating(rating, size = 15.dp)
            Text(
                if (canRate) stringResource(R.string.detail_tap_to_rate)
                else rating?.toString() ?: "—",
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
            )
        }
        Column(
            Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.language), style = MaterialTheme.typography.labelMedium)
            Text(
                language?.uppercase(Locale.ROOT) ?: "—",
                style = MaterialTheme.typography.titleLarge,
            )
            if (locale != null)
                Text(
                    locale.getDisplayLanguage(Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                )
        }
        Column(
            Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.genres), style = MaterialTheme.typography.labelMedium)
            Text(
                book.genres.firstOrNull() ?: "—",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            if (book.genres.size > 1)
                Text(
                    stringResource(R.string.detail_more_genres, book.genres.size - 1),
                    style = MaterialTheme.typography.labelSmall,
                )
        }
    }
    if (ratingDialog && personalRatings && onPersonalRating != null)
        PersonalRatingDialog(
            rating,
            halfStars,
            ratingBusy,
            { ratingDialog = false },
            {
                onPersonalRating(it)
                ratingDialog = false
            },
        )
    else if (ratingDialog)
        AlertDialog(
            onDismissRequest = { ratingDialog = false },
            title = { Text(stringResource(R.string.rating)) },
            text = {
                StarRating(
                    rating,
                    onChange = {
                        onRating(it)
                        ratingDialog = false
                    },
                    enabled = !ratingBusy,
                    size = 36.dp,
                )
            },
            confirmButton = {
                TextButton(onClick = { ratingDialog = false }) {
                    Text(stringResource(R.string.close))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onRating(null)
                        ratingDialog = false
                    },
                    enabled = !ratingBusy && rating != null,
                ) {
                    Text(stringResource(R.string.clear))
                }
            },
        )
}
