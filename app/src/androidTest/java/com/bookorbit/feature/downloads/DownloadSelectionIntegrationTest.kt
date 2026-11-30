package com.bookorbit.feature.downloads

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.bookorbit.R
import com.bookorbit.core.db.DownloadEntity
import com.bookorbit.core.model.*
import com.bookorbit.feature.player.AutoTestDependencies
import com.bookorbit.ui.theme.BookOrbitTheme
import dagger.hilt.android.EntryPointAccessors
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class DownloadSelectionIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val book =
        BookDetail(
            94101,
            1,
            "Library",
            "active",
            "now",
            title = "Same title",
            files =
                listOf(
                    BookFileRef(94102, "epub", "primary", sizeBytes = 4),
                    BookFileRef(94103, "pdf", "supplementary", sizeBytes = 4),
                    BookFileRef(94104, "txt", "supplementary", sizeBytes = 4),
                ),
        )

    @Test
    fun formatSheetConfirmsOnlyTheChosenFile() {
        var chosen: List<Int>? = null
        compose.setContent {
            BookOrbitTheme {
                DownloadOptionsSheet(
                    book.copy(
                        files = book.files.map { it.copy(filename = "file-${it.id}.${it.format}") }
                    ),
                    { chosen = it },
                    {},
                )
            }
        }
        compose
            .onNodeWithText(compose.activity.getString(R.string.download_select_none))
            .performClick()
        compose.onNodeWithText("file-94103.pdf").performClick()
        compose
            .onNodeWithText(compose.activity.getString(R.string.download_selected_files, 1))
            .performClick()
        assertEquals(listOf(94103), chosen)
    }

    @Test
    fun workerAddsOnlyChosenFormatsAndRetryKeepsSelectionAndExistingBytes() = runBlocking {
        val context = compose.activity
        val deps = EntryPointAccessors.fromApplication(context, AutoTestDependencies::class.java)
        val session = deps.session()
        val requested = CopyOnWriteArrayList<String>()
        val server =
            MockWebServer().apply {
                dispatcher =
                    object : Dispatcher() {
                        override fun dispatch(request: RecordedRequest): MockResponse {
                            val path = request.requestUrl!!.encodedPath
                            requested.add(path)
                            return when {
                                path.endsWith("/94103/serve") ->
                                    MockResponse()
                                        .setBody("PDF!")
                                        .setBodyDelay(200, TimeUnit.MILLISECONDS)
                                path.endsWith("/94104/serve") -> MockResponse().setBody("TXT!")
                                else -> MockResponse().setResponseCode(404)
                            }
                        }
                    }
                start()
            }
        val serverUrl = server.url("/").toString()
        compose.runOnIdle {
            session.setServerUrl(serverUrl)
            session.signIn("fixture", AuthUser(94101, "download-fixture"))
        }
        val repo = deps.downloads()
        val dao = deps.database().downloadDao()
        val root =
            DownloadFolders.internalDir(context, session.dataScope, book.id).apply { mkdirs() }
        val original = File(root, "original.epub").apply { writeText("OLD!") }
        val cover = File(root, "original-cover.png").apply { writeText("COVER") }
        val settings = deps.settings()
        val wifiOnly = settings.wifiOnlyDownloads.first()
        try {
            settings.setWifiOnlyDownloads(false)
            dao.upsert(
                DownloadEntity(
                    book.id,
                    book.title,
                    "Author",
                    "",
                    false,
                    "epub",
                    4,
                    0,
                    Uri.fromFile(cover).toString(),
                    Json.encodeToString(book),
                    Json.encodeToString(
                        listOf(
                            DownloadedFile(
                                94102,
                                Uri.fromFile(original).toString(),
                                format = "epub",
                            )
                        )
                    ),
                    "COMPLETE",
                    1f,
                )
            )
            repo.startDownload(book, listOf(94103))
            assertTrue(repo.localFiles(book.id).containsKey(94102))
            suspend fun complete() {
                withTimeout(20000) {
                    while (dao.get(book.id)?.status?.isCompleteDownloadStatus() != true) delay(50)
                }
            }
            complete()
            val first = dao.get(book.id)!!
            assertEquals(setOf(94102, 94103), repo.localFiles(book.id).keys)
            assertEquals("OLD!", original.readText())
            assertEquals(Uri.fromFile(cover).toString(), first.coverLocalPath)
            assertEquals(book.files, repo.cachedBook(book.id)!!.files)
            DownloadSelection.write(context, session.dataScope, book.id, listOf(94104), Json)
            dao.updateFailure(book.id, "FAILED", "fixture retry")
            repo.retryDownload(book.id)
            complete()
            assertEquals(setOf(94102, 94103, 94104), repo.localFiles(book.id).keys)
            assertEquals("OLD!", original.readText())
            assertEquals(1, requested.count { it.endsWith("/94103/serve") })
            assertEquals(1, requested.count { it.endsWith("/94104/serve") })
            assertEquals(0, requested.count { it.endsWith("/94102/serve") })
            assertEquals(12L, dao.get(book.id)!!.sizeBytes)
        } finally {
            repo.delete(book.id)
            settings.setWifiOnlyDownloads(wifiOnly)
            compose.runOnIdle { session.signOut() }
            server.shutdown()
        }
    }
}
