package com.bookorbit.feature.dashboard

import com.bookorbit.app.AppRoutes
import com.bookorbit.core.model.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class HomeModesTest {
    @Test
    fun `an audiobook primary does not hide its separate reading and read along files`() {
        val current =
            CurrentlyReadingBook(
                1,
                title = "Book",
                fileId = 2,
                fileFormat = "m4b",
                readFileId = 3,
                readFileFormat = "epub",
                readAlongFileId = 4,
                hasAudio = true,
            )
        val card = currentReadingCard(current, null)
        val modes = homeModes(card, current)
        assertEquals(
            listOf(
                HomeResume(1, 3, "epub"),
                HomeResume(1, 4, "epub", readAlong = true),
                HomeResume(1, null, null, listen = true),
            ),
            modes,
        )
        assertEquals("reader/1?fileId=4&readAlong=true", AppRoutes.reader(1, 4, true))
        assertEquals("pdf/1?fileId=3", AppRoutes.pdf(1, 3))
        assertEquals("reader/1", AppRoutes.reader(1))
    }

    @Test
    fun `separate audio and ebook files never imply synchronized narration`() {
        val card =
            BookCard(
                1,
                addedAt = "now",
                files =
                    listOf(
                        BookFileRef(2, "epub", "primary"),
                        BookFileRef(3, "mp3", "supplementary"),
                    ),
            )
        assertEquals(2, homeModes(card, null).size)
        assertFalse(homeModes(card, null).any { it.readAlong })
    }

    @Test
    fun `old widget payloads keep their primary reader and custom card data`() {
        val current = CurrentlyReadingBook(1, fileId = 2, fileFormat = "pdf", progress = 38.5)
        val card = currentReadingCard(current, null)
        assertEquals(HomeResume(1, 2, "pdf"), homeModes(card, current).single())
        val fallback =
            card.copy(
                tags = listOf("连载中"),
                serializationBadge =
                    SerializationBadge(
                        viewerId = 1,
                        bookId = 1,
                        fileId = 2,
                        status = "ongoing",
                        revision = 1,
                        fileHash = "a".repeat(64),
                        unreadUpdate = false,
                    ),
            )
        assertEquals(
            fallback.serializationBadge,
            currentReadingCard(current, fallback).serializationBadge,
        )
    }

    @Test
    fun `weekly figures include rolling seven days and exclude older future invalid dates`() {
        val today = LocalDate.of(2026, 11, 30)
        assertEquals(
            7600L,
            homeWeekSeconds(
                listOf(
                    UserDailyReading("2026-11-29", 4000),
                    UserDailyReading("2026-11-23", 9000),
                    UserDailyReading("2026-11-30", 3600),
                    UserDailyReading("2026-12-01", 1000),
                    UserDailyReading("bad", 1000),
                ),
                today,
            ),
        )
        assertEquals(0L, homeWeekSeconds(listOf(UserDailyReading("2026-11-30", -5)), today))
    }

    @Test
    fun `daily bars preserve dates clamp negative values and saturate totals`() {
        val days =
            homeWeekDays(
                listOf(
                    UserDailyReading("2026-11-30", Long.MAX_VALUE),
                    UserDailyReading("2026-11-30T10:00:00", 10),
                    UserDailyReading("2026-12-01", -1),
                    UserDailyReading("2026-12-02", 400),
                    UserDailyReading("bad", 900),
                ),
                LocalDate.of(2026, 12, 1),
            )
        assertEquals(listOf(0L, 0L, 0L, 0L, 0L, Long.MAX_VALUE, 0L), days)
    }

    @Test
    fun `showcase is bounded deduplicated and preserves current file identity`() {
        val ui =
            DashboardViewModel.UiState(
                continueReading = (1..30).map { BookCard(it, title = "Card $it", addedAt = "now") },
                current =
                    (1..30).map {
                        CurrentlyReadingBook(it, readFileId = it + 100, readFileFormat = "epub")
                    },
            )
        val entries = homeShowcaseEntries(ui)
        assertEquals(12, entries.size)
        assertEquals(12, entries.map { it.book.id }.distinct().size)
        assertEquals(101, homeModes(entries.first().book, entries.first().current).single().fileId)
    }
}
