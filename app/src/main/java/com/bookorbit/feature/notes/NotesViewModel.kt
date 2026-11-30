package com.bookorbit.feature.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.model.HubAnnotation
import com.bookorbit.core.network.ApiService
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val PAGE_SIZE = 30

@HiltViewModel
class NotesViewModel
@Inject
constructor(private val api: ApiService, private val session: SessionManager) : ViewModel() {
    data class UiState(
        val items: List<HubAnnotation> = emptyList(),
        val total: Int = 0,
        val page: Int = 1,
        val query: String = "",
        val onlyWithNotes: Boolean = false,
        val oldestFirst: Boolean = false,
        val loading: Boolean = true,
        val error: Boolean = false,
    ) {
        val canLoadMore: Boolean
            get() = page.toLong() * PAGE_SIZE < total
    }

    private val _ui = MutableStateFlow(UiState())
    val ui = _ui.asStateFlow()
    private var job: Job? = null
    private var generation = 0
    private var dataOwner: Pair<String?, Int?>? = null

    private fun owner() = session.serverUrl to session.currentUser?.id

    fun setQuery(query: String) {
        _ui.update { it.copy(query = query.take(200)) }
        generation++
        job?.cancel()
        job =
            viewModelScope.launch {
                delay(350)
                reload()
            }
    }

    fun setOnlyWithNotes(value: Boolean) {
        _ui.update { it.copy(onlyWithNotes = value) }
        reload()
    }

    fun setOldestFirst(value: Boolean) {
        _ui.update { it.copy(oldestFirst = value) }
        reload()
    }

    fun refresh() = reload()

    fun reload() = loadPage(1)

    fun loadMore() {
        if (_ui.value.canLoadMore) loadPage(_ui.value.page + 1)
    }

    fun previous() {
        if (_ui.value.page > 1) loadPage(_ui.value.page - 1)
    }

    private fun loadPage(page: Int) {
        val account = owner()
        if (account.first == null || account.second == null) return
        if (dataOwner != null && dataOwner != account) _ui.value = UiState()
        dataOwner = account
        val version = ++generation
        job?.cancel()
        val filters = _ui.value
        _ui.update { it.copy(loading = true, error = false) }
        job =
            viewModelScope.launch {
                try {
                    val result =
                        api.getAnnotationHub(
                            page,
                            PAGE_SIZE,
                            search = filters.query.trim().ifBlank { null },
                            hasNote = true.takeIf { filters.onlyWithNotes },
                            sortDir = if (filters.oldestFirst) "asc" else "desc",
                        )
                    if (version == generation && owner() == account)
                        _ui.update {
                            it.copy(
                                items = result.items,
                                total = result.total,
                                page = result.page,
                                loading = false,
                                error = false,
                            )
                        }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (version == generation && owner() == account)
                        _ui.update { it.copy(loading = false, error = true) }
                }
            }
    }
}
