package com.bookorbit.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.bookorbit.core.model.BookCard
import com.bookorbit.core.model.Library
import com.bookorbit.core.paging.BookPagingSource
import com.bookorbit.core.paging.DEFAULT_PAGE_SIZE
import com.bookorbit.feature.browse.BrowseRepository
import com.bookorbit.feature.library.filters.CatalogKind
import com.bookorbit.feature.library.filters.FilterPrefsStore
import com.bookorbit.feature.library.filters.LibraryFilters
import com.bookorbit.feature.library.filters.LibrarySort
import com.bookorbit.feature.library.filters.StoredFilterPrefs
import com.bookorbit.feature.library.filters.buildBookQuery
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch

@HiltViewModel
class LibrariesViewModel
@Inject
constructor(
    private val repo: BrowseRepository,
    private val prefsStore: FilterPrefsStore,
    private val progress: com.bookorbit.feature.reader.ReaderProgressRepository,
) : ViewModel() {

    private val _libraries = MutableStateFlow<List<Library>>(emptyList())
    val libraries = _libraries.asStateFlow()

    /**
     * Where loading the library list stands, so the screen can show an error instead of spinning
     * forever.
     */
    enum class Status {
        LOADING,
        READY,
        EMPTY,
        ERROR,
    }

    private val _status = MutableStateFlow(Status.LOADING)
    val status = _status.asStateFlow()

    private val _selectedId = MutableStateFlow<Int?>(null)
    val selectedId = _selectedId.asStateFlow()

    private val _filters = MutableStateFlow(LibraryFilters())
    val filters = _filters.asStateFlow()

    private val _display = MutableStateFlow(com.bookorbit.feature.library.filters.LibraryDisplay())
    val display = _display.asStateFlow()

    private val _sort = MutableStateFlow(LibrarySort())
    val sort = _sort.asStateFlow()

    private val refreshGeneration = MutableStateFlow(0L)

    fun refreshBooks() {
        refreshGeneration.value += 1
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val books: Flow<PagingData<BookCard>> =
        combine(_selectedId, _filters, _sort, refreshGeneration, _display) {
                id,
                filters,
                sort,
                generation,
                display ->
                Triple(id, filters, sort) to (display.groupSeries to generation)
            }
            .distinctUntilChanged()
            .flatMapLatest { (selection, grouping) ->
                val (id, filters, sort) = selection
                if (id == null) emptyFlow() else pagerFor(id, filters, sort, grouping.first)
            }
            .cachedIn(viewModelScope)

    init {
        loadLibraries()
    }

    suspend fun awaitReadingProgress() = progress.awaitReports()

    fun loadLibraries() {
        _status.value = Status.LOADING
        viewModelScope.launch {
            val result = runCatching { repo.libraries() }
            val libs = result.getOrDefault(emptyList())
            _libraries.value = libs
            _status.value =
                when {
                    result.isFailure -> Status.ERROR
                    libs.isEmpty() -> Status.EMPTY
                    else -> Status.READY
                }
            if (_selectedId.value == null) {
                libs.firstOrNull()?.id?.let { selectLibrary(it) }
            }
        }
    }

    fun selectLibrary(id: Int) {
        _selectedId.value = id
        viewModelScope.launch {
            val prefs = prefsStore.load(id)
            _filters.value = prefs.filters
            _sort.value = prefs.sort
            _display.value = prefs.display
        }
    }

    fun applyFilters(filters: LibraryFilters, sort: LibrarySort) {
        _filters.value = filters
        _sort.value = sort
        _selectedId.value?.let { id ->
            viewModelScope.launch {
                prefsStore.save(id, StoredFilterPrefs(filters, sort, _display.value))
            }
        }
    }

    fun applyDisplay(value: com.bookorbit.feature.library.filters.LibraryDisplay) {
        _display.value = value.copy(columns = value.columns.coerceIn(2, 3))
        _selectedId.value?.let { id ->
            viewModelScope.launch {
                prefsStore.save(id, StoredFilterPrefs(_filters.value, _sort.value, _display.value))
            }
        }
    }

    suspend fun searchCatalog(kind: CatalogKind, query: String): List<String> =
        repo.searchCatalog(kind.path, query)

    private fun pagerFor(
        libraryId: Int,
        filters: LibraryFilters,
        sort: LibrarySort,
        grouped: Boolean,
    ): Flow<PagingData<BookCard>> =
        Pager(
                config =
                    PagingConfig(
                        DEFAULT_PAGE_SIZE,
                        initialLoadSize = DEFAULT_PAGE_SIZE,
                        enablePlaceholders = false,
                    )
            ) {
                BookPagingSource(DEFAULT_PAGE_SIZE) { page, size ->
                    val query =
                        buildBookQuery(filters, sort, page, size)
                            .copy(collapseSeries = if (grouped) true else null)
                    val result = repo.libraryBooks(libraryId, query)
                    Triple(result.items, result.total, result.size)
                }
            }
            .flow
}
