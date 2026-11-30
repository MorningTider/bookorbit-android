package com.bookorbit.feature.search

import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.model.*
import com.bookorbit.core.network.ApiService
import com.bookorbit.util.MainDispatcherRule
import io.mockk.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class SearchBrowseTest {
    @get:Rule val main = MainDispatcherRule()

    @Test
    fun countsUseTotalsAndCatalogPagesReplaceRatherThanAccumulate() = runTest {
        val api = mockk<ApiService>()
        val session =
            mockk<SessionManager> {
                every { serverUrl } returns "https://fixture"
                every { currentUser } returns AuthUser(1, "fixture")
            }
        coEvery { api.queryBooks(any()) } answers
            {
                val query = firstArg<BookQuery>()
                BooksPage(
                    listOf(BookCard(query.pagination.page, addedAt = "now")),
                    10001,
                    query.pagination.page,
                    query.pagination.size,
                )
            }
        val vm = SearchBrowseViewModel(api, session)
        vm.open()
        assertEquals(listOf(10001, 10001, 10001, 10001), vm.ui.value.counts.values.toList())
        coVerify(exactly = 4) { api.queryBooks(match { it.pagination.size == 1 }) }
        vm.select(SearchBrowseKind.AUDIO)
        vm.select(SearchBrowseKind.AUDIO, 2)
        assertEquals(listOf(2), vm.ui.value.items.map { it.id })
        assertEquals(2, vm.ui.value.page)
        coVerify { api.queryBooks(browseQuery(SearchBrowseKind.AUDIO, 2, 30)) }
    }

    @Test
    fun statusAndMediaQueriesUseRealFilterFields() {
        val reading = browseQuery(SearchBrowseKind.READING, 1, 1).filter.toString()
        assertTrue(reading.contains("readStatus"))
        assertTrue(reading.contains("rereading"))
        val audio = browseQuery(SearchBrowseKind.AUDIO, 1, 30).filter.toString()
        assertTrue(audio.contains("format"))
        assertTrue(audio.contains("m4b"))
        val comic = browseQuery(SearchBrowseKind.COMICS, 1, 30).filter.toString()
        assertTrue(comic.contains("cb7"))
    }
}
