package com.bookorbit.feature.downloads

import com.bookorbit.core.model.*
import org.junit.Assert.*
import org.junit.Test

class DownloadSelectionTest {
    private fun book(files: List<BookFileRef>, chapters: List<AudiobookChapter>? = null) =
        BookDetail(
            1,
            1,
            "Library",
            "active",
            "now",
            files = files,
            audioMetadata = AudioMetadata(chapters = chapters),
        )

    private fun file(
        id: Int,
        format: String,
        duration: Double? = null,
        role: String = "supplementary",
    ) = BookFileRef(id, format, role, durationSeconds = duration)

    @Test
    fun `format choices exclude incidental images and keep server order while deduplicating ids`() {
        val book =
            book(
                listOf(
                    file(1, "jpg", role = "primary"),
                    file(2, "epub"),
                    file(3, "pdf"),
                    file(4, "m4b"),
                    file(2, "epub"),
                )
            )
        assertEquals(listOf(2, 3, 4), DownloadSelection.candidates(book).map { it.id })
        assertEquals(
            listOf(2, 3),
            DownloadSelection.files(book, listOf(3, 2, 2, 1, 99)).map { it.id },
        )
        assertEquals(
            listOf(2),
            BookFiles.downloadableFiles(book.copy(files = book.files.take(3))).map { it.id },
        )
        assertTrue(DownloadSelection.files(book, emptyList()).isEmpty())
    }

    @Test
    fun `a chapter spanning two files includes both and exact boundaries do not include the next file`() {
        val book =
            book(
                listOf(file(1, "mp3", 100.0), file(2, "mp3", 100.0), file(3, "mp3", 100.0)),
                listOf(
                    AudiobookChapter("One", 0),
                    AudiobookChapter("Two", 100_000),
                    AudiobookChapter("Three", 150_000),
                    AudiobookChapter("Four", 250_000),
                ),
            )
        assertEquals(
            listOf(setOf(1), setOf(2), setOf(2, 3), setOf(3)),
            DownloadSelection.chapters(book).map { it.fileIds },
        )
    }

    @Test
    fun `single container includes its other chapters and unknown multi file durations are not guessed`() {
        val chapters = listOf(AudiobookChapter("One", 0), AudiobookChapter("Two", 60_000))
        assertEquals(
            listOf(setOf(1), setOf(1)),
            DownloadSelection.chapters(book(listOf(file(1, "m4b")), chapters)).map { it.fileIds },
        )
        assertTrue(
            DownloadSelection.chapters(book(listOf(file(1, "mp3"), file(2, "mp3")), chapters))
                .isEmpty()
        )
    }

    @Test
    fun `large chapter lists map to files without scanning every file for every chapter`() {
        val count = 10000
        val files = (1..count).map { file(it, "mp3", 60.0) }
        val chapters = (0 until count).map { AudiobookChapter("Chapter $it", it * 60_000L) }
        val result = DownloadSelection.chapters(book(files, chapters))
        assertEquals(count, result.size)
        assertEquals(setOf(1), result.first().fileIds)
        assertEquals(setOf(count), result.last().fileIds)
        assertEquals(count, result.sumOf { it.fileIds.size })
    }
}
