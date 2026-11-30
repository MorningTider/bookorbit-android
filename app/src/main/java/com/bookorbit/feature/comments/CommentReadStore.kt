package com.bookorbit.feature.comments

import android.content.Context
import android.util.AtomicFile
import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.model.BookComment
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal fun commentReadKey(target: CommentTarget, threadId: Int?): String {
    val fields =
        listOf(
            target.scope,
            target.fileId?.toString(),
            if (target.scope == "chapter") target.chapterHref else null,
            if (target.scope == "paragraph") target.cfi else null,
            threadId?.toString(),
        )
    return fields.joinToString("") { value ->
        if (value == null) "-1:" else "${value.length}:$value"
    }
}

internal fun newCommentIds(rows: List<BookComment>, after: Int, userId: Int): Set<Int> =
    rows
        .asSequence()
        .filter { it.id > after && it.userId != userId && !it.deleted }
        .map { it.id }
        .toSet()

@Singleton
class CommentReadStore
@Inject
constructor(@ApplicationContext private val context: Context, private val session: SessionManager) {
    data class Snapshot(val owner: String, val bookId: Int, val target: String, val userId: Int)

    private val writes = Mutex()
    private val _changes = MutableStateFlow(0L)
    val changes = _changes.asStateFlow()
    val account = session.state

    private fun digest(value: String) =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") {
            "%02x".format(it)
        }

    private fun owner(): String? =
        session.currentUser?.let { user ->
            session.serverUrl?.let { digest("${it.trimEnd('/')}|${user.id}") }
        }

    fun snapshot(bookId: Int, target: CommentTarget, threadId: Int? = null): Snapshot? {
        if (bookId <= 0) return null
        val owner = owner() ?: return null
        return Snapshot(
            owner,
            bookId,
            digest(commentReadKey(target, threadId)),
            session.currentUser?.id ?: return null,
        )
    }

    fun isCurrent(snapshot: Snapshot) = owner() == snapshot.owner

    private fun file(snapshot: Snapshot) =
        AtomicFile(
            File(
                context.filesDir,
                "comment-reads/${snapshot.owner}/${snapshot.bookId}/${snapshot.target}",
            )
        )

    suspend fun watermark(snapshot: Snapshot): Int =
        withContext(Dispatchers.IO) { writes.withLock { read(snapshot) } }

    private fun read(snapshot: Snapshot): Int =
        runCatching {
                file(snapshot).openRead().use { input ->
                    val bytes = ByteArray(16)
                    val length = input.read(bytes)
                    if (length <= 0) 0
                    else bytes.decodeToString(0, length).trim().toIntOrNull()?.coerceAtLeast(0) ?: 0
                }
            }
            .getOrDefault(0)

    suspend fun markViewed(snapshot: Snapshot, through: Int) =
        withContext(Dispatchers.IO) {
            writes.withLock {
                if (!isCurrent(snapshot) || through <= read(snapshot)) return@withLock
                val marker = file(snapshot)
                marker.baseFile.parentFile?.let { check(it.mkdirs() || it.isDirectory) }
                val output = marker.startWrite()
                try {
                    output.write(through.toString().toByteArray())
                    currentCoroutineContext().ensureActive()
                    if (!isCurrent(snapshot)) {
                        marker.failWrite(output)
                        return@withLock
                    }
                    marker.finishWrite(output)
                    _changes.value += 1
                } catch (error: Throwable) {
                    marker.failWrite(output)
                    throw error
                }
            }
        }
}
