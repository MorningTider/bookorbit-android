package com.bookorbit.feature.bookdetail

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import com.bookorbit.R

@Composable
internal fun PersonalRatingDialog(
    value: Double?,
    halfStars: Boolean,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Double?) -> Unit,
) {
    val minimum = if (halfStars) .5f else 1f
    var selected by
        remember(value) { mutableFloatStateOf((value?.toFloat() ?: 3f).coerceIn(minimum, 5f)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rating)) },
        text = {
            Column {
                Text(java.lang.String.format(java.util.Locale.getDefault(), "%.1f", selected))
                Slider(
                    value = selected,
                    onValueChange = { selected = it },
                    valueRange = minimum..5f,
                    steps = if (halfStars) 8 else 3,
                    enabled = !busy,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        if (halfStars) kotlin.math.round(selected * 2).toDouble() / 2
                        else kotlin.math.round(selected).toDouble()
                    )
                },
                enabled = !busy,
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = { onSave(null) }, enabled = !busy && value != null) {
                Text(stringResource(R.string.clear))
            }
        },
    )
}
