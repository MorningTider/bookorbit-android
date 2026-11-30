package com.bookorbit.app

import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso
import com.bookorbit.R
import com.bookorbit.core.model.AuthUser
import com.bookorbit.feature.player.AutoTestDependencies
import com.bookorbit.feature.reader.ReaderSettingsStore
import com.bookorbit.feature.reader.fontDigest
import com.bookorbit.feature.reader.writeReadAlongFixture
import dagger.hilt.android.EntryPointAccessors
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.*
import okio.Buffer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class HomeResumeIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun readAndReadAlongOpenDifferentOwnedFilesAndOnlyReadAlongStartsAudio() = runBlocking {
        val context = compose.activity
        val deps = EntryPointAccessors.fromApplication(context, AutoTestDependencies::class.java)
        val session = deps.session()
        val paths = CopyOnWriteArrayList<String>()
        val file = File(context.cacheDir, "home-resume-fixture.epub")
        writeReadAlongFixture(file)
        val bytes = file.readBytes()
        val hash =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {
                "%02x".format(it)
            }
        val server =
            MockWebServer().apply {
                dispatcher =
                    object : Dispatcher() {
                        override fun dispatch(request: RecordedRequest): MockResponse {
                            val path = request.requestUrl!!.encodedPath.removePrefix("/api/v1")
                            paths.add(path)
                            val body =
                                when {
                                    path == "/dashboard/widgets/batch" ->
                                        """{"items":[{"type":"currently-reading","failed":false,"data":{"books":[{"bookId":94301,"title":"模式对齐测试","authors":["测试作者"],"progress":0,"hasCover":false,"fileId":94302,"fileFormat":"m4b","readFileId":94303,"readFileFormat":"epub","readAlongFileId":94304,"hasAudio":true}]}}]}"""
                                    path.startsWith("/dashboard/scrollers/") -> "[]"
                                    path == "/user-statistics/daily-reading" -> "[]"
                                    path == "/auth/me" -> """{"id":94301,"username":"home-mode"}"""
                                    path == "/books/94301" ->
                                        """{"id":94301,"libraryId":1,"libraryName":"Fixture","status":"active","addedAt":"now","title":"模式对齐测试","authors":[],"files":[{"id":94302,"format":"m4b","role":"primary"},{"id":94303,"format":"epub","role":"supplementary"},{"id":94304,"format":"epub","role":"supplementary"}]}"""
                                    path == "/reader/defaults" -> "{}"
                                    path.endsWith("/version") -> """{"sha256":"$hash"}"""
                                    path == "/books/files/94303/serve" ||
                                        path == "/books/files/94304/serve" ->
                                        return MockResponse()
                                            .setHeader("Content-Type", "application/epub+zip")
                                            .setBody(Buffer().write(bytes))
                                    path == "/server-fonts" ||
                                        path == "/fonts" ||
                                        path == "/book-sources/serialization/query" ||
                                        path.endsWith("/annotations") ||
                                        path.endsWith("/bookmarks") -> "[]"
                                    path.endsWith("/comments") -> """{"items":[]}"""
                                    else -> return MockResponse().setResponseCode(404)
                                }
                            return MockResponse()
                                .setHeader("Content-Type", "application/json")
                                .setBody(body)
                        }
                    }
                start()
            }
        val url = server.url("/").toString()
        val cache =
            File(context.cacheDir, "reader-cache/${fontDigest("${url.trimEnd('/')}|94301")}")
        try {
            ReaderSettingsStore(context, Json { ignoreUnknownKeys = true }).markPagingHintSeen()
            compose.runOnIdle {
                session.setServerUrl(url)
                session.signIn("fixture", AuthUser(94301, "home-mode"))
            }
            compose.waitUntil(15000) {
                compose
                    .onAllNodesWithText(context.getString(R.string.read_along))
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            compose.onNodeWithText(context.getString(R.string.listen)).assertExists()
            compose.onNodeWithText(context.getString(R.string.read)).performClick()
            compose.waitUntil(15000) {
                paths.contains("/books/files/94303/serve") &&
                    findWeb(context.window.decorView) != null
            }
            fun evaluate(script: String): String {
                val value = AtomicReference("")
                val done = CountDownLatch(1)
                compose.runOnIdle {
                    findWeb(context.window.decorView)!!.evaluateJavascript(script) {
                        value.set(it)
                        done.countDown()
                    }
                }
                assertTrue(done.await(5, TimeUnit.SECONDS))
                return value.get()
            }
            compose.waitUntil(15000) {
                evaluate(
                    "!!document.querySelector('foliate-view')?.renderer?.getContents()?.length"
                ) == "true"
            }
            assertEquals(
                "false",
                evaluate(
                    "!!document.querySelector('foliate-view')?.renderer?.getContents().some(x=>x.doc?.querySelector('.bo-readalong-active'))"
                ),
            )
            Espresso.pressBack()
            compose.waitUntil(10000) {
                compose
                    .onAllNodesWithText(context.getString(R.string.read_along))
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            compose.onNodeWithText(context.getString(R.string.read_along)).performClick()
            compose.waitUntil(15000) {
                paths.contains("/books/files/94304/serve") &&
                    findWeb(context.window.decorView) != null
            }
            compose.waitUntil(15000) {
                evaluate(
                    "!!document.querySelector('foliate-view')?.renderer?.getContents().some(x=>x.doc?.querySelector('.bo-readalong-active'))"
                ) == "true"
            }
            assertFalse(paths.contains("/books/files/94302/serve"))
            Espresso.pressBack()
        } finally {
            compose.runOnIdle {
                deps.playerManager().stop()
                session.signOut()
            }
            cache.deleteRecursively()
            file.delete()
            server.shutdown()
        }
    }

    private fun findWeb(view: View): WebView? {
        if (view is WebView) return view
        if (view is ViewGroup)
            for (i in 0 until view.childCount) findWeb(view.getChildAt(i))?.let {
                return it
            }
        return null
    }
}
