package com.bookorbit.feature.reader

import android.content.Context
import com.bookorbit.R
import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.model.BookDetail
import com.bookorbit.core.model.BookFileRef
import com.bookorbit.core.model.BookFiles
import com.bookorbit.core.network.ApiService
import com.bookorbit.core.storage.LocalRef
import com.bookorbit.core.storage.exists
import com.bookorbit.core.storage.openInputStream
import com.bookorbit.feature.downloads.DownloadsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Resolves a book to a readable local file for the WebView: the host owns all networking; the
 * WebView only ever sees local bytes. Prefers an offline download (wired in the downloads task) and
 * otherwise fetches once to a reader cache reused on reopen.
 */
@Singleton
class ReaderSource
@Inject
constructor(
    private val api: ApiService,
    private val downloads: DownloadsRepository,
    private val session: SessionManager,
    @ApplicationContext private val context: Context,
) {
    data class ResolvedFile(val ref: LocalRef, val format: String, val fileId: Int)

    suspend fun acknowledgeRead(bookId: Int, fileId: Int, ref: LocalRef) =
        withContext(Dispatchers.IO) {
            val userId = session.currentUser?.id ?: return@withContext
            val badge =
                api.serializationBadges(com.bookorbit.core.model.SerializationQuery(listOf(bookId)))
                    .firstOrNull { it.fileId == fileId && it.viewerId == userId && it.unreadUpdate }
                    ?: return@withContext
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            ref.openInputStream(context).use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            if (hash != badge.fileHash || session.currentUser?.id != userId) return@withContext
            api.acknowledgeSerialization(
                com.bookorbit.core.model.SerializationRead(userId, fileId, badge.revision, hash)
            )
            Unit
        }

    /** Resolve the foliate-readable file for a book to a local file. */
    suspend fun resolve(book: BookDetail, requestedFileId: Int? = null): ResolvedFile {
        val ref =
            (if (requestedFileId != null)
                book.files.firstOrNull {
                    it.id == requestedFileId && BookFiles.isReadableEbook(it.format)
                }
            else BookFiles.readableFile(book))
                ?: throw IllegalStateException("This book has no readable file.")
        return resolveFile(book, ref)
    }

    /** Resolve the PDF file for a book to a local file (native PDF reader). */
    suspend fun resolvePdf(book: BookDetail, requestedFileId: Int? = null): ResolvedFile {
        val ref =
            (if (requestedFileId != null)
                book.files.firstOrNull {
                    it.id == requestedFileId && BookFiles.isPdfFormat(it.format)
                }
            else BookFiles.pdfFile(book))
                ?: throw IllegalStateException("This book has no PDF file.")
        return resolveFile(book, ref)
    }

    /**
     * Resolve a specific book file to a local file: an offline download wins, otherwise it is
     * fetched once into a reader cache reused on reopen. The host owns all networking.
     */
    suspend fun resolveFile(book: BookDetail, ref: BookFileRef): ResolvedFile =
        withContext(Dispatchers.IO) {
            val format = ref.format?.lowercase().orEmpty()
            val ext = format.filter { it.isLetterOrDigit() }.ifEmpty { "bin" }

            val managed =
                downloads.localFiles(book.id)[ref.id]?.let(LocalRef::parse)?.takeIf {
                    it.exists(context)
                }
            val cacheDir =
                File(
                        context.cacheDir,
                        "reader-cache/${fontDigest("${session.serverUrl}|${session.currentUser?.id}")}",
                    )
                    .apply { mkdirs() }
            val dest = File(cacheDir, "${book.id}-${ref.id}.$ext")
            val versionFile = File(cacheDir, "${dest.name}.sha256")
            val size = ref.sizeBytes
            val remoteHash =
                try {
                    api.importFileVersion(ref.id).sha256.takeIf {
                        it.matches(Regex("[a-f0-9]{64}"))
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            val cachedHash = versionFile.takeIf { it.isFile }?.readText()?.trim()
            if (remoteHash != null) {
                if (
                    dest.isFile &&
                        cachedHash == remoteHash &&
                        sha256(LocalRef.PlainFile(dest)) == remoteHash
                )
                    return@withContext ResolvedFile(LocalRef.PlainFile(dest), format, ref.id)
                if (managed != null && sha256(managed) == remoteHash)
                    return@withContext ResolvedFile(managed, format, ref.id)
            } else {
                if (
                    dest.isFile &&
                        cachedHash?.matches(Regex("[a-f0-9]{64}")) == true &&
                        sha256(LocalRef.PlainFile(dest)) == cachedHash
                )
                    return@withContext ResolvedFile(LocalRef.PlainFile(dest), format, ref.id)
                if (managed != null) return@withContext ResolvedFile(managed, format, ref.id)
                if (dest.isFile && (size == null || size <= 0 || dest.length() == size))
                    return@withContext ResolvedFile(LocalRef.PlainFile(dest), format, ref.id)
            }

            val temporary = File(cacheDir, "${dest.name}.${java.util.UUID.randomUUID()}.part")
            try {
                api.serveFile(ref.id).use { body ->
                    body.byteStream().use { input ->
                        temporary.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                if (size != null && size > 0 && temporary.length() != size) {
                    throw java.io.IOException(
                        context.getString(R.string.reader_download_incomplete)
                    )
                }
                val downloadedHash = sha256(LocalRef.PlainFile(temporary))
                if (remoteHash != null && downloadedHash != remoteHash)
                    throw java.io.IOException(
                        context.getString(R.string.reader_download_incomplete)
                    )
                check(temporary.renameTo(dest)) {
                    context.getString(R.string.reader_download_finalize)
                }
                versionFile.writeText(downloadedHash)
            } finally {
                temporary.delete()
            }
            ResolvedFile(LocalRef.PlainFile(dest), format, ref.id)
        }

    private fun sha256(ref: LocalRef): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        ref.openInputStream(context).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val size = input.read(buffer)
                if (size < 0) break
                digest.update(buffer, 0, size)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
