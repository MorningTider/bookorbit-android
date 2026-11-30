package com.bookorbit.feature.requests

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bookorbit.R

@Composable
internal fun RequestListFilters(
    view: RequestListView,
    medium: RequestMedium,
    enabled: Boolean,
    onChange: (RequestListView, RequestMedium) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        LazyRow(
            modifier = Modifier.testTag("request-view-filters"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(RequestListView.entries, key = { it.name }) { option ->
                FilterChip(
                    option == view,
                    { onChange(option, medium) },
                    label = { Text(stringResource(requestViewLabel(option))) },
                    enabled = enabled,
                    modifier = Modifier.testTag("request-view-${option.name}"),
                )
            }
        }
        LazyRow(
            modifier = Modifier.testTag("request-medium-filters"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(RequestMedium.entries, key = { it.name }) { option ->
                FilterChip(
                    option == medium,
                    { onChange(view, option) },
                    label = {
                        Text(
                            stringResource(
                                when (option) {
                                    RequestMedium.ALL -> R.string.requests_media_all
                                    RequestMedium.EBOOK -> R.string.requests_ebook
                                    RequestMedium.AUDIOBOOK -> R.string.requests_audio
                                }
                            )
                        )
                    },
                    enabled = enabled,
                    modifier = Modifier.testTag("request-medium-${option.name}"),
                )
            }
        }
    }
}

internal fun requestViewLabel(view: RequestListView): Int =
    when (view) {
        RequestListView.ALL -> R.string.requests_view_all
        RequestListView.NEEDS_ACTION -> R.string.requests_view_attention
        RequestListView.IN_PROGRESS -> R.string.requests_view_progress
        RequestListView.FINISHED -> R.string.requests_view_finished
        RequestListView.CLOSED -> R.string.requests_view_closed
        RequestListView.HIDDEN -> R.string.requests_view_hidden
    }
