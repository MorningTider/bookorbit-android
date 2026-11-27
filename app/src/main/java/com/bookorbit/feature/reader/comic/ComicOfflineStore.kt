package com.bookorbit.feature.reader.comic

import android.content.Context
import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.network.ApiService
import com.bookorbit.feature.downloads.DownloadFolders
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable private data class ComicManifest(val fileId: Int, val count: Int, val hash: String)

data class OfflineComic(val count: Int, val directory: String)

@Singleton
class ComicOfflineStore
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val session: SessionManager,
    private val api: ApiService,
    private val json: Json,
) {
    private fun root(bookId: Int, fileId: Int) =
        File(DownloadFolders.internalDir(context, session.dataScope, bookId), "comic-$fileId")

    suspend fun sizeBytes(bookId: Int, fileId: Int): Long =
        withContext(Dispatchers.IO) {
            root(bookId, fileId).walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }

    suspend fun available(bookId: Int, fileId: Int): OfflineComic? =
        withContext(Dispatchers.IO) {
            val folder = root(bookId, fileId)
            val manifest = File(folder, "manifest.json")
            if (!manifest.isFile) return@withContext null
            val data = json.decodeFromString<ComicManifest>(manifest.readText())
            if (data.fileId != fileId || data.count !in 1..50000) return@withContext null
            OfflineComic(data.count, folder.absolutePath)
        }

    suspend fun download(bookId: Int, fileId: Int, onProgress: suspend (Int, Int) -> Unit) =
        withContext(Dispatchers.IO) {
            val scope = session.dataScope
            val userId = session.currentUser?.id
            val hash = api.importFileVersion(fileId).sha256
            require(hash.matches(Regex("[a-f0-9]{64}")))
            val count = api.getComicPageCount(fileId).pageCount
            require(count in 1..50000)
            val directory = root(bookId, fileId)
            val staging = File(directory.parentFile, "comic-$fileId-$hash.part").apply { mkdirs() }
            for (page in 0 until count) {
                ensureActive()
                check(session.dataScope == scope && session.currentUser?.id == userId)
                val file = File(staging, "$page.img")
                if (!file.isFile || file.length() == 0L) {
                    val temporary = File(staging, "$page.tmp")
                    try {
                        api.comicPage(fileId, page).use { body ->
                            require(body.contentType()?.type == "image")
                            body.byteStream().use { input ->
                                temporary.outputStream().use { output ->
                                    val buffer = ByteArray(64 * 1024)
                                    var written = 0L
                                    while (true) {
                                        ensureActive()
                                        val size = input.read(buffer)
                                        if (size < 0) break
                                        written += size
                                        require(written <= 32L * 1024 * 1024)
                                        output.write(buffer, 0, size)
                                    }
                                    require(written > 0)
                                }
                            }
                        }
                        check(temporary.renameTo(file))
                    } finally {
                        temporary.delete()
                    }
                }
                onProgress(page + 1, count)
            }
            check(
                api.importFileVersion(fileId).sha256 == hash &&
                    session.dataScope == scope &&
                    session.currentUser?.id == userId
            )
            File(staging, "manifest.json")
                .writeText(
                    json.encodeToString(
                        ComicManifest.serializer(),
                        ComicManifest(fileId, count, hash),
                    )
                )
            val previous = File(directory.parentFile, "comic-$fileId.previous")
            if (previous.exists()) check(previous.deleteRecursively())
            if (directory.exists()) check(directory.renameTo(previous))
            if (!staging.renameTo(directory)) {
                previous.renameTo(directory)
                throw java.io.IOException("Unable to publish offline comic")
            }
            previous.deleteRecursively()
        }
}
