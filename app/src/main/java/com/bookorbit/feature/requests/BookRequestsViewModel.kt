package com.bookorbit.feature.requests

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.network.ApiService
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

enum class RequestFailure {
    NETWORK,
    PERMISSION,
    UNSUPPORTED,
    INVALID,
    CONFLICT,
}

data class RequestDraft(
    val title: String = "",
    val author: String = "",
    val isbn: String = "",
    val language: String = "",
    val note: String = "",
    val audio: Boolean = false,
) {
    val valid: Boolean
        get() = title.isNotBlank() && validRequestIsbn(isbn)

    fun payload(): SubmitBookRequest {
        val normalized = isbn.filterNot { it.isWhitespace() || it == '-' }.uppercase()
        return SubmitBookRequest(
            title.trim(),
            if (audio) "audiobook" else "ebook",
            author.trim().takeIf { it.isNotEmpty() }?.let { listOf(it) }.orEmpty(),
            isbn13 = normalized.takeIf { it.length == 13 },
            isbn10 = normalized.takeIf { it.length == 10 },
            language = language.trim().takeIf { it.isNotEmpty() },
            note = note.trim().takeIf { it.isNotEmpty() },
        )
    }
}

@HiltViewModel
class BookRequestsViewModel
@Inject
constructor(private val api: ApiService, private val session: SessionManager) : ViewModel() {
    data class State(
        val items: List<BookRequestItem> = emptyList(),
        val total: Int = 0,
        val page: Int = 1,
        val query: String = "",
        val loading: Boolean = false,
        val busy: Boolean = false,
        val failure: RequestFailure? = null,
        val submitted: Boolean? = null,
        val draft: RequestDraft = RequestDraft(),
    )

    private val _ui = MutableStateFlow(State())
    val ui = _ui.asStateFlow()
    private var loadJob: Job? = null
    private var writeJob: Job? = null
    private var generation = 0
    private var writeGeneration = 0

    private fun owner() = session.currentUser?.id?.let { session.serverUrl to it }

    fun query(value: String) {
        _ui.update { it.copy(query = value.take(200)) }
    }

    fun draft(value: RequestDraft) {
        _ui.update {
            it.copy(
                draft =
                    value.copy(
                        title = value.title.take(500),
                        author = value.author.take(255),
                        isbn = value.isbn.take(30),
                        language = value.language.take(20),
                        note = value.note.take(2000),
                    ),
                submitted = null,
            )
        }
    }

    fun load(page: Int = 1) {
        if (page < 1) return
        val account = owner() ?: return
        if (session.currentUser?.canUseRequests() != true) return
        val version = ++generation
        val query = _ui.value.query.trim()
        loadJob?.cancel()
        _ui.update { it.copy(loading = true, failure = null) }
        loadJob =
            viewModelScope.launch {
                try {
                    val result = api.bookRequests(page, 20, query.takeIf { it.isNotEmpty() })
                    if (version == generation && owner() == account)
                        _ui.update {
                            it.copy(
                                items = result.items,
                                total = result.total,
                                page = page,
                                loading = false,
                            )
                        }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (version == generation && owner() == account)
                        _ui.update { it.copy(loading = false, failure = classify(e)) }
                }
            }
    }

    fun submit() {
        val state = _ui.value
        if (state.busy || !state.draft.valid || session.currentUser?.canUseRequests() != true)
            return
        mutate { api.submitBookRequest(state.draft.payload()) }
    }

    fun cancel(item: BookRequestItem) {
        val user = session.currentUser ?: return
        if (!item.canCancel(user) || _ui.value.busy) return
        mutate {
            api.cancelBookRequest(item.id, CancelBookRequest())
            null
        }
    }

    private fun mutate(action: suspend () -> BookRequestResult?) {
        val account = owner() ?: return
        val version = ++writeGeneration
        _ui.update { it.copy(busy = true, failure = null, submitted = null) }
        writeJob =
            viewModelScope.launch {
                try {
                    val result = action()
                    if (owner() == account && version == writeGeneration) {
                        _ui.update {
                            it.copy(
                                busy = false,
                                submitted = result?.subscribed,
                                draft = if (result != null) RequestDraft() else it.draft,
                                query = if (result != null) "" else it.query,
                            )
                        }
                        load()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (owner() == account && version == writeGeneration)
                        _ui.update { it.copy(busy = false, failure = classify(e)) }
                }
            }
    }

    private fun classify(e: Exception): RequestFailure =
        when ((e as? HttpException)?.code()) {
            401,
            403 -> RequestFailure.PERMISSION
            404,
            405 -> RequestFailure.UNSUPPORTED
            400,
            422 -> RequestFailure.INVALID
            409 -> RequestFailure.CONFLICT
            else -> RequestFailure.NETWORK
        }

    fun close() {
        generation++
        writeGeneration++
        loadJob?.cancel()
        writeJob?.cancel()
        _ui.update { it.copy(loading = false, busy = false) }
    }
}
