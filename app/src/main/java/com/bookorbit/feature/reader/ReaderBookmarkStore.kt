package com.bookorbit.feature.reader

import android.content.Context
import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.model.BookBookmark
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal data class BookmarkOperation(
    val id: Int,
    val cfi: String? = null,
    val title: String = "",
    val fileId: Int? = null,
)

@Serializable
internal data class BookmarkSnapshot(
    val items: List<BookBookmark> = emptyList(),
    val pending: List<BookmarkOperation> = emptyList(),
)

@Singleton
class ReaderBookmarkStore
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val session: SessionManager,
    private val json: Json,
) {
    internal val ownerScope: String
        get() = "${session.dataScope}-${session.currentUser?.id ?: "signed-out"}"

    private fun preferences() =
        context.getSharedPreferences("bookmarks-$ownerScope", Context.MODE_PRIVATE)

    internal fun read(bookId: Int): BookmarkSnapshot =
        preferences().getString("book-$bookId", null)?.let {
            json.decodeFromString<BookmarkSnapshot>(it)
        } ?: BookmarkSnapshot()

    internal fun write(bookId: Int, snapshot: BookmarkSnapshot) {
        val preferences = preferences()
        val pending = preferences.getStringSet("pending", emptySet()).orEmpty().toMutableSet()
        if (snapshot.pending.isEmpty()) pending.remove(bookId.toString())
        else pending.add(bookId.toString())
        check(
            preferences
                .edit()
                .putString(
                    "book-$bookId",
                    json.encodeToString(BookmarkSnapshot.serializer(), snapshot),
                )
                .putStringSet("pending", pending)
                .commit()
        )
    }

    internal fun pendingBooks(): List<Int> =
        preferences().getStringSet("pending", emptySet()).orEmpty().take(100).mapNotNull {
            it.toIntOrNull()
        }
}
