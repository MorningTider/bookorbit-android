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
import kotlinx.serialization.json.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class BookRequestsTest {
    @get:Rule val main = MainDispatcherRule()
    private val user = AuthUser(7, "reader", permissions = listOf("book_request_access"))

    private fun row(id: Int = 1, owner: Int = 7, status: String = "pending") =
        BookRequestItem(id, owner, "书", mediaKind = "ebook", status = status)

    private fun session() =
        mockk<SessionManager> {
            every { currentUser } returns user
            every { serverUrl } returns "https://books.example"
        }

    @Test
    fun `queue requires management permission and approvals refresh bounded queue`() = runTest {
        val api = mockk<ApiService>()
        val regular = BookRequestsViewModel(api, session())
        regular.queue(true)
        assertFalse(regular.ui.value.queue)
        coVerify(exactly = 0) { api.requestQueue(any(), any(), any(), any(), any()) }
        val adminSession =
            mockk<SessionManager> {
                every { currentUser } returns
                    user.copy(permissions = user.permissions + "manage_book_requests")
                every { serverUrl } returns "https://books.example"
            }
        coEvery { api.requestQueue(1, 20, null, null, null) } returns
            BookRequestPage(listOf(row()), 10001)
        coEvery { api.approveRequest(1, DecideBookRequest("approved fixture")) } returns
            row(status = "approved")
        val vm = BookRequestsViewModel(api, adminSession)
        vm.queue(true)
        assertTrue(vm.ui.value.queue)
        assertEquals(10001, vm.ui.value.total)
        vm.decide(row(), true, " approved fixture ")
        coVerify(exactly = 1) { api.approveRequest(1, DecideBookRequest("approved fixture")) }
        coVerify(exactly = 2) { api.requestQueue(1, 20, null, null, null) }
        vm.decide(row(status = "available"), false, "")
        coVerify(exactly = 0) { api.rejectRequest(any(), any()) }
        vm.close()
        regular.close()
    }

    @Test
    fun `permission and status gate cancellation including subscribers and fulfiller`() {
        assertTrue(row().canCancel(user))
        assertFalse(row(owner = 9).canCancel(user))
        assertFalse(row(status = "available").canCancel(user))
        assertFalse(row().canCancel(user.copy(permissions = emptyList())))
        assertTrue(
            row(owner = 9)
                .canCancel(user.copy(permissions = user.permissions + "manage_book_requests"))
        )
        assertFalse(row(owner = 9).copy(fulfillerUserId = 7).canCancel(user))
        assertTrue(
            row(owner = 9)
                .copy(fulfillerUserId = 7)
                .canCancel(user.copy(permissions = user.permissions + "book_request_self_fulfill"))
        )
    }

    @Test
    fun `ISBN checksum validation accepts normalized editions and refuses invalid identifiers`() {
        listOf("", "978-0-306-40615-7", "0-8044-2957-X").forEach {
            assertTrue(it, validRequestIsbn(it))
        }
        listOf("9780306406158", "0804429571", "123", "９７８０３０６４０６１５７").forEach {
            assertFalse(it, validRequestIsbn(it))
        }
        val draft = RequestDraft(" Book ", " Author ", "978-0-306-40615-7", audio = true)
        assertTrue(draft.valid)
        assertEquals("9780306406157", draft.payload().isbn13)
        assertNull(draft.payload().isbn10)
        assertEquals("audiobook", draft.payload().mediaKind)
    }

    @Test
    fun `API paths bounded paging whitelist bodies and real response fields match server`() =
        runTest {
            MockWebServer().use { server ->
                val body =
                    """{"id":1,"userId":7,"title":"书","authors":["作者"],"mediaKind":"ebook","status":"downloading","download":{"progressPercent":42.5,"releaseTitle":"Edition","alwaysDeletesRemote":true},"matchedBookId":10,"extra":true}"""
                fun response(value: String) =
                    MockResponse().setHeader("Content-Type", "application/json").setBody(value)
                server.enqueue(response("""{"items":[$body],"total":10001}"""))
                server.enqueue(response("""{"request":$body,"subscribed":true}"""))
                server.enqueue(response(body))
                val json = NetworkModule.provideJson()
                val api =
                    Retrofit.Builder()
                        .baseUrl(server.url("/api/v1/"))
                        .addConverterFactory(
                            json.asConverterFactory("application/json".toMediaType())
                        )
                        .build()
                        .create(ApiService::class.java)
                val result = api.bookRequests(2, 20, "作者")
                assertEquals(10001, result.total)
                assertEquals(42.5, result.items.single().download!!.progressPercent, .001)
                assertTrue(result.items.single().download!!.alwaysDeletesRemote)
                val list = server.takeRequest()
                assertEquals("2", list.requestUrl!!.queryParameter("page"))
                assertEquals("20", list.requestUrl!!.queryParameter("limit"))
                assertEquals("作者", list.requestUrl!!.queryParameter("q"))
                assertEquals("/api/v1/book-requests", list.requestUrl!!.encodedPath)
                assertTrue(api.submitBookRequest(RequestDraft("书").payload()).subscribed)
                val submit = server.takeRequest()
                assertEquals("POST", submit.method)
                val submitted = json.parseToJsonElement(submit.body.readUtf8()).jsonObject
                assertEquals(setOf("title", "mediaKind"), submitted.keys)
                api.cancelBookRequest(1, CancelBookRequest())
                val cancel = server.takeRequest()
                assertEquals("/api/v1/book-requests/1/cancel", cancel.path)
                assertEquals("POST", cancel.method)
                val cancelBody = json.parseToJsonElement(cancel.body.readUtf8()).jsonObject
                assertFalse(cancelBody["deleteFiles"]?.jsonPrimitive?.boolean ?: false)
                assertTrue(cancelBody.keys.all { it == "deleteFiles" })
            }
        }

    @Test
    fun `pagination replaces the page instead of growing entire request library`() = runTest {
        val api = mockk<ApiService>()
        coEvery { api.bookRequests(1, 20, null) } returns BookRequestPage(listOf(row()), 10001)
        coEvery { api.bookRequests(2, 20, "书") } returns BookRequestPage(listOf(row(2)), 10001)
        val vm = BookRequestsViewModel(api, session())
        vm.load()
        vm.query("书")
        vm.load(2)
        assertEquals(listOf(2), vm.ui.value.items.map { it.id })
        assertEquals(2, vm.ui.value.page)
        assertEquals(10001, vm.ui.value.total)
        vm.close()
    }

    @Test
    fun `submission deduplicates taps and preserves draft on failure`() = runTest {
        val api = mockk<ApiService>()
        val pending = CompletableDeferred<BookRequestResult>()
        coEvery { api.submitBookRequest(any()) } coAnswers { pending.await() }
        coEvery { api.bookRequests(any(), any(), any()) } returns BookRequestPage(emptyList(), 0)
        val vm = BookRequestsViewModel(api, session())
        vm.draft(RequestDraft("书"))
        vm.submit()
        vm.submit()
        coVerify(exactly = 1) { api.submitBookRequest(any()) }
        pending.completeExceptionally(java.io.IOException("network"))
        assertEquals("书", vm.ui.value.draft.title)
        assertEquals(RequestFailure.NETWORK, vm.ui.value.failure)
        vm.close()
    }

    @Test
    fun `closed panel ignores late response and account change cannot publish old results`() =
        runTest {
            val api = mockk<ApiService>()
            val pending = CompletableDeferred<BookRequestPage>()
            coEvery { api.bookRequests(any(), any(), any()) } coAnswers
                {
                    withContext(NonCancellable) { pending.await() }
                }
            val vm = BookRequestsViewModel(api, session())
            vm.load()
            vm.close()
            pending.complete(BookRequestPage(listOf(row()), 1))
            assertTrue(vm.ui.value.items.isEmpty())
            assertFalse(vm.ui.value.loading)
            val account = session()
            val other = CompletableDeferred<BookRequestPage>()
            coEvery { api.bookRequests(any(), any(), any()) } coAnswers
                {
                    withContext(NonCancellable) { other.await() }
                }
            val second = BookRequestsViewModel(api, account)
            second.load()
            every { account.currentUser } returns user.copy(id = 8)
            other.complete(BookRequestPage(listOf(row()), 1))
            assertTrue(second.ui.value.items.isEmpty())
            second.close()
        }
}
