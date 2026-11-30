package com.bookorbit.feature.requests

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bookorbit.R
import com.bookorbit.core.model.AuthUser

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookRequestsScreen(
    user: AuthUser,
    onBookClick: (Int) -> Unit,
    vm: BookRequestsViewModel = hiltViewModel(),
    discovery: RequestDiscoveryViewModel = hiltViewModel(),
) {
    if (!user.canUseRequests()) return
    val state by vm.ui.collectAsStateWithLifecycle()
    val found by discovery.ui.collectAsStateWithLifecycle()
    var finding by rememberSaveable { mutableStateOf(true) }
    var decision by remember { mutableStateOf<Pair<BookRequestItem, Boolean>?>(null) }
    var decisionNote by rememberSaveable { mutableStateOf("") }
    var create by rememberSaveable { mutableStateOf(true) }
    var cancel by remember { mutableStateOf<BookRequestItem?>(null) }
    var details by rememberSaveable { mutableStateOf<Int?>(null) }
    val listState = rememberLazyListState()
    val focus = LocalFocusManager.current
    LaunchedEffect(state.submitted, state.failure) {
        if (state.submitted != null || state.failure != null) {
            if (state.submitted != null) {
                create = false
                focus.clearFocus()
            }
            listState.scrollToItem(0)
        }
    }
    LifecycleResumeEffect(user.id) {
        vm.load()
        discovery.open()
        onPauseOrDispose {
            vm.close()
            discovery.close()
        }
    }
    Column(Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = if (create) 0 else if (state.queue) 2 else 1) {
            Tab(
                selected = create,
                onClick = {
                    vm.queue(false)
                    create = true
                    finding = true
                },
                text = { Text(stringResource(R.string.requests_find)) },
            )
            Tab(
                selected = !create && !state.queue,
                onClick = {
                    create = false
                    vm.queue(false)
                },
                text = { Text(stringResource(R.string.requests_mine)) },
            )
            if (user.canManageRequests())
                Tab(
                    selected = !create && state.queue,
                    onClick = {
                        create = false
                        vm.queue(true)
                    },
                    text = { Text(stringResource(R.string.requests_queue)) },
                )
        }
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(
            Modifier.weight(1f).testTag("requests-list"),
            state = listState,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.failure?.let { failure ->
                item {
                    Text(
                        stringResource(
                            when (failure) {
                                RequestFailure.PERMISSION -> R.string.requests_permission
                                RequestFailure.UNSUPPORTED -> R.string.requests_unsupported
                                RequestFailure.INVALID -> R.string.requests_invalid
                                RequestFailure.CONFLICT -> R.string.requests_conflict
                                RequestFailure.NETWORK -> R.string.requests_network
                            }
                        ),
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(
                        onClick = { vm.load(state.page) },
                        enabled = !state.loading && !state.busy,
                    ) {
                        Text(stringResource(R.string.retry))
                    }
                }
            }
            state.submitted?.let { subscribed ->
                item {
                    Text(
                        stringResource(
                            if (subscribed) R.string.requests_joined
                            else R.string.requests_submitted
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (create) {
                if (finding)
                    item {
                        RequestDiscoveryContent(
                            found,
                            state.busy,
                            discovery::query,
                            discovery::provider,
                            discovery::audio,
                            {
                                focus.clearFocus()
                                discovery.search()
                            },
                            discovery::open,
                            { candidate, audio ->
                                vm.choose(candidate, audio)
                                finding = false
                                focus.clearFocus()
                            },
                            onBookClick,
                            {
                                create = false
                                vm.query("")
                                vm.load()
                            },
                            onBoth = discovery::both,
                            onAuthor = discovery::author,
                        )
                    }
                else
                    item {
                        TextButton(onClick = { finding = true }) {
                            Text(stringResource(R.string.requests_find))
                        }
                        state.draft.candidate?.let {
                            Text(stringResource(R.string.requests_selected_source, it.provider))
                        }
                    }
                item {
                    Text(
                        stringResource(R.string.requests_form_description),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                item { RequestForm(state.draft, state.busy, vm::draft, vm::submit) }
            } else {
                item {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = vm::query,
                        label = { Text(stringResource(R.string.requests_search)) },
                        singleLine = true,
                        enabled = !state.loading && !state.busy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(onClick = { vm.load() }, enabled = !state.loading && !state.busy) {
                        Text(stringResource(R.string.search))
                    }
                }
                item { RequestListFilters(state.view, state.medium, !state.busy, vm::filters) }
                if (state.items.isEmpty() && !state.loading && state.failure == null)
                    item { Text(stringResource(R.string.requests_empty)) }
                items(state.items, key = { it.id }) { request ->
                    if (state.queue && request.status == "pending" && user.canManageRequests())
                        Row {
                            TextButton(
                                onClick = {
                                    decisionNote = ""
                                    decision = request to true
                                },
                                enabled = !state.busy,
                            ) {
                                Text(stringResource(R.string.requests_approve))
                            }
                            TextButton(
                                onClick = {
                                    decisionNote = ""
                                    decision = request to false
                                },
                                enabled = !state.busy,
                            ) {
                                Text(stringResource(R.string.requests_reject))
                            }
                        }
                    RequestCard(
                        request,
                        user,
                        state.busy,
                        onBookClick,
                        { cancel = request },
                        { details = request.id },
                    )
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(
                            onClick = { vm.load(state.page - 1) },
                            enabled = state.page > 1 && !state.loading && !state.busy,
                        ) {
                            Text(stringResource(R.string.requests_previous))
                        }
                        Text(
                            stringResource(R.string.requests_page, state.page, state.total),
                            Modifier.padding(top = 12.dp),
                        )
                        TextButton(
                            onClick = { vm.load(state.page + 1) },
                            enabled =
                                state.page.toLong() * 20 < state.total &&
                                    !state.loading &&
                                    !state.busy,
                        ) {
                            Text(stringResource(R.string.requests_next))
                        }
                    }
                }
            }
        }
    }
    decision?.let { (request, approve) ->
        AlertDialog(
            onDismissRequest = { decision = null },
            title = {
                Text(
                    stringResource(
                        if (approve) R.string.requests_approve else R.string.requests_reject
                    )
                )
            },
            text = {
                Column {
                    Text(request.title)
                    OutlinedTextField(
                        value = decisionNote,
                        onValueChange = { decisionNote = it.take(2000) },
                        label = { Text(stringResource(R.string.requests_decision_note)) },
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.decide(request, approve, decisionNote)
                        decision = null
                    },
                    enabled = !state.busy,
                ) {
                    Text(
                        stringResource(
                            if (approve) R.string.requests_approve else R.string.requests_reject
                        )
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { decision = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
    details?.let { id ->
        RequestDetailsSheet(
            id,
            user,
            { details = null },
            { vm.load(state.page) },
            onBookClick,
            { request ->
                details = null
                cancel = request
            },
        )
    }
    cancel?.let { request ->
        AlertDialog(
            onDismissRequest = { cancel = null },
            title = { Text(stringResource(R.string.requests_cancel_title)) },
            text = {
                Text(
                    stringResource(
                        if (request.download?.alwaysDeletesRemote == true)
                            R.string.requests_cancel_remote
                        else R.string.requests_cancel_description,
                        request.title,
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        cancel = null
                        vm.cancel(request)
                    },
                    enabled = !state.busy,
                ) {
                    Text(stringResource(R.string.requests_confirm_cancel))
                }
            },
            dismissButton = {
                TextButton(onClick = { cancel = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun RequestForm(
    draft: RequestDraft,
    busy: Boolean,
    onChange: (RequestDraft) -> Unit,
    onSubmit: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            draft.title,
            { onChange(draft.copy(title = it)) },
            label = { Text(stringResource(R.string.requests_title)) },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            draft.author,
            { onChange(draft.copy(author = it)) },
            label = { Text(stringResource(R.string.requests_author)) },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            draft.isbn,
            { onChange(draft.copy(isbn = it)) },
            label = { Text(stringResource(R.string.requests_isbn)) },
            isError = !validRequestIsbn(draft.isbn),
            singleLine = true,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            draft.language,
            { onChange(draft.copy(language = it)) },
            label = { Text(stringResource(R.string.requests_language)) },
            singleLine = true,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                !draft.audio,
                { onChange(draft.copy(audio = false)) },
                label = { Text(stringResource(R.string.requests_ebook)) },
                enabled = !busy,
            )
            FilterChip(
                draft.audio,
                { onChange(draft.copy(audio = true)) },
                label = { Text(stringResource(R.string.requests_audio)) },
                enabled = !busy,
            )
        }
        OutlinedTextField(
            draft.note,
            { onChange(draft.copy(note = it)) },
            label = { Text(stringResource(R.string.requests_note)) },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = onSubmit,
            enabled = draft.valid && !busy,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.requests_submit))
        }
    }
}

@Composable
private fun RequestCard(
    request: BookRequestItem,
    user: AuthUser,
    busy: Boolean,
    onBookClick: (Int) -> Unit,
    onCancel: () -> Unit,
    onDetails: () -> Unit,
) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(request.title, style = MaterialTheme.typography.titleMedium)
            if (request.authors.isNotEmpty())
                Text(
                    request.authors.joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium,
                )
            Text(
                stringResource(requestStatusLabel(request.status)),
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                stringResource(
                    if (request.mediaKind == "audiobook") R.string.requests_audio
                    else R.string.requests_ebook
                ),
                style = MaterialTheme.typography.labelMedium,
            )
            request.targetLibraryName?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            request.download?.let { download ->
                if (request.status == "downloading") {
                    val progress =
                        download.progressPercent.takeIf { it.isFinite() }?.coerceIn(0.0, 100.0)
                            ?: 0.0
                    LinearProgressIndicator(
                        progress = { (progress / 100).toFloat() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(stringResource(R.string.requests_progress, progress.toInt()))
                }
                if (download.releaseTitle.isNotBlank())
                    Text(download.releaseTitle, style = MaterialTheme.typography.bodySmall)
                download.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
            listOfNotNull(request.decisionNote, request.statusReason).distinct().forEach {
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
            request.matchedBookId
                ?.takeIf { request.status == "available" }
                ?.let { id ->
                    TextButton(onClick = { onBookClick(id) }) {
                        Text(stringResource(R.string.requests_open_book))
                    }
                }
            TextButton(
                onDetails,
                enabled = !busy,
                modifier = Modifier.testTag("request-details-open-${request.id}"),
            ) {
                Text(stringResource(R.string.requests_details))
            }
            if (request.canCancel(user))
                TextButton(onClick = onCancel, enabled = !busy) {
                    Text(stringResource(R.string.requests_cancel_title))
                }
        }
    }
}

internal fun requestStatusLabel(status: String): Int =
    when (status) {
        "pending" -> R.string.requests_pending
        "approved" -> R.string.requests_approved
        "rejected" -> R.string.requests_rejected
        "cancelled" -> R.string.requests_cancelled
        "searching" -> R.string.requests_searching
        "grabbed" -> R.string.requests_grabbed
        "downloading" -> R.string.requests_downloading
        "importing" -> R.string.requests_importing
        "needs_review" -> R.string.requests_review
        "available" -> R.string.requests_available
        "failed" -> R.string.requests_failed
        else -> R.string.requests_unknown
    }
