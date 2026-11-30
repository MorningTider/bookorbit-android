package com.bookorbit.feature.requests

import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.di.NetworkModule
import com.bookorbit.core.model.AuthUser
import com.bookorbit.core.network.ApiService
import com.bookorbit.util.MainDispatcherRule
import io.mockk.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class RequestDetailsTest {
    @get:Rule val main = MainDispatcherRule()
    private val user = AuthUser(7, "reader", permissions = listOf("book_request_access"))

    private fun session() =
        mockk<SessionManager> {
            every { currentUser } returns user
            every { serverUrl } returns "https://books.example"
        }

    private fun row(status: String = "available", hidden: Boolean = false) =
        BookRequestItem(1, 7, "Book", mediaKind = "ebook", status = status, dismissed = hidden)

    @Test
    fun `view and medium are server queries and filter changes reset pagination`() = runTest {
        val api = mockk<ApiService>()
        coEvery { api.bookRequests(any(), 20, any(), any(), any()) } returns
            BookRequestPage(listOf(row()), 10001)
        val vm = BookRequestsViewModel(api, session())
        vm.query("Book")
        vm.load(4)
        vm.filters(RequestListView.FINISHED, RequestMedium.AUDIOBOOK)
        assertEquals(1, vm.ui.value.page)
        assertEquals(10001, vm.ui.value.total)
        coVerify { api.bookRequests(1, 20, "Book", "finished", "audiobook") }
        vm.filters(RequestListView.HIDDEN, RequestMedium.ALL)
        coVerify { api.bookRequests(1, 20, "Book", "hidden", null) }
        vm.close()
    }

    @Test
    fun `late page cannot overwrite a newer filtered query`() = runTest {
        val api = mockk<ApiService>()
        val pending = CompletableDeferred<BookRequestPage>()
        coEvery { api.bookRequests(3, 20, null, null, null) } coAnswers
            {
                withContext(NonCancellable) { pending.await() }
            }
        coEvery { api.bookRequests(1, 20, null, "closed", null) } returns
            BookRequestPage(listOf(row("cancelled")), 1)
        val vm = BookRequestsViewModel(api, session())
        vm.load(3)
        vm.filters(RequestListView.CLOSED, RequestMedium.ALL)
        pending.complete(BookRequestPage(listOf(row()), 10001))
        assertEquals("cancelled", vm.ui.value.items.single().status)
        assertEquals(1, vm.ui.value.total)
        vm.close()
    }

    @Test
    fun `detail reads one request and hide restore only alter personal visibility`() = runTest {
        val api = mockk<ApiService>()
        coEvery { api.bookRequest(1) } returns row()
        coEvery { api.hideBookRequest(1) } returns row(hidden = true)
        coEvery { api.restoreBookRequest(1) } returns row()
        val vm = RequestDetailsViewModel(api, session())
        vm.open(1)
        assertEquals("available", vm.ui.value.item!!.status)
        vm.hidden(true)
        assertTrue(vm.ui.value.item!!.dismissed)
        assertEquals(1, vm.ui.value.changes)
        vm.hidden(false)
        assertFalse(vm.ui.value.item!!.dismissed)
        assertEquals(2, vm.ui.value.changes)
        coVerify(exactly = 0) { api.cancelBookRequest(any(), any()) }
        vm.close()
    }

    @Test
    fun `active requests cannot hide and permission is required`() = runTest {
        val api = mockk<ApiService>()
        coEvery { api.bookRequest(1) } returns row("downloading")
        val vm = RequestDetailsViewModel(api, session())
        vm.open(1)
        vm.hidden(true)
        coVerify(exactly = 0) { api.hideBookRequest(any()) }
        assertFalse(row().canHide(user.copy(permissions = emptyList())))
        assertFalse(row(hidden = true).canHide(user))
        vm.close()
    }

    @Test
    fun `stale transitions clear actions and require a fresh read without retrying writes`() =
        runTest {
            val api = mockk<ApiService>()
            coEvery { api.bookRequest(1) } returns row()
            coEvery { api.hideBookRequest(1) } throws
                HttpException(
                    Response.error<Unit>(409, okhttp3.ResponseBody.create(null, "changed"))
                )
            val vm = RequestDetailsViewModel(api, session())
            vm.open(1)
            vm.hidden(true)
            vm.hidden(true)
            assertNull(vm.ui.value.item)
            assertEquals(RequestDetailFailure.CONFLICT, vm.ui.value.failure)
            assertEquals(0, vm.ui.value.changes)
            coVerify(exactly = 1) { api.hideBookRequest(1) }
            vm.close()
        }

    @Test
    fun `closing detail or changing account prevents late private result publication`() = runTest {
        val api = mockk<ApiService>()
        val pending = CompletableDeferred<BookRequestItem>()
        coEvery { api.bookRequest(1) } coAnswers { withContext(NonCancellable) { pending.await() } }
        val vm = RequestDetailsViewModel(api, session())
        vm.open(1)
        vm.close()
        pending.complete(row())
        assertNull(vm.ui.value.item)
        val account = session()
        coEvery { api.bookRequest(1) } returns row()
        val hidden = CompletableDeferred<BookRequestItem>()
        coEvery { api.hideBookRequest(1) } coAnswers
            {
                withContext(NonCancellable) { hidden.await() }
            }
        val other = RequestDetailsViewModel(api, account)
        other.open(1)
        other.hidden(true)
        every { account.currentUser } returns user.copy(id = 8)
        hidden.complete(row(hidden = true))
        assertEquals(0, other.ui.value.changes)
        assertNull(other.ui.value.item)
        other.close()
    }

    @Test
    fun `detail visibility endpoints and filters match actual controller contract`() = runTest {
        MockWebServer().use { server ->
            val body =
                """{"id":1,"userId":7,"title":"Book","mediaKind":"ebook","status":"available","dismissed":true,"requesterName":"Reader","decidedByName":"Librarian","updatedAt":"2026-11-30T00:00:00Z","preferredFormats":["epub"],"isbn13":"9780306406157"}"""
            fun response(s: String) =
                MockResponse().setHeader("Content-Type", "application/json").setBody(s)
            server.enqueue(response(body))
            server.enqueue(response(body))
            server.enqueue(response(body))
            server.enqueue(response("""{"items":[$body],"total":1}"""))
            val json = NetworkModule.provideJson()
            val api =
                Retrofit.Builder()
                    .baseUrl(server.url("/api/v1/"))
                    .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                    .build()
                    .create(ApiService::class.java)
            val item = api.bookRequest(1)
            assertEquals("Librarian", item.decidedByName)
            assertEquals(listOf("epub"), item.preferredFormats)
            assertEquals("GET", server.takeRequest().method)
            api.hideBookRequest(1)
            val hide = server.takeRequest()
            assertEquals("/api/v1/book-requests/1/dismiss", hide.path)
            assertEquals("POST", hide.method)
            assertEquals(0L, hide.bodySize)
            api.restoreBookRequest(1)
            val restore = server.takeRequest()
            assertEquals("/api/v1/book-requests/1/restore", restore.path)
            assertEquals("POST", restore.method)
            assertEquals(0L, restore.bodySize)
            api.bookRequests(2, 20, "Book", "in_progress", "ebook")
            val query = server.takeRequest().requestUrl!!
            assertEquals("in_progress", query.queryParameter("view"))
            assertEquals("ebook", query.queryParameter("mediaKind"))
            assertEquals("20", query.queryParameter("limit"))
        }
    }
}
