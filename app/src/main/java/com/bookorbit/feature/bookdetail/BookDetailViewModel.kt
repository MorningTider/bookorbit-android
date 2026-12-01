package com.bookorbit.feature.bookdetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.model.BookAnnotation
import com.bookorbit.core.model.BookDetail
import com.bookorbit.core.model.BookRecommendation
import com.bookorbit.core.model.CollectionWithMembership
import com.bookorbit.feature.downloads.DownloadsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val EDIT_METADATA_PERMISSION = "library_edit_metadata"

@HiltViewModel
class BookDetailViewModel
@Inject
constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: BookDetailRepository,
    private val downloads: DownloadsRepository,
    private val session: SessionManager,
    private val personalRatings: PersonalRatingRepository,
    private val upNext: com.bookorbit.feature.player.UpNextRepository? = null,
) : ViewModel() {

    val bookId: Int = savedStateHandle.get<Int>("id") ?: 0

    val downloadState =
        downloads
            .observe(bookId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    data class UiState(
        val personalRatings: Boolean = false,
        val halfStarRatings: Boolean = false,
        val ratingError: Boolean = false,
        val deleting: Boolean = false,
        val deleteError: Boolean = false,
        val deleted: Boolean = false,
        val metadataRefreshing: Boolean = false,
        val metadataError: Boolean = false,
        val metadataSaved: Boolean = false,
        val loading: Boolean = true,
        val error: Boolean = false,
        val book: BookDetail? = null,
        val authorBooks: List<BookRecommendation> = emptyList(),
        val recommendations: List<BookRecommendation> = emptyList(),
        val highlights: List<BookAnnotation> = emptyList(),
        /** File id to reading position (0-100), for the per-format progress chips. */
        val fileProgress: Map<Int, Double> = emptyMap(),
        val readingLog: com.bookorbit.core.model.BookReadingLog? = null,
        val logLoading: Boolean = false,
        val logError: Boolean = false,
        val statusUpdating: Boolean = false,
        val ratingUpdating: Boolean = false,
        val queued: Boolean = false,
        val queueError: Boolean = false,
        val follow: com.bookorbit.core.model.BookFollowResponse? = null,
        val serializationBadge: com.bookorbit.core.model.SerializationBadge? = null,
        val followBusy: Boolean = false,
        val followError: Boolean = false,
        val downloadError: Boolean = false,
    )

    data class CollectionsState(
        val loading: Boolean = false,
        val items: List<CollectionWithMembership> = emptyList(),
        val togglingId: Int? = null,
    )

    private val _ui = MutableStateFlow(UiState())
    val ui = _ui.asStateFlow()

    private val _collections = MutableStateFlow(CollectionsState())
    val collections = _collections.asStateFlow()

    val canDelete: Boolean =
        session.currentUser?.let { it.isSuperuser || "library_delete_books" in it.permissions } ==
            true

    val canEmail: Boolean = session.currentUser?.canEmailBooks() == true

    val canEditMetadata: Boolean =
        session.currentUser?.let { it.isSuperuser || EDIT_METADATA_PERMISSION in it.permissions }
            ?: false

    val canRate: Boolean
        get() = canEditMetadata || (_ui.value.personalRatings && session.currentUser != null)

    val canManageFollow: Boolean =
        session.currentUser?.let {
            it.isSuperuser ||
                it.permissions.any { permission ->
                    permission in
                        setOf(
                            "library_upload",
                            "book_request_self_fulfill",
                            "library_edit_metadata",
                        )
                }
        } ?: false

    private var localAtFetch: Map<Int, com.bookorbit.core.db.ReaderProgressEntity>? = null
    private var remoteProgress = emptyList<com.bookorbit.core.model.BookFileProgress>()
    private var localProgress = emptyList<com.bookorbit.core.db.ReaderProgressEntity>()
    private var progressObserver: kotlinx.coroutines.Job? = null

    init {
        val owner = session.serverUrl to session.currentUser?.id
        viewModelScope.launch {
            try {
                val info = personalRatings.capabilities()
                if (owner == (session.serverUrl to session.currentUser?.id))
                    _ui.update {
                        it.copy(
                            personalRatings = "personal-book-rating" in info.features,
                            halfStarRatings =
                                "personal-book-rating" in info.features &&
                                    "half-star-ratings" in info.features,
                        )
                    }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {}
        }
        load()
    }

    fun deleteLibraryBook() {
        val user = session.currentUser ?: return
        if (
            !(user.isSuperuser || "library_delete_books" in user.permissions) ||
                _ui.value.deleting ||
                _ui.value.deleted ||
                _ui.value.metadataRefreshing ||
                _ui.value.deleting ||
                _ui.value.deleted
        )
            return
        val owner = session.serverUrl to user.id
        _ui.update { it.copy(deleting = true, deleteError = false) }
        viewModelScope.launch {
            try {
                repo.deleteBook(bookId)
                if (owner == (session.serverUrl to session.currentUser?.id))
                    _ui.update { it.copy(deleting = false, deleted = true) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                if (owner == (session.serverUrl to session.currentUser?.id))
                    _ui.update { it.copy(deleting = false, deleteError = true) }
            }
        }
    }

    fun beginMetadataEdit() {
        _ui.update { it.copy(metadataSaved = false, metadataError = false) }
    }

    fun saveMetadata(body: kotlinx.serialization.json.JsonObject) {
        val user = session.currentUser ?: return
        if (
            !(user.isSuperuser || EDIT_METADATA_PERMISSION in user.permissions) ||
                _ui.value.metadataRefreshing ||
                _ui.value.deleting ||
                _ui.value.deleted ||
                body.isEmpty()
        )
            return
        val owner = session.serverUrl to user.id
        _ui.update {
            it.copy(metadataRefreshing = true, metadataError = false, metadataSaved = false)
        }
        viewModelScope.launch {
            try {
                repo.editMetadata(bookId, body)
                if (owner == (session.serverUrl to session.currentUser?.id)) {
                    _ui.update { it.copy(metadataRefreshing = false, metadataSaved = true) }
                    load()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                if (owner == (session.serverUrl to session.currentUser?.id))
                    _ui.update { it.copy(metadataRefreshing = false, metadataError = true) }
            }
        }
    }

    fun refreshMetadata() {
        val user = session.currentUser ?: return
        if (
            !(user.isSuperuser || EDIT_METADATA_PERMISSION in user.permissions) ||
                _ui.value.metadataRefreshing ||
                _ui.value.deleting ||
                _ui.value.deleted
        )
            return
        val owner = session.serverUrl to user.id
        _ui.update { it.copy(metadataRefreshing = true, metadataError = false) }
        viewModelScope.launch {
            try {
                repo.refreshMetadata(bookId)
                if (owner == (session.serverUrl to session.currentUser?.id)) {
                    _ui.update { it.copy(metadataRefreshing = false) }
                    load()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                if (owner == (session.serverUrl to session.currentUser?.id))
                    _ui.update { it.copy(metadataRefreshing = false, metadataError = true) }
            }
        }
    }

    fun load() {
        _ui.update { it.copy(loading = true, error = false) }
        viewModelScope.launch {
            val book = loadedBook()
            if (book == null) {
                _ui.update { it.copy(loading = false, error = true) }
                return@launch
            }
            _ui.update { it.copy(loading = false, book = book) }
            // Recommendations load independently; failures are non-fatal.
            launch {
                val authorBooks = runCatching { repo.authorBooks(bookId) }.getOrDefault(emptyList())
                _ui.update { it.copy(authorBooks = authorBooks) }
            }
            launch {
                val recs = runCatching { repo.recommendations(bookId) }.getOrDefault(emptyList())
                _ui.update { it.copy(recommendations = recs) }
            }
            launch {
                val highlights = runCatching { repo.highlights(bookId) }.getOrDefault(emptyList())
                _ui.update { it.copy(highlights = highlights) }
            }
            progressObserver?.cancel()
            progressObserver = launch {
                repo.observeProgress(book.files.map { it.id }).collect { rows ->
                    localProgress = rows
                    _ui.update {
                        it.copy(
                            fileProgress =
                                repo.displayedProgress(remoteProgress, rows, localAtFetch)
                        )
                    }
                }
            }
            refreshReadingState()
        }
    }

    fun addToUpNext() {
        val book = _ui.value.book ?: return
        viewModelScope.launch {
            try {
                upNext?.add(book)
                _ui.update { it.copy(queued = true, queueError = false) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                _ui.update { it.copy(queueError = true) }
            }
        }
    }

    fun refreshFollow() {
        viewModelScope.launch {
            try {
                val badge = repo.serialization(bookId)
                _ui.update { it.copy(serializationBadge = badge) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {}
        }
        viewModelScope.launch {
            try {
                val response = repo.follow(bookId)
                _ui.update { it.copy(follow = response, followError = false) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                _ui.update { it.copy(followError = true) }
            }
        }
    }

    fun saveFollow(settings: com.bookorbit.core.model.BookFollowSettings) {
        if (!canManageFollow || _ui.value.followBusy) return
        _ui.update { it.copy(followBusy = true, followError = false) }
        viewModelScope.launch {
            try {
                val response = repo.saveFollow(bookId, settings)
                val book = repo.detail(bookId)
                _ui.update { it.copy(follow = response, book = book) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                _ui.update { it.copy(followError = true) }
            } finally {
                _ui.update { it.copy(followBusy = false) }
            }
        }
    }

    fun checkFollow() = runFollow("check")

    fun updateFollow() = runFollow("update")

    private fun runFollow(operation: String) {
        if (!canManageFollow) return
        if (_ui.value.followBusy) return
        _ui.update { it.copy(followBusy = true, followError = false) }
        viewModelScope.launch {
            try {
                repo.runFollow(bookId, operation)
                val response = repo.follow(bookId)
                _ui.update { it.copy(follow = response) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                _ui.update { it.copy(followError = true) }
            } finally {
                _ui.update { it.copy(followBusy = false) }
            }
        }
    }

    fun refreshReadingState() {
        refreshFollow()
        viewModelScope.launch {
            val book = _ui.value.book ?: return@launch
            val snapshot = repo.localProgress(book.files.map { it.id }).associateBy { it.fileId }
            runCatching { repo.bookProgress(bookId) }
                .onSuccess {
                    remoteProgress = it
                    localAtFetch = snapshot
                }
            _ui.update {
                it.copy(
                    fileProgress =
                        repo.displayedProgress(remoteProgress, localProgress, localAtFetch)
                )
            }
        }
        loadReadingLog()
    }

    fun loadReadingLog(append: Boolean = false) {
        if (_ui.value.logLoading) return
        val current = _ui.value.readingLog
        val page = if (append && current != null) current.page + 1 else 1
        _ui.update { it.copy(logLoading = true, logError = false) }
        viewModelScope.launch {
            try {
                val result = repo.readingLog(bookId, page)
                _ui.update {
                    it.copy(
                        readingLog =
                            result.copy(
                                items =
                                    if (append)
                                        (current?.items.orEmpty() + result.items).distinctBy { row
                                            ->
                                            row.id
                                        }
                                    else result.items
                            )
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                _ui.update { it.copy(logError = true) }
            } finally {
                _ui.update { it.copy(logLoading = false) }
            }
        }
    }

    fun setStatus(status: String) {
        _ui.update { it.copy(statusUpdating = true) }
        viewModelScope.launch {
            runCatching { repo.setReadStatus(bookId, status) }
            reloadBook()
            _ui.update { it.copy(statusUpdating = false) }
        }
    }

    fun setPersonalRating(rating: Double?) {
        val server = session.serverUrl ?: return
        val user = session.currentUser ?: return
        val owner = server to user.id
        if (
            !_ui.value.personalRatings ||
                !canRate ||
                _ui.value.ratingUpdating ||
                !com.bookorbit.core.model.validPersonalRating(rating, _ui.value.halfStarRatings)
        )
            return
        _ui.update { it.copy(ratingUpdating = true, ratingError = false) }
        viewModelScope.launch {
            try {
                personalRatings.save(bookId, rating, _ui.value.halfStarRatings, owner)
                if (owner == (session.serverUrl to session.currentUser?.id)) reloadBook()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                if (owner == (session.serverUrl to session.currentUser?.id))
                    _ui.update { it.copy(ratingError = true) }
            } finally {
                if (owner == (session.serverUrl to session.currentUser?.id))
                    _ui.update { it.copy(ratingUpdating = false) }
            }
        }
    }

    fun setRating(rating: Int?) {
        if (_ui.value.personalRatings) {
            setPersonalRating(rating?.toDouble())
            return
        }
        if (!canEditMetadata || _ui.value.ratingUpdating) return
        _ui.update { it.copy(ratingUpdating = true) }
        viewModelScope.launch {
            runCatching { repo.setRating(bookId, rating) }
            reloadBook()
            _ui.update { it.copy(ratingUpdating = false) }
        }
    }

    fun loadCollections() {
        _collections.update { it.copy(loading = true) }
        viewModelScope.launch {
            val items = runCatching { repo.collectionsForBook(bookId) }.getOrDefault(emptyList())
            _collections.update { it.copy(loading = false, items = items) }
        }
    }

    fun toggleCollection(collectionId: Int, isMember: Boolean) {
        _collections.update { it.copy(togglingId = collectionId) }
        viewModelScope.launch {
            runCatching {
                if (isMember) repo.removeFromCollection(collectionId, bookId)
                else repo.addToCollection(collectionId, bookId)
            }
            // Refresh membership + the book's collection chips.
            val items =
                runCatching { repo.collectionsForBook(bookId) }
                    .getOrDefault(_collections.value.items)
            _collections.update { it.copy(togglingId = null, items = items) }
            reloadBook()
        }
    }

    fun startDownload(selectedIds: List<Int>? = null) {
        val book = _ui.value.book ?: return
        _ui.update { it.copy(downloadError = false) }
        viewModelScope.launch {
            try {
                downloads.startDownload(book, selectedIds)
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (_: Exception) {
                _ui.update { it.copy(downloadError = true) }
            }
        }
    }

    fun removeDownload() {
        viewModelScope.launch { downloads.delete(bookId) }
    }

    private suspend fun reloadBook() {
        val book = loadedBook()
        if (book != null) _ui.update { it.copy(book = book) }
    }

    /**
     * Server detail if reachable, else the offline-downloaded copy, with any not-yet-synced local
     * rating/read-status overlaid so a queued offline edit never appears to be lost or reverted.
     */
    private suspend fun loadedBook(): BookDetail? {
        val book = runCatching { repo.detail(bookId) }.getOrNull() ?: downloads.cachedBook(bookId)
        return book?.let { personalRatings.overlay(repo.applyPending(it)) }
    }
}
