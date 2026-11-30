package com.bookorbit.feature.requests

import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.di.NetworkModule
import com.bookorbit.core.model.AuthUser
import com.bookorbit.core.network.ApiService
import com.bookorbit.util.MainDispatcherRule
import io.mockk.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class RequestDiscoveryTest {
    @get:Rule val main = MainDispatcherRule()
    private val user = AuthUser(7, "reader", permissions = listOf("book_request_access"))
    private val candidate =
        RequestCandidate(
            "catalogue",
            "edition-1",
            "Book",
            listOf("A", "B"),
            isbn13 = "9780306406157",
            language = "en",
        )

    private fun session() =
        mockk<SessionManager> {
            every { currentUser } returns user
            every { serverUrl } returns "https://books.example"
        }

    @Test
    fun `author only search sends author without inventing a title or ISBN`() = runTest {
        MockWebServer().use { server ->
            server.enqueue(
                MockResponse().setHeader("Content-Type", "text/event-stream").setBody("")
            )
            val client =
                OkHttpClient.Builder()
                    .addInterceptor { chain ->
                        val url =
                            chain
                                .request()
                                .url
                                .newBuilder()
                                .scheme("http")
                                .host(server.hostName)
                                .port(server.port)
                                .build()
                        chain.proceed(chain.request().newBuilder().url(url).build())
                    }
                    .build()
            RequestDiscoveryRepository(client, NetworkModule.provideJson())
                .search("", "catalogue", false, " Author Fixture ")
                .toList()
            val request = server.takeRequest()
            assertEquals("Author Fixture", request.requestUrl!!.queryParameter("author"))
            assertNull(request.requestUrl!!.queryParameter("title"))
            assertNull(request.requestUrl!!.queryParameter("isbn"))
        }
    }

    @Test
    fun `both media preserves same provider identities independently and checks correct kinds`() =
        runTest {
            val api = mockk<ApiService>()
            val discovery = mockk<RequestDiscoveryRepository>()
            coEvery { api.requestMetadataProviders() } returns
                listOf(RequestMetadataProvider("catalogue", "Catalogue"))
            for (audio in listOf(false, true)) every {
                discovery.search("Book", "catalogue", audio)
            } returns
                flow {
                    emit(RequestDiscoveryEvent.Candidate(candidate))
                    emit(RequestDiscoveryEvent.Candidate(candidate))
                }
            coEvery { api.checkRequestAvailability(any()) } returns
                listOf(
                    RequestAvailability(ownedBookId = 1),
                    RequestAvailability(existingRequestId = 2),
                )
            val vm = RequestDiscoveryViewModel(api, discovery, session())
            vm.open()
            vm.query("Book")
            vm.both()
            vm.search()
            assertEquals(listOf(false, true), vm.ui.value.rows.map { it.audio })
            coVerify {
                api.checkRequestAvailability(
                    match { it.items.map { row -> row.mediaKind } == listOf("ebook", "audiobook") }
                )
            }
            assertEquals(1, vm.ui.value.rows[0].availability?.ownedBookId)
            assertEquals(2, vm.ui.value.rows[1].availability?.existingRequestId)
            vm.audio(true)
            assertFalse(vm.ui.value.both)
            assertTrue(vm.ui.value.rows.isEmpty())
        }

    @Test
    fun `metadata streaming frames preserve identities and explicit audio query`() = runTest {
        MockWebServer().use { server ->
            val json = NetworkModule.provideJson()
            server.enqueue(
                MockResponse()
                    .setHeader("Content-Type", "text/event-stream")
                    .setBody(
                        """: heartbeat

 data: ignored

"""
                            .replace(" data: ignored\n", "") +
                            "data: " +
                            json.encodeToString(RequestCandidate.serializer(), candidate) +
                            "\n\n" +
                            "event: provider-status\ndata: {\"provider\":\"catalogue\",\"outcome\":\"timeout\"}\n\n"
                    )
            )
            val client =
                OkHttpClient.Builder()
                    .addInterceptor { chain ->
                        val url =
                            chain
                                .request()
                                .url
                                .newBuilder()
                                .scheme("http")
                                .host(server.hostName)
                                .port(server.port)
                                .build()
                        chain.proceed(chain.request().newBuilder().url(url).build())
                    }
                    .build()
            val events =
                RequestDiscoveryRepository(client, json)
                    .search("978-0-306-40615-7", "catalogue", true)
                    .toList()
            assertEquals(candidate, (events[0] as RequestDiscoveryEvent.Candidate).value)
            assertEquals(RequestDiscoveryEvent.ProviderIncomplete, events[1])
            val request = server.takeRequest()
            assertEquals("/metadata-fetch/stream", request.requestUrl!!.encodedPath)
            assertEquals("audiobook", request.requestUrl!!.queryParameter("mediaKind"))
            assertEquals("20", request.requestUrl!!.queryParameter("resultsPerProvider"))
            assertEquals("978-0-306-40615-7", request.requestUrl!!.queryParameter("isbn"))
            assertEquals("text/event-stream", request.getHeader("Accept"))
        }
    }

    @Test
    fun `stream refuses unbounded candidates instead of growing memory`() = runTest {
        MockWebServer().use { server ->
            val json = NetworkModule.provideJson()
            server.enqueue(
                MockResponse()
                    .setBody(
                        (1..21).joinToString("") {
                            "data: " +
                                json.encodeToString(
                                    RequestCandidate.serializer(),
                                    candidate.copy(providerId = "$it"),
                                ) +
                                "\n\n"
                        }
                    )
            )
            val client =
                OkHttpClient.Builder()
                    .addInterceptor { chain ->
                        chain.proceed(
                            chain
                                .request()
                                .newBuilder()
                                .url(
                                    chain
                                        .request()
                                        .url
                                        .newBuilder()
                                        .host(server.hostName)
                                        .port(server.port)
                                        .build()
                                )
                                .build()
                        )
                    }
                    .build()
            try {
                RequestDiscoveryRepository(client, json).search("Book", "catalogue", false).toList()
                fail("Expected bound")
            } catch (e: java.io.IOException) {
                assertTrue(e.message.orEmpty().contains("Too many"))
            }
        }
    }

    @Test
    fun `overlong source identity cannot silently become another edition`() = runTest {
        val vm = BookRequestsViewModel(mockk(), session())
        vm.choose(candidate.copy(providerId = "x".repeat(256)), false)
        assertEquals("", vm.ui.value.draft.title)
        vm.choose(candidate, false)
        assertEquals(candidate.providerId, vm.ui.value.draft.payload().providerId)
        vm.close()
    }

    @Test
    fun `availability is one bounded ordered batch and API uses validated field names`() = runTest {
        MockWebServer().use { server ->
            server.enqueue(
                MockResponse()
                    .setHeader("Content-Type", "application/json")
                    .setBody(
                        """[{"ownedBookId":8,"existingRequestId":null,"existingRequestStatus":null,"alreadySubscribed":false}]"""
                    )
            )
            val json = NetworkModule.provideJson()
            val api =
                Retrofit.Builder()
                    .baseUrl(server.url("/api/v1/"))
                    .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                    .build()
                    .create(ApiService::class.java)
            assertEquals(
                8,
                api.checkRequestAvailability(
                        CheckRequestAvailability(listOf(candidate.availability(false)))
                    )
                    .single()
                    .ownedBookId,
            )
            val request = server.takeRequest()
            assertEquals("POST", request.method)
            assertEquals("/api/v1/book-requests/availability", request.path)
            val body = json.parseToJsonElement(request.body.readUtf8()).jsonObject
            assertEquals(setOf("items"), body.keys)
            assertEquals(
                setOf("title", "mediaKind", "author", "isbn13", "providerKey", "providerId"),
                body["items"]!!.jsonArray.single().jsonObject.keys,
            )
        }
    }

    @Test
    fun `search deduplicates rows then preserves matching availability order`() = runTest {
        val api = mockk<ApiService>()
        val discovery = mockk<RequestDiscoveryRepository>()
        coEvery { api.requestMetadataProviders() } returns
            listOf(RequestMetadataProvider("catalogue", "Catalogue"))
        every { discovery.search("Book", "catalogue", false) } returns
            flow {
                emit(RequestDiscoveryEvent.Candidate(candidate))
                emit(RequestDiscoveryEvent.Candidate(candidate))
                emit(RequestDiscoveryEvent.Candidate(candidate.copy(providerId = "edition-2")))
            }
        coEvery { api.checkRequestAvailability(any()) } returns
            listOf(
                RequestAvailability(ownedBookId = 1),
                RequestAvailability(existingRequestId = 2, alreadySubscribed = true),
            )
        val vm = RequestDiscoveryViewModel(api, discovery, session())
        vm.open()
        vm.query("Book")
        vm.search()
        assertEquals(2, vm.ui.value.rows.size)
        assertEquals(1, vm.ui.value.rows[0].availability!!.ownedBookId)
        assertTrue(vm.ui.value.rows[1].availability!!.alreadySubscribed)
        coVerify(exactly = 1) { api.checkRequestAvailability(match { it.items.size == 2 }) }
        vm.query("Another book")
        assertTrue(vm.ui.value.rows.isEmpty())
        assertFalse(vm.ui.value.searched)
        vm.close()
    }

    @Test
    fun `availability failures are unknown not false empty library results`() = runTest {
        val api = mockk<ApiService>()
        val discovery = mockk<RequestDiscoveryRepository>()
        coEvery { api.requestMetadataProviders() } returns
            listOf(RequestMetadataProvider("catalogue", "Catalogue"))
        every { discovery.search(any(), any(), any()) } returns
            flow { emit(RequestDiscoveryEvent.Candidate(candidate)) }
        coEvery { api.checkRequestAvailability(any()) } throws java.io.IOException("timeout")
        val vm = RequestDiscoveryViewModel(api, discovery, session())
        vm.open()
        vm.query("Book")
        vm.search()
        assertTrue(vm.ui.value.availabilityFailed)
        assertNull(vm.ui.value.rows.single().availability)
        vm.close()
    }

    @Test
    fun `selection preserves authors and provider identity but manual identity edits detach it`() =
        runTest {
            val vm = BookRequestsViewModel(mockk(), session())
            vm.choose(candidate, true)
            assertEquals(listOf("A", "B"), vm.ui.value.draft.payload().authors)
            assertEquals("edition-1", vm.ui.value.draft.payload().providerId)
            vm.draft(vm.ui.value.draft.copy(note = "Please"))
            assertEquals("catalogue", vm.ui.value.draft.payload().providerKey)
            vm.draft(vm.ui.value.draft.copy(title = "Different book"))
            assertNull(vm.ui.value.draft.payload().providerId)
            vm.close()
        }

    @Test
    fun `closed search and new account discard old availability response`() = runTest {
        val api = mockk<ApiService>()
        val discovery = mockk<RequestDiscoveryRepository>()
        val pending = CompletableDeferred<List<RequestAvailability>>()
        coEvery { api.requestMetadataProviders() } returns
            listOf(RequestMetadataProvider("catalogue", "Catalogue"))
        every { discovery.search(any(), any(), any()) } returns
            flow { emit(RequestDiscoveryEvent.Candidate(candidate)) }
        coEvery { api.checkRequestAvailability(any()) } coAnswers
            {
                withContext(NonCancellable) { pending.await() }
            }
        val account = session()
        val vm = RequestDiscoveryViewModel(api, discovery, account)
        vm.open()
        vm.query("Book")
        vm.search()
        vm.close()
        every { account.currentUser } returns user.copy(id = 8)
        vm.open()
        pending.complete(listOf(RequestAvailability(ownedBookId = 99)))
        assertTrue(vm.ui.value.rows.isEmpty())
        assertEquals("", vm.ui.value.query)
        vm.close()
    }
}
