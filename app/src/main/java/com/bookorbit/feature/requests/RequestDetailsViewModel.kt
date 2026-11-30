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

enum class RequestDetailFailure {
    NETWORK,
    UNAVAILABLE,
    CONFLICT,
}

@HiltViewModel
class RequestDetailsViewModel
@Inject
constructor(private val api: ApiService, private val session: SessionManager) : ViewModel() {
    data class State(
        val item: BookRequestItem? = null,
        val loading: Boolean = false,
        val busy: Boolean = false,
        val failure: RequestDetailFailure? = null,
        val changes: Int = 0,
    )

    private val _ui = MutableStateFlow(State())
    val ui = _ui.asStateFlow()
    private var job: Job? = null
    private var generation = 0
    private var id = 0
    private var account: Pair<String, Int>? = null

    private fun owner(): Pair<String, Int>? {
        val server = session.serverUrl ?: return null
        val user = session.currentUser ?: return null
        return server to user.id
    }

    fun open(requestId: Int) {
        close()
        if (requestId <= 0 || session.currentUser?.canUseRequests() != true) return
        account = owner() ?: return
        id = requestId
        refresh()
    }

    fun refresh() {
        if (id <= 0 || _ui.value.busy || account != owner()) return
        val version = ++generation
        val requestId = id
        job?.cancel()
        _ui.update { it.copy(loading = true, failure = null) }
        job =
            viewModelScope.launch {
                try {
                    val item = api.bookRequest(requestId)
                    if (current(version, requestId))
                        _ui.update { it.copy(item = item, loading = false) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (current(version, requestId))
                        _ui.update { it.copy(item = null, loading = false, failure = failure(e)) }
                }
            }
    }

    fun hidden(value: Boolean) {
        val item = _ui.value.item ?: return
        val user = session.currentUser ?: return
        if (_ui.value.busy || _ui.value.loading || account != owner() || !user.canUseRequests())
            return
        if (value && !item.canHide(user) || !value && !item.dismissed) return
        val version = ++generation
        val requestId = id
        job?.cancel()
        _ui.update { it.copy(busy = true, failure = null) }
        job =
            viewModelScope.launch {
                try {
                    val result =
                        if (value) api.hideBookRequest(requestId)
                        else api.restoreBookRequest(requestId)
                    if (current(version, requestId))
                        _ui.update {
                            it.copy(item = result, busy = false, changes = it.changes + 1)
                        }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (current(version, requestId))
                        _ui.update { it.copy(item = null, busy = false, failure = failure(e)) }
                }
            }
    }

    private fun current(version: Int, requestId: Int): Boolean {
        if (version != generation || id != requestId) return false
        if (account != owner()) {
            close()
            return false
        }
        return true
    }

    private fun failure(e: Exception) =
        when ((e as? HttpException)?.code()) {
            401,
            403,
            404 -> RequestDetailFailure.UNAVAILABLE
            400,
            409 -> RequestDetailFailure.CONFLICT
            else -> RequestDetailFailure.NETWORK
        }

    fun close() {
        generation++
        job?.cancel()
        id = 0
        account = null
        _ui.value = State()
    }
}
