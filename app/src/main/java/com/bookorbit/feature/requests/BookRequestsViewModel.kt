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
    val candidate: RequestCandidate? = null,
) {
    val valid: Boolean
        get() = title.isNotBlank() && validRequestIsbn(isbn)

    fun payload(): SubmitBookRequest {
        val normalized = isbn.filterNot { it.isWhitespace() || it == '-' }.uppercase()
        return SubmitBookRequest(
            title.trim(),
            if (audio) "audiobook" else "ebook",
            candidate?.authors?.take(50)?.map { it.take(255) }
                ?: author.trim().takeIf { it.isNotEmpty() }?.let { listOf(it) }.orEmpty(),
            isbn13 = normalized.takeIf { it.length == 13 },
            isbn10 = normalized.takeIf { it.length == 10 },
            language = language.trim().takeIf { it.isNotEmpty() },
            note = note.trim().takeIf { it.isNotEmpty() },
            providerKey = candidate?.provider,
            providerId = candidate?.providerId,
            coverUrl =
                candidate?.coverUrl?.takeIf {
                    it.length <= 2048 && (it.startsWith("https://") || it.startsWith("http://"))
                },
            subtitle = candidate?.subtitle?.take(500),
            publishedYear = candidate?.publishedYear?.takeIf { it in 0..9999 },
        )
    }
}

@HiltViewModel
class BookRequestsViewModel
@Inject
constructor(private val api: ApiService, private val session: SessionManager) : ViewModel() {
    data class State(
        val queue: Boolean = false,
        val items: List<BookRequestItem> = emptyList(),
        val total: Int = 0,
        val page: Int = 1,
        val query: String = "",
        val view: RequestListView = RequestListView.ALL,
        val medium: RequestMedium = RequestMedium.ALL,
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

    private var dataOwner: Pair<String, Int>? = null

    private fun owner(): Pair<String, Int>? {
        val user = session.currentUser ?: return null
        val server = session.serverUrl ?: return null
        return server to user.id
    }

    fun queue(enabled: Boolean) {
        if (_ui.value.busy || (enabled && session.currentUser?.canManageRequests() != true)) return
        _ui.update {
            it.copy(
                queue = enabled,
                items = emptyList(),
                total = 0,
                page = 1,
                view = RequestListView.ALL,
            )
        }
        load()
    }

    fun decide(item: BookRequestItem, approve: Boolean, note: String) {
        if (
            !_ui.value.queue ||
                _ui.value.busy ||
                item.status != "pending" ||
                session.currentUser?.canManageRequests() != true
        )
            return
        mutate {
            val body = DecideBookRequest(note.trim().take(2000).takeIf { it.isNotEmpty() })
            if (approve) api.approveRequest(item.id, body) else api.rejectRequest(item.id, body)
            null
        }
    }

    fun query(value: String) {
        _ui.update { it.copy(query = value.take(200)) }
    }

    fun filters(view: RequestListView, medium: RequestMedium) {
        if (_ui.value.busy) return
        _ui.update {
            it.copy(view = view, medium = medium, items = emptyList(), total = 0, page = 1)
        }
        load()
    }

    fun draft(value: RequestDraft) {
        _ui.update {
            it.copy(
                draft =
                    value.copy(
                        candidate =
                            value.candidate?.takeIf {
                                value.title == _ui.value.draft.title &&
                                    value.author == _ui.value.draft.author &&
                                    value.isbn == _ui.value.draft.isbn &&
                                    value.language == _ui.value.draft.language &&
                                    value.audio == _ui.value.draft.audio
                            },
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

    fun choose(candidate: RequestCandidate, audio: Boolean) {
        if (
            _ui.value.busy ||
                candidate.provider.length !in 1..50 ||
                candidate.providerId.length !in 1..255 ||
                candidate.title.length !in 1..500
        )
            return
        _ui.update {
            it.copy(
                draft =
                    RequestDraft(
                        title = candidate.title.take(500),
                        author = candidate.authors.joinToString(", ").take(255),
                        isbn = (candidate.isbn13 ?: candidate.isbn10).orEmpty().take(30),
                        language = candidate.language.orEmpty().take(20),
                        audio = audio,
                        candidate = candidate,
                    ),
                submitted = null,
            )
        }
    }

    fun load(page: Int = 1) {
        if (page < 1) return
        val account = owner() ?: return
        if (session.currentUser?.canUseRequests() != true) return
        if (dataOwner != null && dataOwner != account) {
            close()
            _ui.value = State()
            dataOwner = account
        }
        dataOwner = account
        val version = ++generation
        val filters = _ui.value
        val query = filters.query.trim()
        loadJob?.cancel()
        _ui.update { it.copy(loading = true, failure = null) }
        loadJob =
            viewModelScope.launch {
                try {
                    val result =
                        (if (filters.queue && session.currentUser?.canManageRequests() == true)
                            api::requestQueue
                        else api::bookRequests)(
                            page,
                            20,
                            query.takeIf { it.isNotEmpty() },
                            filters.view.wire,
                            filters.medium.wire,
                        )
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
                                view = if (result != null) RequestListView.ALL else it.view,
                                medium = if (result != null) RequestMedium.ALL else it.medium,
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
