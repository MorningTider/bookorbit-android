package com.bookorbit.feature.bookdetail

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bookorbit.R
import com.bookorbit.core.model.BookDetail
import kotlinx.serialization.json.*

internal fun editableBookMetadata(book: BookDetail) =
    linkedMapOf(
        "title" to book.title.orEmpty(),
        "subtitle" to book.subtitle.orEmpty(),
        "authors" to book.authors.joinToString("\n") { it.name },
        "description" to book.description.orEmpty(),
        "publisher" to book.publisher.orEmpty(),
        "language" to book.language.orEmpty(),
        "publishedYear" to (book.publishedYear?.toString() ?: ""),
        "pageCount" to (book.pageCount?.toString() ?: ""),
        "isbn10" to book.isbn10.orEmpty(),
        "isbn13" to book.isbn13.orEmpty(),
        "genres" to book.genres.joinToString("\n"),
        "tags" to book.tags.joinToString("\n"),
    )

internal fun metadataEditPatch(
    original: Map<String, String>,
    values: Map<String, String>,
): JsonObject = buildJsonObject {
    for ((key, value) in values) {
        require(key in original)
        if (value == original[key]) continue
        val text = value.trim()
        when (key) {
            "authors",
            "genres",
            "tags" ->
                put(
                    key,
                    JsonArray(
                        value
                            .lines()
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .distinct()
                            .map(::JsonPrimitive)
                    ),
                )
            "publishedYear",
            "pageCount" -> {
                val number = text.takeIf { it.isNotEmpty() }?.toIntOrNull()
                require(
                    text.isEmpty() ||
                        number != null &&
                            if (key == "publishedYear") number in 1000..2200 else number > 0
                )
                put(key, number?.let(::JsonPrimitive) ?: JsonNull)
            }
            else -> {
                val limit =
                    when (key) {
                        "title",
                        "subtitle" -> 1000
                        "publisher" -> 500
                        "language" -> 100
                        "isbn10" -> 10
                        "isbn13" -> 13
                        else -> Int.MAX_VALUE
                    }
                require(text.length <= limit)
                put(key, text.takeIf { it.isNotEmpty() }?.let(::JsonPrimitive) ?: JsonNull)
            }
        }
    }
}

@Composable
internal fun BookMetadataEditor(
    book: BookDetail,
    busy: Boolean,
    failed: Boolean,
    onDismiss: () -> Unit,
    onSave: (JsonObject) -> Unit,
) {
    val original = remember(book.id) { editableBookMetadata(book) }
    var values by remember(book.id) { mutableStateOf<Map<String, String>>(original) }
    val patch = runCatching { metadataEditPatch(original, values) }.getOrNull()
    val labels =
        listOf(
            R.string.metadata_title,
            R.string.metadata_subtitle,
            R.string.metadata_authors,
            R.string.metadata_description,
            R.string.metadata_publisher,
            R.string.metadata_language,
            R.string.metadata_year,
            R.string.metadata_pages,
            R.string.metadata_isbn10,
            R.string.metadata_isbn13,
            R.string.metadata_genres,
            R.string.metadata_tags,
        )
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.detail_edit_metadata)) },
        text = {
            Column(
                Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (failed || patch == null)
                    Text(
                        stringResource(
                            if (failed) R.string.metadata_save_failed else R.string.metadata_invalid
                        ),
                        color = MaterialTheme.colorScheme.error,
                    )
                original.keys.forEachIndexed { index, key ->
                    OutlinedTextField(
                        value = values[key].orEmpty(),
                        onValueChange = { values = values + (key to it) },
                        label = { Text(stringResource(labels[index])) },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                        minLines = if (key == "description") 3 else 1,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { patch?.let(onSave) },
                enabled = !busy && patch != null && patch.isNotEmpty(),
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
