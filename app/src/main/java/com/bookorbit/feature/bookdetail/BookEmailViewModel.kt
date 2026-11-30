package com.bookorbit.feature.bookdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.model.AuthUser
import com.bookorbit.core.model.BookDetail
import com.bookorbit.core.model.BookFiles
import com.bookorbit.core.network.ApiService
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.Serializable

internal fun AuthUser.canEmailBooks() = isSuperuser || "email_send" in permissions

@Serializable data class BookEmailRecipient(val id: Int, val name: String, val email: String)

@Serializable
data class SendBookEmail(
    val bookIds: List<Int>,
    val recipientIds: List<Int>,
    val fileId: Int? = null,
)

@Serializable data class BookEmailAccepted(val queued: Int)

internal fun emailBookFiles(book: BookDetail) =
    book.files
        .filter { it.format?.lowercase() in BookFiles.EBOOK_OPENABLE + "djvu" }
        .distinctBy { it.id }

@HiltViewModel
class BookEmailViewModel
@Inject
constructor(private val api: ApiService, private val session: SessionManager) : ViewModel() {
    data class State(
        val recipients: List<BookEmailRecipient> = emptyList(),
        val selected: Set<Int> = emptySet(),
        val fileId: Int? = null,
        val loading: Boolean = true,
        val busy: Boolean = false,
        val failed: Boolean = false,
        val queued: Int? = null,
    )

    private val _ui = MutableStateFlow(State())
    val ui = _ui.asStateFlow()
    private var job: Job? = null
    private var generation = 0
    private var account: Pair<String?, Int?>? = null
    private var book: BookDetail? = null

    private fun owner() = session.serverUrl to session.currentUser?.id

    fun open(value: BookDetail) {
        close()
        if (session.currentUser?.canEmailBooks() != true) return
        account = owner()
        book = value
        val version = generation
        val current = account
        _ui.value = State()
        job =
            viewModelScope.launch {
                try {
                    val recipients = api.bookEmailRecipients()
                    if (version == generation && owner() == current)
                        _ui.value = State(recipients = recipients, loading = false)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (version == generation && owner() == current)
                        _ui.value = State(loading = false, failed = true)
                }
            }
    }

    fun toggle(id: Int) {
        if (_ui.value.busy || _ui.value.loading || _ui.value.recipients.none { it.id == id }) return
        _ui.update {
            it.copy(selected = if (id in it.selected) it.selected - id else it.selected + id)
        }
    }

    fun file(id: Int?) {
        if (
            _ui.value.busy ||
                id != null &&
                    book?.let { emailBookFiles(it).none { file -> file.id == id } } != false
        )
            return
        _ui.update { it.copy(fileId = id) }
    }

    fun send() {
        val value = book ?: return
        if (emailBookFiles(value).isEmpty()) return
        val current = account ?: return
        val state = _ui.value
        if (
            session.currentUser?.canEmailBooks() != true ||
                owner() != current ||
                state.loading ||
                state.busy ||
                state.selected.isEmpty() ||
                state.queued != null
        )
            return
        val version = ++generation
        _ui.update { it.copy(busy = true, failed = false) }
        job =
            viewModelScope.launch {
                try {
                    val result =
                        api.sendBookEmail(
                            SendBookEmail(listOf(value.id), state.selected.sorted(), state.fileId)
                        )
                    if (version == generation && owner() == current)
                        _ui.update { it.copy(busy = false, queued = result.queued) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (version == generation && owner() == current)
                        _ui.update { it.copy(busy = false, failed = true) }
                }
            }
    }

    fun close() {
        generation++
        job?.cancel()
    }
}
