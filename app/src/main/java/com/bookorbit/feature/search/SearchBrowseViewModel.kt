package com.bookorbit.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.model.*
import com.bookorbit.core.network.ApiService
import com.bookorbit.feature.library.filters.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

enum class SearchBrowseKind {
    READING,
    FINISHED,
    AUDIO,
    COMICS,
}

internal fun browseQuery(kind: SearchBrowseKind, page: Int, size: Int): BookQuery {
    val filters =
        when (kind) {
            SearchBrowseKind.READING -> LibraryFilters(readStatus = listOf("reading", "rereading"))
            SearchBrowseKind.FINISHED -> LibraryFilters(readStatus = listOf("read"))
            SearchBrowseKind.AUDIO -> LibraryFilters(formats = BookFiles.AUDIO_FORMATS.sorted())
            SearchBrowseKind.COMICS -> LibraryFilters(formats = listOf("cbz", "cbr", "cb7"))
        }
    return buildBookQuery(filters, LibrarySort(), page, size)
}

@HiltViewModel
class SearchBrowseViewModel
@Inject
constructor(private val api: ApiService, private val session: SessionManager) : ViewModel() {
    data class State(
        val counts: Map<SearchBrowseKind, Int?> = emptyMap(),
        val selected: SearchBrowseKind? = null,
        val genres: List<SearchGenre> = emptyList(),
        val genresFailed: Boolean = false,
        val genrePage: Int = 0,
        val genreTotal: Int = 0,
        val selectedGenre: SearchGenre? = null,
        val items: List<BookCard> = emptyList(),
        val total: Int = 0,
        val page: Int = 1,
        val loading: Boolean = false,
        val failed: Boolean = false,
    )

    private val _ui = MutableStateFlow(State())
    val ui = _ui.asStateFlow()
    private var job: Job? = null
    private var generation = 0

    private fun owner() = session.serverUrl to session.currentUser?.id

    fun open() {
        val account = owner()
        if (account.first == null || account.second == null) return
        job?.cancel()
        val version = ++generation
        _ui.value = State(loading = true)
        job =
            viewModelScope.launch {
                val counts =
                    SearchBrowseKind.entries.associateWith { kind ->
                        try {
                            api.queryBooks(browseQuery(kind, 1, 1)).total
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            null
                        }
                    }
                var genresFailed = false
                val genres =
                    try {
                        api.searchBrowseGenres()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        genresFailed = true
                        SearchGenrePage()
                    }
                if (version == generation && account == owner())
                    _ui.value =
                        State(
                            counts = counts,
                            genres = genres.items,
                            genrePage = genres.page,
                            genreTotal = genres.total,
                            genresFailed = genresFailed,
                        )
            }
    }

    fun genresPage(page: Int) {
        if (page < 0) return
        val account = owner()
        if (account.first == null || account.second == null) return
        job?.cancel()
        val version = ++generation
        _ui.update { it.copy(loading = true, genresFailed = false) }
        job =
            viewModelScope.launch {
                try {
                    val result = api.searchBrowseGenres(page = page)
                    if (version == generation && account == owner())
                        _ui.update {
                            it.copy(
                                genres = result.items,
                                genrePage = result.page,
                                genreTotal = result.total,
                                loading = false,
                            )
                        }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (version == generation && account == owner())
                        _ui.update { it.copy(loading = false, genresFailed = true) }
                }
            }
    }

    fun select(kind: SearchBrowseKind, page: Int = 1) = load(kind, null, page)

    fun selectGenre(genre: SearchGenre, page: Int = 1) = load(null, genre, page)

    fun page(page: Int) {
        val state = _ui.value
        if (state.selectedGenre != null) selectGenre(state.selectedGenre, page)
        else state.selected?.let { select(it, page) }
    }

    private fun load(kind: SearchBrowseKind?, genre: SearchGenre?, page: Int) {
        if (page < 1) return
        val account = owner()
        if (account.first == null || account.second == null) return
        job?.cancel()
        val version = ++generation
        _ui.update {
            it.copy(
                selected = kind,
                selectedGenre = genre,
                items = emptyList(),
                page = page,
                loading = true,
                failed = false,
            )
        }
        job =
            viewModelScope.launch {
                try {
                    val result =
                        if (genre != null)
                            api.searchGenreBooks(
                                genre.id,
                                buildBookQuery(LibraryFilters(), LibrarySort(), page, 30),
                            )
                        else api.queryBooks(browseQuery(requireNotNull(kind), page, 30))
                    if (version == generation && account == owner())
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
                } catch (_: Exception) {
                    if (version == generation && account == owner())
                        _ui.update { it.copy(loading = false, failed = true) }
                }
            }
    }
}
