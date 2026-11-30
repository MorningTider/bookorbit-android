package com.bookorbit.feature.bookdetail

import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.model.*
import com.bookorbit.core.network.ApiService
import com.bookorbit.util.MainDispatcherRule
import io.mockk.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class BookEmailTest {
    @get:Rule val main = MainDispatcherRule()
    private val book =
        BookDetail(
            7,
            1,
            "Fixture",
            "active",
            "now",
            files =
                listOf(BookFileRef(11, "epub", "primary"), BookFileRef(12, "mp3", "supplementary")),
        )

    @Test
    fun requiresExplicitRecipientAndQueuesOnlyOneConfirmedRequest() = runTest {
        val api = mockk<ApiService>()
        val session =
            mockk<SessionManager> {
                every { serverUrl } returns "https://fixture"
                every { currentUser } returns
                    AuthUser(1, "fixture", permissions = listOf("email_send"))
            }
        coEvery { api.bookEmailRecipients() } returns
            listOf(BookEmailRecipient(3, "Fixture", "fixture@example.test"))
        val pending = CompletableDeferred<BookEmailAccepted>()
        coEvery { api.sendBookEmail(any()) } coAnswers { pending.await() }
        val vm = BookEmailViewModel(api, session)
        vm.open(book)
        vm.send()
        coVerify(exactly = 0) { api.sendBookEmail(any()) }
        vm.toggle(999)
        assertTrue(vm.ui.value.selected.isEmpty())
        vm.toggle(3)
        vm.file(12)
        assertNull(vm.ui.value.fileId)
        vm.file(11)
        vm.send()
        vm.send()
        coVerify(exactly = 1) { api.sendBookEmail(SendBookEmail(listOf(7), listOf(3), 11)) }
        pending.complete(BookEmailAccepted(1))
        testScheduler.runCurrent()
        assertEquals(1, vm.ui.value.queued)
        vm.send()
        coVerify(exactly = 1) { api.sendBookEmail(any()) }
        vm.close()
    }

    @Test
    fun unauthorizedUserCannotReadRecipientsOrSend() = runTest {
        val api = mockk<ApiService>()
        val session =
            mockk<SessionManager> {
                every { serverUrl } returns "https://fixture"
                every { currentUser } returns AuthUser(1, "fixture")
            }
        val vm = BookEmailViewModel(api, session)
        vm.open(book)
        vm.send()
        coVerify(exactly = 0) { api.bookEmailRecipients() }
        coVerify(exactly = 0) { api.sendBookEmail(any()) }
    }
}
