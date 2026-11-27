package com.bookorbit.feature.browse

import com.bookorbit.core.model.AuthorsPage
import com.bookorbit.core.model.BookCard
import com.bookorbit.core.model.BookQuery
import com.bookorbit.core.model.BooksPage
import com.bookorbit.core.model.Collection
import com.bookorbit.core.model.Library
import com.bookorbit.core.model.ScrollerBooks

import com.bookorbit.core.model.SearchResult
import com.bookorbit.core.model.SeriesBooksPage
import com.bookorbit.core.model.SeriesPage
import com.bookorbit.core.model.SmartScope
import com.bookorbit.core.network.ApiService

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json

/**
 * Read-side operations for the browse tabs. Thin wrapper over [ApiService] covering the
 * libraries/collections/smartScopes/authors/series/dashboard/catalog endpoints.
 */
@Singleton
class BrowseRepository @Inject constructor(
    private val api: ApiService,
    private val json: Json,
    private val progressDao: com.bookorbit.core.db.ReaderProgressDao,
) {
    suspend fun libraries(): List<Library> = api.getLibraries()

    suspend fun libraryBooks(libraryId: Int, query: BookQuery): BooksPage {
        val raw = api.getLibraryBooks(libraryId, query)
        val page = raw.copy(items = withSerialization(raw.items))
        val pending =
            page.items.flatMap { it.files }.map { it.id }.distinct().chunked(900)
                .flatMap { progressDao.getFiles(it) }
                .filter { it.dirty }
                .associateBy { it.fileId }
        return page.copy(
            items =
                page.items.map { book ->
                    val latest =
                        book.files.mapNotNull { pending[it.id] }.maxByOrNull { it.updatedAt }
                    book.copy(readingProgress = latest?.percentage ?: book.readingProgress, serializationBadge = book.serializationBadge)
                }
        )
    }

    private suspend fun withSerialization(books: List<BookCard>): List<BookCard> {
        val badges = try {
            books.map { it.id }.distinct().chunked(100).flatMap {
                api.serializationBadges(com.bookorbit.core.model.SerializationQuery(it))
            }.associateBy { it.bookId }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyMap()
        }
        return books.map { it.copy(serializationBadge = badges[it.id]) }
    }

    suspend fun search(q: String, limit: Int = 20): List<SearchResult> = api.searchBooks(q, limit)

    suspend fun smartScopes(): List<SmartScope> = api.getSmartScopes()

    suspend fun smartScopeBooks(id: Int, page: Int, size: Int): BooksPage =
        api.getSmartScopeBooks(id, page, size).let { it.copy(items = withSerialization(it.items)) }

    suspend fun collections(): List<Collection> = api.getCollections()

    suspend fun collectionBooks(id: Int, page: Int, size: Int): BooksPage =
        api.getCollectionBooks(id, page, size).let { it.copy(items = withSerialization(it.items)) }

    suspend fun authors(page: Int, size: Int): AuthorsPage = api.getAuthors(page = page, size = size)

    suspend fun authorBooks(id: Int, page: Int, size: Int): BooksPage =
        api.getAuthorBooks(id, page, size).let { it.copy(items = withSerialization(it.items)) }

    suspend fun series(page: Int, size: Int): SeriesPage = api.getSeries(page = page, size = size)

    suspend fun seriesBooks(seriesId: Int, page: Int, size: Int): SeriesBooksPage =
        api.getSeriesBooks(seriesId, page, size)

    suspend fun scroller(type: String, limit: Int = 20, smartScopeId: Int? = null): List<BookCard> =
        withSerialization(ScrollerBooks.decode(json, api.getScroller(type, limit, smartScopeId)))

    /** Catalog typeahead for the filter sheet (authors/genres/tags/languages). */
    suspend fun searchCatalog(kind: String, q: String): List<String> =
        if (q.isBlank()) emptyList()
        else api.searchCatalog(kind, q.trim()).mapNotNull { it.name }.filter { it.isNotBlank() }
}
