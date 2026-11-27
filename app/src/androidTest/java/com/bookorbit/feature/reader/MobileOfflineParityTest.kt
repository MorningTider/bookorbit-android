package com.bookorbit.feature.reader

import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import com.bookorbit.core.auth.*
import com.bookorbit.core.di.NetworkModule
import com.bookorbit.core.model.*
import com.bookorbit.core.network.ApiService
import com.bookorbit.feature.downloads.DownloadFolders
import com.bookorbit.feature.reader.comic.ComicOfflineStore
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.*
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class MobileOfflineParityTest {
    @Test
    fun comicPagesRemainReadableOfflineAndChangedSourceCannotReplaceOldSnapshot() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val json = NetworkModule.provideJson()
        val name = "comic-parity-${System.nanoTime()}"
        val session = SessionManager(SecureStorage(context, name, name, "$name-owner"), json)
        var hash = "a".repeat(64)
        var checks = 0
        var changeDuringDownload = false
        val image = Bitmap.createBitmap(16, 24, Bitmap.Config.ARGB_8888)
        val bytes =
            ByteArrayOutputStream()
                .also { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
                .toByteArray()
        image.recycle()
        val paths = mutableListOf<String>()
        val server =
            MockWebServer().apply {
                dispatcher =
                    object : Dispatcher() {
                        override fun dispatch(request: RecordedRequest): MockResponse {
                            val path = request.requestUrl!!.encodedPath
                            synchronized(paths) { paths.add(path) }
                            return when {
                                path.endsWith("/version") -> {
                                    checks++
                                    val value =
                                        if (changeDuringDownload && checks % 2 == 0) "c".repeat(64)
                                        else hash
                                    MockResponse().setBody("{\"sha256\":\"$value\"}")
                                }
                                path.endsWith("/pages") ->
                                    MockResponse().setBody("{\"pageCount\":2}")
                                path.matches(Regex("/api/v1/cbz/files/3/pages/[01]")) ->
                                    MockResponse()
                                        .setHeader("Content-Type", "image/png")
                                        .setBody(Buffer().write(bytes))
                                else -> MockResponse().setResponseCode(404)
                            }
                        }
                    }
                start()
            }
        session.setServerUrl(server.url("/").toString())
        session.signIn("isolated", AuthUser(1, name))
        val api =
            Retrofit.Builder()
                .baseUrl(server.url("/api/v1/"))
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(ApiService::class.java)
        val store = ComicOfflineStore(context, session, api, json)
        val root = DownloadFolders.internalDir(context, session.dataScope, 91231)
        try {
            store.download(91231, 3) { _, _ -> }
            val first = store.available(91231, 3)!!
            assertEquals(2, first.count)
            assertArrayEquals(bytes, File(first.directory, "1.img").readBytes())
            val manifest = File(first.directory, "manifest.json").readText()
            hash = "b".repeat(64)
            changeDuringDownload = true
            try {
                store.download(91231, 3) { _, _ -> }
                fail("Changed source must not publish")
            } catch (_: IllegalStateException) {}
            assertEquals(manifest, File(first.directory, "manifest.json").readText())
            assertTrue(paths.contains("/api/v1/cbz/files/3/pages/0"))
            server.shutdown()
            assertNotNull(store.available(91231, 3))
        } finally {
            runCatching { server.shutdown() }
            root.deleteRecursively()
            session.signOut()
        }
    }

    @Test
    fun bookmarksQueueOfflineAndStaySeparateForTwoUsersOnOneServer() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val json = NetworkModule.provideJson()
        val name = "bookmark-parity-${System.nanoTime()}"
        val session = SessionManager(SecureStorage(context, name, name, "$name-owner"), json)
        val server = MockWebServer().apply { start() }
        session.setServerUrl(server.url("/").toString())
        session.signIn("isolated", AuthUser(91231, name))
        val api =
            Retrofit.Builder()
                .baseUrl(server.url("/api/v1/"))
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(ApiService::class.java)
        val store = ReaderBookmarkStore(context, session, json)
        val repo = ReaderBookmarkRepository(api, store)
        try {
            repo.addAt(2, "pdf:3:page=7", "Page 8", 3)
            assertEquals(1, store.read(2).pending.size)
            session.signIn("isolated-two", AuthUser(91232, name))
            assertTrue(store.read(2).items.isEmpty())
            session.signIn("isolated", AuthUser(91231, name))
            server.enqueue(
                MockResponse()
                    .setBody(
                        "{\"id\":8,\"bookId\":2,\"cfi\":\"pdf:3:page=7\",\"title\":\"Page 8\"}"
                    )
            )
            assertFalse(repo.flushPending())
            val request = server.takeRequest()
            assertEquals("/api/v1/books/2/bookmarks", request.path)
            assertTrue(request.body.readUtf8().contains("\"bookFileId\":3"))
            assertEquals(8, store.read(2).items.single().id)
            repo.delete(2, 8)
            assertTrue(store.read(2).items.isEmpty())
            assertEquals(1, store.read(2).pending.size)
            server.enqueue(MockResponse().setResponseCode(204))
            assertFalse(repo.flushPending())
        } finally {
            context.deleteSharedPreferences("bookmarks-${store.ownerScope}")
            session.signOut()
            server.shutdown()
        }
    }

    @Test
    fun upNextSurvivesRestartAndUsesABoundedSeriesQuery() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val json = NetworkModule.provideJson()
        val name = "queue-parity-${System.nanoTime()}"
        val session = SessionManager(SecureStorage(context, name, name, "$name-owner"), json)
        val server = MockWebServer().apply { start() }
        session.setServerUrl(server.url("/").toString())
        session.signIn("isolated", AuthUser(91234, name))
        val api =
            Retrofit.Builder()
                .baseUrl(server.url("/api/v1/"))
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(ApiService::class.java)
        val queue = com.bookorbit.feature.player.UpNextRepository(context, session, api, json)
        val book =
            BookDetail(
                91234,
                1,
                name,
                "active",
                "test",
                title = "Next book",
                seriesName = "Test series",
                seriesIndex = 2.0,
                files = listOf(BookFileRef(3, "m4b", "primary")),
            )
        try {
            queue.add(book)
            val reopened =
                com.bookorbit.feature.player.UpNextRepository(context, session, api, json)
            reopened.refresh()
            assertEquals(book.id, reopened.state.value.books.single().id)
            session.signIn("other", AuthUser(91235, name))
            reopened.refresh()
            assertTrue(reopened.state.value.books.isEmpty())
            session.signIn("isolated", AuthUser(91234, name))
            reopened.remove(book.id)
            reopened.autoSeries(true)
            server.enqueue(
                MockResponse()
                    .setBody(
                        """{"items":[{"id":91236,"title":"Book 3","addedAt":"test","seriesIndex":3}],"total":1}"""
                    )
            )
            assertEquals(91236, reopened.next(book))
            val request = server.takeRequest()
            val body = json.parseToJsonElement(request.body.readUtf8()).jsonObject
            assertEquals("/api/v1/books/query", request.path)
            assertEquals(10, body["pagination"]!!.jsonObject["size"]!!.jsonPrimitive.int)
            assertTrue(body["filter"].toString().contains("seriesIndex"))
        } finally {
            context.deleteSharedPreferences("up-next-${session.dataScope}-91234")
            context.deleteSharedPreferences("up-next-${session.dataScope}-91235")
            session.signOut()
            server.shutdown()
        }
    }
}
