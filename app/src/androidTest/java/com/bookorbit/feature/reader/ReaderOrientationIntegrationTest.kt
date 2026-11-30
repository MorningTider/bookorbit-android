package com.bookorbit.feature.reader

import android.content.res.Configuration
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso
import com.bookorbit.R
import com.bookorbit.app.MainActivity
import com.bookorbit.core.model.AuthUser
import com.bookorbit.core.settings.ReadingOrientation
import com.bookorbit.feature.player.AutoTestDependencies
import dagger.hilt.android.EntryPointAccessors
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.*
import okio.Buffer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ReaderOrientationIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun rotationReopensCurrentChapterAndExitRestoresOrientation() = runBlocking {
        val context = compose.activity
        val deps = EntryPointAccessors.fromApplication(context, AutoTestDependencies::class.java)
        val settings = deps.settings()
        val original = settings.readingOrientation.first()
        val originalInterface = settings.readerInterface.first()
        val readerSettings = ReaderSettingsStore(context, Json { ignoreUnknownKeys = true })
        val originalReader = readerSettings.load()
        val file = File(context.cacheDir, "orientation.epub")
        ZipOutputStream(file.outputStream()).use { zip ->
            fun entry(path: String, text: String) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
            entry("mimetype", "application/epub+zip")
            entry(
                "META-INF/container.xml",
                """<container xmlns="urn:oasis:names:tc:opendocument:xmlns:container" version="1.0"><rootfiles><rootfile full-path="book.opf" media-type="application/oebps-package+xml"/></rootfiles></container>""",
            )
            entry(
                "book.opf",
                """<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="id">orientation</dc:identifier><dc:title>Orientation</dc:title><dc:language>zh</dc:language></metadata><manifest><item id="nav" href="nav.xhtml" properties="nav" media-type="application/xhtml+xml"/><item id="one" href="one.xhtml" media-type="application/xhtml+xml"/><item id="two" href="two.xhtml" media-type="application/xhtml+xml"/></manifest><spine><itemref idref="one"/><itemref idref="two"/></spine></package>""",
            )
            entry(
                "nav.xhtml",
                """<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops"><head><title>目录</title></head><body><nav epub:type="toc"><ol><li><a href="one.xhtml">第一章</a></li><li><a href="two.xhtml">第二章</a></li></ol></nav></body></html>""",
            )
            for ((name, title) in listOf("one" to "第一章", "two" to "第二章")) entry(
                "$name.xhtml",
                """<html xmlns="http://www.w3.org/1999/xhtml"><head><title>$title</title></head><body><h1>$title</h1>""" +
                    (0..200).joinToString("") {
                        "<p id='p$it'>" + ("这是用于核对阅读位置和横竖屏切换的独立测试正文。".repeat(8)) + "</p>"
                    } +
                    "</body></html>",
            )
        }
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
                            val body =
                                when {
                                    path == "/auth/me" ->
                                        """{"id":95001,"username":"orientation"}"""
                                    path == "/dashboard/widgets/batch" ->
                                        """{"items":[{"type":"currently-reading","failed":false,"data":{"books":[{"bookId":95001,"title":"方向测试","authors":[],"progress":0,"hasCover":false,"fileId":95002,"fileFormat":"epub","readFileId":95002,"readFileFormat":"epub","hasAudio":false}]}}]}"""
                                    path == "/books/95001" ->
                                        """{"id":95001,"libraryId":1,"libraryName":"Fixture","status":"active","addedAt":"now","title":"方向测试","authors":[],"files":[{"id":95002,"format":"epub","role":"primary"}]}"""
                                    path.endsWith("/version") -> """{"sha256":"$hash"}"""
                                    path == "/books/files/95002/serve" ->
                                        return MockResponse()
                                            .setHeader("Content-Type", "application/epub+zip")
                                            .setBody(Buffer().write(bytes))
                                    path == "/reader/defaults" -> "{}"
                                    path.startsWith("/dashboard/scrollers/") ||
                                        path == "/user-statistics/daily-reading" ||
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
        fun evaluate(script: String): String {
            val value = AtomicReference("")
            val done = CountDownLatch(1)
            compose.runOnIdle {
                val web = findWeb(compose.activity.window.decorView)
                if (web == null || web.alpha < .99f) {
                    done.countDown()
                    return@runOnIdle
                }
                web.evaluateJavascript(script) {
                    value.set(it)
                    done.countDown()
                }
            }
            assertTrue(done.await(5, TimeUnit.SECONDS))
            return value.get()
        }
        try {
            settings.setReaderInterface(com.bookorbit.core.settings.ReaderInterface.APP)
            settings.setReadingOrientation(ReadingOrientation.LANDSCAPE)
            readerSettings.save(ReaderSettings())
            readerSettings.markPagingHintSeen()
            compose.runOnIdle {
                deps.session().setServerUrl(url)
                deps.session().signIn("fixture", AuthUser(95001, "orientation"))
            }
            val read = context.getString(R.string.read)
            compose.waitUntil(10000) {
                compose.onAllNodesWithText(read).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(read).performClick()
            compose.waitUntil(20000) {
                compose.activity.resources.configuration.orientation ==
                    Configuration.ORIENTATION_LANDSCAPE &&
                    evaluate("!!document.querySelector('foliate-view')?.lastLocation") == "true"
            }
            evaluate("void document.querySelector('foliate-view').goTo('two.xhtml#p80')")
            compose.waitUntil(15000) {
                evaluate("document.querySelector('foliate-view')?.lastLocation?.source")
                    .contains("two.xhtml")
            }
            compose.waitForIdle()
            settings.setReadingOrientation(ReadingOrientation.PORTRAIT)
            compose.waitUntil(20000) {
                compose.activity.resources.configuration.orientation ==
                    Configuration.ORIENTATION_PORTRAIT &&
                    evaluate("document.querySelector('foliate-view')?.lastLocation?.source")
                        .contains("two.xhtml")
            }
            assertTrue(
                evaluate("document.querySelector('foliate-view')?.lastLocation?.fraction ?? 0")
                    .toDouble() > .5
            )
            Espresso.pressBack()
            compose.waitUntil(10000) {
                compose.onAllNodesWithText(read).fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(
                android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
                compose.activity.requestedOrientation,
            )
        } finally {
            settings.setReadingOrientation(original)
            settings.setReaderInterface(originalInterface)
            readerSettings.save(originalReader)
            compose.runOnIdle { deps.session().signOut() }
            File(context.cacheDir, "reader-cache/${fontDigest("${url.trimEnd('/')}|95001")}")
                .deleteRecursively()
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
