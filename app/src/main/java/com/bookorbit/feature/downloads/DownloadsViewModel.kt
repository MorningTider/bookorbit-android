package com.bookorbit.feature.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@HiltViewModel
class DownloadsViewModel
@Inject
constructor(
    private val repo: DownloadsRepository,
    private val browse: com.bookorbit.feature.browse.BrowseRepository,
    private val api: com.bookorbit.core.network.ApiService,
    private val session: com.bookorbit.core.auth.SessionManager,
) : ViewModel() {
    data class Suggestions(
        val books: List<com.bookorbit.core.model.BookCard> = emptyList(),
        val loading: Boolean = false,
        val busy: Boolean = false,
        val failed: Boolean = false,
    )

    private val _suggestions = MutableStateFlow(Suggestions())
    val suggestions = _suggestions.asStateFlow()
    private var generation = 0
    private var job: kotlinx.coroutines.Job? = null

    private fun owner() = session.serverUrl to session.currentUser?.id

    fun refreshSuggestions() {
        val account = owner()
        if (account.first == null || account.second == null || _suggestions.value.busy) return
        val version = ++generation
        job?.cancel()
        _suggestions.value = Suggestions(loading = true)
        job =
            viewModelScope.launch {
                try {
                    val books =
                        browse
                            .scroller(
                                com.bookorbit.core.model.ScrollerType.CONTINUE_READING,
                                limit = 12,
                            )
                            .take(12)
                            .filter { repo.get(it.id) == null }
                    if (version == generation && owner() == account)
                        _suggestions.value = Suggestions(books)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (version == generation && owner() == account)
                        _suggestions.value = Suggestions(failed = true)
                }
            }
    }

    fun downloadSuggestions(ids: List<Int>) {
        if (_suggestions.value.busy) return
        val account = owner()
        val selected = _suggestions.value.books.filter { it.id in ids }.take(12)
        if (selected.isEmpty() || account.first == null || account.second == null) return
        val version = ++generation
        job?.cancel()
        _suggestions.update { it.copy(busy = true, failed = false) }
        job =
            viewModelScope.launch {
                try {
                    for (book in selected) {
                        val detail = api.getBookDetail(book.id)
                        if (owner() != account || version != generation) return@launch
                        repo.startDownload(detail)
                        _suggestions.update {
                            it.copy(books = it.books.filterNot { row -> row.id == book.id })
                        }
                    }
                    _suggestions.update { it.copy(busy = false) }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (version == generation && owner() == account)
                        _suggestions.update { it.copy(busy = false, failed = true) }
                }
            }
    }

    private val _filter = MutableStateFlow(0)
    val filter = _filter.asStateFlow()
    @OptIn(ExperimentalCoroutinesApi::class)
    val downloads = filter.flatMapLatest { repo.pagedList(it) }.cachedIn(viewModelScope)

    fun filter(value: Int) {
        if (value in 0..3) _filter.value = value
    }

    fun delete(bookId: Int) {
        viewModelScope.launch { repo.delete(bookId) }
    }

    fun retry(bookId: Int) {
        viewModelScope.launch { repo.retryDownload(bookId) }
    }
}
