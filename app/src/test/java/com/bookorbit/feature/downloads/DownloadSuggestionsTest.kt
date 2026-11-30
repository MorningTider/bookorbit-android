package com.bookorbit.feature.downloads

import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.model.*
import com.bookorbit.core.network.ApiService
import com.bookorbit.feature.browse.BrowseRepository
import com.bookorbit.util.MainDispatcherRule
import io.mockk.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class DownloadSuggestionsTest {
    @get:Rule val main = MainDispatcherRule()

    @Test
    fun suggestionsAreBoundedAndDownloadOnlySelectedKnownRows() = runTest {
        val repo = mockk<DownloadsRepository>()
        val browse = mockk<BrowseRepository>()
        val api = mockk<ApiService>()
        val session =
            mockk<SessionManager> {
                every { serverUrl } returns "https://fixture"
                every { currentUser } returns AuthUser(1, "fixture")
            }
        coEvery { browse.scroller(ScrollerType.CONTINUE_READING, 12) } returns
            (1..30).map { BookCard(it, title = "Book $it", addedAt = "now") }
        coEvery { repo.get(any()) } returns null
        val detail = BookDetail(2, 1, "Fixture", "active", "now", title = "Book 2")
        coEvery { api.getBookDetail(2) } returns detail
        coEvery { repo.startDownload(detail) } just Runs
        val vm = DownloadsViewModel(repo, browse, api, session)
        vm.refreshSuggestions()
        assertEquals(12, vm.suggestions.value.books.size)
        vm.downloadSuggestions(listOf(2, 999))
        coVerify(exactly = 1) { api.getBookDetail(2) }
        coVerify(exactly = 0) { api.getBookDetail(999) }
        coVerify(exactly = 1) { repo.startDownload(detail) }
        assertFalse(vm.suggestions.value.books.any { it.id == 2 })
        assertFalse(vm.suggestions.value.busy)
    }

    @Test
    fun changedAccountCannotEnqueueLateDetailResponse() = runTest {
        val repo = mockk<DownloadsRepository>()
        val browse = mockk<BrowseRepository>()
        val api = mockk<ApiService>()
        var user = AuthUser(1, "first")
        val session =
            mockk<SessionManager> {
                every { serverUrl } returns "https://fixture"
                every { currentUser } answers { user }
            }
        coEvery { browse.scroller(ScrollerType.CONTINUE_READING, 12) } returns
            listOf(BookCard(2, addedAt = "now"))
        coEvery { repo.get(2) } returns null
        val pending = CompletableDeferred<BookDetail>()
        coEvery { api.getBookDetail(2) } coAnswers { pending.await() }
        val vm = DownloadsViewModel(repo, browse, api, session)
        vm.refreshSuggestions()
        vm.downloadSuggestions(listOf(2))
        user = AuthUser(3, "second")
        pending.complete(BookDetail(2, 1, "Fixture", "active", "now"))
        testScheduler.runCurrent()
        coVerify(exactly = 0) { repo.startDownload(any(), any()) }
    }
}
