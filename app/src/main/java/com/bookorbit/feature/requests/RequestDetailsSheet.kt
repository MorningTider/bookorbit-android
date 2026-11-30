package com.bookorbit.feature.requests

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bookorbit.R
import com.bookorbit.core.model.AuthUser
import java.text.DateFormat
import java.time.Instant
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RequestDetailsSheet(
    requestId: Int,
    user: AuthUser,
    onDismiss: () -> Unit,
    onChanged: () -> Unit,
    onBook: (Int) -> Unit,
    onCancel: (BookRequestItem) -> Unit,
    vm: RequestDetailsViewModel = hiltViewModel(),
) {
    val state by vm.ui.collectAsStateWithLifecycle()
    DisposableEffect(requestId) {
        vm.open(requestId)
        onDispose { vm.close() }
    }
    LaunchedEffect(state.changes) { if (state.changes > 0) onChanged() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.9f)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.requests_details),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close))
                }
            }
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f).testTag("request-detail-list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.loading || state.busy)
                    item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                state.failure?.let { failure ->
                    item {
                        Text(
                            stringResource(
                                when (failure) {
                                    RequestDetailFailure.UNAVAILABLE ->
                                        R.string.requests_detail_unavailable
                                    RequestDetailFailure.CONFLICT -> R.string.requests_conflict
                                    RequestDetailFailure.NETWORK -> R.string.requests_detail_network
                                }
                            ),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                item {
                    TextButton(vm::refresh, enabled = !state.loading && !state.busy) {
                        Text(stringResource(R.string.requests_refresh))
                    }
                }
                state.item?.let { request ->
                    item {
                        Text(request.title, style = MaterialTheme.typography.titleLarge)
                        if (request.authors.isNotEmpty()) Text(request.authors.joinToString(", "))
                        Text(
                            stringResource(requestStatusLabel(request.status)),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (request.dismissed)
                        item { Text(stringResource(R.string.requests_hidden_explanation)) }
                    val fields =
                        listOf(
                            R.string.requests_requester to
                                request.requesterName.takeIf { it.isNotBlank() },
                            R.string.requests_created to
                                request.createdAt.takeIf { it.isNotBlank() }?.let(::requestDate),
                            R.string.requests_updated to
                                request.updatedAt.takeIf { it.isNotBlank() }?.let(::requestDate),
                            R.string.requests_decider to request.decidedByName,
                            R.string.requests_decided to request.decidedAt?.let(::requestDate),
                            R.string.requests_destination to request.targetLibraryName,
                            R.string.requests_detail_isbn to (request.isbn13 ?: request.isbn10),
                            R.string.requests_detail_language to request.language,
                            R.string.requests_source to request.providerKey,
                            R.string.requests_source_id to request.providerId,
                            R.string.requests_formats to
                                request.preferredFormats
                                    .takeIf { it.isNotEmpty() }
                                    ?.joinToString(", "),
                            R.string.requests_detail_note to request.note,
                            R.string.requests_decision_note to request.decisionNote,
                            R.string.requests_reason to request.statusReason,
                            R.string.requests_release to
                                request.download?.releaseTitle?.takeIf { it.isNotBlank() },
                            R.string.requests_download_error to request.download?.errorMessage,
                        )
                    fields.forEach { (label, value) ->
                        if (!value.isNullOrBlank())
                            item {
                                Text(
                                    stringResource(label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(value)
                            }
                    }
                    request.download
                        ?.progressPercent
                        ?.takeIf { request.status == "downloading" && it.isFinite() }
                        ?.let { progress ->
                            item {
                                LinearProgressIndicator(
                                    progress = { progress.coerceIn(0.0, 100.0).toFloat() / 100 },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Text(
                                    stringResource(
                                        R.string.requests_progress,
                                        progress.coerceIn(0.0, 100.0).toInt(),
                                    )
                                )
                            }
                        }
                    if (request.status == "available")
                        request.matchedBookId?.let { book ->
                            item {
                                Button({
                                    onDismiss()
                                    onBook(book)
                                }) {
                                    Text(stringResource(R.string.requests_open_book))
                                }
                            }
                        }
                    item {
                        if (request.dismissed && user.canUseRequests()) {
                            TextButton(
                                { vm.hidden(false) },
                                enabled = !state.loading && !state.busy,
                            ) {
                                Text(stringResource(R.string.requests_restore))
                            }
                        } else if (request.canHide(user)) {
                            Text(
                                stringResource(R.string.requests_hide_explanation),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            TextButton(
                                { vm.hidden(true) },
                                enabled = !state.loading && !state.busy,
                            ) {
                                Text(stringResource(R.string.requests_hide))
                            }
                        }
                        if (request.canCancel(user))
                            TextButton(
                                { onCancel(request) },
                                enabled = !state.loading && !state.busy,
                            ) {
                                Text(stringResource(R.string.requests_cancel_title))
                            }
                    }
                }
            }
        }
    }
}

private fun requestDate(value: String): String =
    runCatching {
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(Date.from(Instant.parse(value)))
        }
        .getOrDefault(value)
