package com.bookorbit.feature.downloads

import android.content.Context
import android.util.AtomicFile
import com.bookorbit.core.model.BookDetail
import com.bookorbit.core.model.BookFileRef
import com.bookorbit.core.model.BookFiles
import com.bookorbit.feature.player.PlaybackQueue
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

internal object DownloadSelection {
    data class Chapter(val title: String, val fileIds: Set<Int>)

    fun candidates(book: BookDetail): List<BookFileRef> =
        book.files
            .filter {
                it.format?.lowercase() in BookFiles.AUDIO_FORMATS ||
                    BookFiles.isOpenableEbook(it.format)
            }
            .distinctBy { it.id }

    fun files(book: BookDetail, selected: List<Int>?): List<BookFileRef> {
        if (selected == null) return BookFiles.downloadableFiles(book)
        val ids = selected.toSet()
        return candidates(book).filter { it.id in ids }
    }

    fun chapters(book: BookDetail): List<Chapter> {
        val audio = BookFiles.audioFiles(book)
        val raw = book.audioMetadata?.chapters.orEmpty()
        if (audio.isEmpty() || raw.isEmpty()) return emptyList()
        if (audio.size == 1) return raw.map { Chapter(it.title, setOf(audio.single().id)) }
        if (
            audio.any {
                it.durationSeconds?.let { seconds -> seconds.isFinite() && seconds > 0 } != true
            }
        )
            return emptyList()
        val total = PlaybackQueue.totalDurationSec(audio)
        if (!total.isFinite()) return emptyList()
        val ranges = PlaybackQueue.chapterRanges(PlaybackQueue.resolveChapters(book, total), total)
        val ends = DoubleArray(audio.size)
        audio.forEachIndexed { index, file ->
            ends[index] = (ends.getOrNull(index - 1) ?: 0.0) + file.durationSeconds!!
        }
        var first = 0
        return ranges.map { range ->
            while (first < ends.lastIndex && ends[first] <= range.startSec) first++
            val ids = mutableSetOf<Int>()
            var index = first
            while (
                index < audio.size && (if (index == 0) 0.0 else ends[index - 1]) < range.endSec
            ) {
                ids.add(audio[index].id)
                index++
            }
            Chapter(range.title, ids)
        }
    }

    private fun marker(context: Context, scope: String, bookId: Int) =
        AtomicFile(File(DownloadFolders.internalDir(context, scope, bookId), "selection.json"))

    suspend fun read(context: Context, scope: String, bookId: Int, json: Json): List<Int>? =
        withContext(Dispatchers.IO) {
            val file = marker(context, scope, bookId)
            if (!file.baseFile.exists()) return@withContext null
            file.openRead().bufferedReader().use {
                json.decodeFromString(ListSerializer(Int.serializer()), it.readText())
            }
        }

    suspend fun write(context: Context, scope: String, bookId: Int, ids: List<Int>, json: Json) =
        withContext(Dispatchers.IO) {
            val file = marker(context, scope, bookId)
            file.baseFile.parentFile?.let { check(it.mkdirs() || it.isDirectory) }
            val output = file.startWrite()
            try {
                output.write(
                    json.encodeToString(ListSerializer(Int.serializer()), ids).toByteArray()
                )
                file.finishWrite(output)
            } catch (error: Throwable) {
                file.failWrite(output)
                throw error
            }
        }
}
