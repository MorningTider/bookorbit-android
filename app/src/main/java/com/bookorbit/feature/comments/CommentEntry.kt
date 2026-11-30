package com.bookorbit.feature.comments

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.bookorbit.R
import com.bookorbit.core.model.BookComment
import com.bookorbit.core.network.ApiService
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@HiltViewModel
class CommentEntryViewModel
@Inject
constructor(private val api: ApiService, private val reads: CommentReadStore) : ViewModel() {
    data class Notice(val count: Int = 0, val more: Boolean = false)

    private val _notice = MutableStateFlow(Notice())
    val notice = _notice.asStateFlow()
    private var job: Job? = null
    private var rows: List<BookComment> = emptyList()
    private var snapshot: CommentReadStore.Snapshot? = null
    private var hasMore = false
    private var generation = 0

    init {
        viewModelScope.launch {
            combine(reads.changes, reads.account) { _, _ -> Unit }.collect { recount() }
        }
    }

    fun refresh(bookId: Int, target: CommentTarget) {
        val current =
            reads.snapshot(bookId, target)
                ?: run {
                    stop()
                    return
                }
        if (snapshot == current && job?.isActive == true) return
        stop()
        val ticket = generation
        snapshot = current
        job =
            viewModelScope.launch {
                try {
                    val result =
                        api.getBookComments(
                            bookId,
                            target.scope,
                            target.fileId,
                            if (target.scope == "chapter") target.chapterHref else null,
                            if (target.scope == "paragraph") target.cfi else null,
                        )
                    if (ticket != generation || !reads.isCurrent(current)) return@launch
                    rows = result.items
                    hasMore = result.nextCursor != null
                    recount()
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    if (ticket == generation) _notice.value = Notice()
                }
            }
    }

    private suspend fun recount() {
        val current = snapshot ?: return
        val ticket = generation
        if (!reads.isCurrent(current)) {
            _notice.value = Notice()
            return
        }
        val after = reads.watermark(current)
        if (ticket != generation || !reads.isCurrent(current)) return
        val count = newCommentIds(rows, after, current.userId).size
        _notice.value = Notice(count, count > 0 && hasMore && rows.all { it.id > after })
    }

    fun stop() {
        generation++
        job?.cancel()
        rows = emptyList()
        snapshot = null
        hasMore = false
        _notice.value = Notice()
    }
}

@Composable
fun CommentEntry(
    bookId: Int,
    target: CommentTarget = CommentTarget(),
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    vm: CommentEntryViewModel = hiltViewModel(key = "comment-entry:$bookId:${target.scope}"),
) {
    val notice by vm.notice.collectAsStateWithLifecycle()
    LaunchedEffect(bookId, target, enabled) {
        if (enabled) vm.refresh(bookId, target) else vm.stop()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (enabled) vm.refresh(bookId, target) }
    DisposableEffect(vm, bookId, target) { onDispose { vm.stop() } }
    TextButton(onClick = onClick, enabled = enabled, modifier = modifier) {
        Text(
            stringResource(
                when (target.scope) {
                    "chapter" -> R.string.comments_chapter
                    "paragraph" -> R.string.comments_paragraph
                    else -> R.string.comments_reviews
                }
            )
        )
        if (notice.count > 0)
            Text(
                " · " +
                    stringResource(
                        R.string.comments_new_count,
                        notice.count.toString() + if (notice.more) "+" else "",
                    )
            )
    }
}
