package com.bookorbit.feature.player

import android.content.Context
import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.model.*
import com.bookorbit.core.network.ApiService
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable data class UpNextBook(val id: Int, val title: String)

@Serializable
data class UpNextState(val books: List<UpNextBook> = emptyList(), val autoSeries: Boolean = false)

object UpNextOrder {
    fun add(items: List<UpNextBook>, book: UpNextBook): List<UpNextBook> {
        require(items.size < 100 || items.any { it.id == book.id })
        return items.filterNot { it.id == book.id } + book
    }

    fun move(items: List<UpNextBook>, id: Int, delta: Int): List<UpNextBook> {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return items
        return items.toMutableList().apply {
            val book = removeAt(index)
            add((index + delta).coerceIn(0, size), book)
        }
    }
}

@Singleton
class UpNextRepository
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val session: SessionManager,
    private val api: ApiService,
    private val json: Json,
) {
    private val lock = Mutex()
    private val _state = MutableStateFlow(UpNextState())
    val state = _state.asStateFlow()

    private fun preferences() =
        context.getSharedPreferences(
            "up-next-${session.dataScope}-${session.currentUser?.id ?: "signed-out"}",
            Context.MODE_PRIVATE,
        )

    private fun read() =
        preferences().getString("state", null)?.let { json.decodeFromString<UpNextState>(it) }
            ?: UpNextState()

    suspend fun refresh() = withContext(Dispatchers.IO) { lock.withLock { _state.value = read() } }

    private suspend fun change(block: (UpNextState) -> UpNextState) =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val next = block(read())
                check(
                    preferences()
                        .edit()
                        .putString("state", json.encodeToString(UpNextState.serializer(), next))
                        .commit()
                )
                _state.value = next
            }
        }

    suspend fun add(book: BookDetail) {
        require(BookFiles.isAudiobook(book))
        change {
            it.copy(books = UpNextOrder.add(it.books, UpNextBook(book.id, book.title.orEmpty())))
        }
    }

    suspend fun remove(id: Int) = change {
        it.copy(books = it.books.filterNot { row -> row.id == id })
    }

    suspend fun move(id: Int, delta: Int) = change {
        it.copy(books = UpNextOrder.move(it.books, id, delta))
    }

    suspend fun autoSeries(value: Boolean) = change { it.copy(autoSeries = value) }

    suspend fun next(current: BookDetail): Int? {
        refresh()
        state.value.books
            .firstOrNull { it.id != current.id }
            ?.let {
                return it.id
            }
        if (!state.value.autoSeries || current.seriesName == null || current.seriesIndex == null)
            return null
        val filter = buildJsonObject {
            put("type", "group")
            put("op", "AND")
            putJsonArray("rules") {
                add(
                    buildJsonObject {
                        put("type", "rule")
                        put("field", "series")
                        put("operator", "eq")
                        put("value", current.seriesName)
                    }
                )
                add(
                    buildJsonObject {
                        put("type", "rule")
                        put("field", "seriesIndex")
                        put("operator", "gt")
                        put("value", current.seriesIndex)
                    }
                )
                add(
                    buildJsonObject {
                        put("type", "rule")
                        put("field", "format")
                        put("operator", "includesAny")
                        putJsonArray("value") { BookFiles.AUDIO_FORMATS.forEach { add(it) } }
                    }
                )
                add(
                    buildJsonObject {
                        put("type", "group")
                        put("op", "OR")
                        putJsonArray("rules") {
                            listOf("isUnread", "isInProgress").forEach { operation ->
                                add(
                                    buildJsonObject {
                                        put("type", "rule")
                                        put("field", "readProgress")
                                        put("operator", operation)
                                    }
                                )
                            }
                        }
                    }
                )
            }
        }
        return api.queryBooks(
                BookQuery(
                    sort = listOf(SortSpec("seriesIndex", "asc")),
                    pagination = Pagination(0, 10),
                    filter = filter,
                )
            )
            .items
            .firstOrNull { it.id != current.id && (it.readingProgress ?: 0.0) < 99.5 }
            ?.id
    }
}
