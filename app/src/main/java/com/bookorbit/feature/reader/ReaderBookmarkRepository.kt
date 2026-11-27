package com.bookorbit.feature.reader

import com.bookorbit.core.model.BookBookmark
import com.bookorbit.core.model.CreateBookBookmark
import com.bookorbit.core.network.ApiService
import javax.inject.Inject
import javax.inject.Singleton

/** Ebook bookmarks, shared with the web reader and other clients. */
@Singleton
class ReaderBookmarkRepository
@Inject
constructor(
    private val api: ApiService,
    private val store: ReaderBookmarkStore? = null,
    private val scheduler: com.bookorbit.core.sync.SyncScheduler? = null,
) {
    private val lock = kotlinx.coroutines.sync.Mutex()

    suspend fun list(bookId: Int): List<BookBookmark> =
        all(bookId).filter { it.cfi?.startsWith("epubcfi(") == true }

    suspend fun local(bookId: Int): List<BookBookmark> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            store?.read(bookId)?.items.orEmpty()
        }

    suspend fun all(bookId: Int): List<BookBookmark> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            lock.lock()
            try {
                val owner = store?.ownerScope
                val local = store?.read(bookId) ?: BookmarkSnapshot()
                val fresh =
                    try {
                        api.getBookmarks(bookId)
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        local.items
                    }
                if (store?.ownerScope != owner)
                    throw kotlinx.coroutines.CancellationException("Account changed")
                val items = overlay(fresh, local.pending, bookId)
                store?.write(bookId, local.copy(items = items))
                items
            } finally {
                lock.unlock()
            }
        }

    suspend fun add(bookId: Int, cfi: String, title: String): BookBookmark =
        addAt(bookId, cfi, title, null)

    suspend fun addAt(bookId: Int, cfi: String, title: String, fileId: Int?): BookBookmark =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            if (store == null)
                return@withContext api.createBookmark(
                    bookId,
                    CreateBookBookmark(cfi, title, fileId),
                )
            lock.lock()
            try {
                val old = store.read(bookId)
                old.items
                    .firstOrNull { it.cfi == cfi }
                    ?.let {
                        return@withContext it
                    }
                val id = minOf(0, old.items.minOfOrNull { it.id } ?: 0) - 1
                val item = BookBookmark(id, bookId, cfi, title)
                store.write(
                    bookId,
                    BookmarkSnapshot(
                        old.items + item,
                        old.pending + BookmarkOperation(id, cfi, title, fileId),
                    ),
                )
                scheduler?.schedule()
                item
            } finally {
                lock.unlock()
            }
        }

    suspend fun delete(bookId: Int, id: Int) =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            if (store == null) return@withContext api.deleteBookmark(bookId, id)
            lock.lock()
            try {
                val old = store.read(bookId)
                val pending =
                    old.pending
                        .filterNot { it.id == id }
                        .let { if (id > 0) it + BookmarkOperation(id) else it }
                store.write(bookId, BookmarkSnapshot(old.items.filterNot { it.id == id }, pending))
                scheduler?.schedule()
            } finally {
                lock.unlock()
            }
        }

    suspend fun flushPending(): Boolean =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val storage = store ?: return@withContext false
            lock.lock()
            try {
                val owner = storage.ownerScope
                for (bookId in storage.pendingBooks()) {
                    if (storage.ownerScope != owner) return@withContext true
                    var snapshot = storage.read(bookId)
                    for (op in snapshot.pending) {
                        try {
                            if (op.cfi != null) {
                                val created =
                                    api.createBookmark(
                                        bookId,
                                        CreateBookBookmark(op.cfi, op.title, op.fileId),
                                    )
                                snapshot =
                                    snapshot.copy(
                                        items =
                                            snapshot.items.filterNot {
                                                it.id == op.id || it.id == created.id
                                            } + created
                                    )
                            } else api.deleteBookmark(bookId, op.id)
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: retrofit2.HttpException) {
                            if (e.code() != 404 || op.cfi != null) return@withContext true
                        } catch (_: Exception) {
                            return@withContext true
                        }
                        if (storage.ownerScope != owner) return@withContext true
                        snapshot = snapshot.copy(pending = snapshot.pending.filterNot { it == op })
                        storage.write(bookId, snapshot)
                    }
                }
                storage.pendingBooks().isNotEmpty()
            } finally {
                lock.unlock()
            }
        }

    private fun overlay(
        base: List<BookBookmark>,
        ops: List<BookmarkOperation>,
        bookId: Int,
    ): List<BookBookmark> {
        var items = base
        for (op in ops) items =
            if (op.cfi == null) items.filterNot { it.id == op.id }
            else
                items.filterNot { it.id == op.id || it.cfi == op.cfi } +
                    BookBookmark(op.id, bookId, op.cfi, op.title)
        return items
    }
}

object BookmarkNames {
    /** "Chapter 4 · 37%", or just "37%" when the book has no chapter titles. */
    fun default(chapterTitle: String?, percent: Int): String {
        val chapter = chapterTitle?.trim()?.takeIf { it.isNotEmpty() } ?: return "$percent%"
        return "$chapter · $percent%"
    }
}
