package com.bookorbit.feature.downloads

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.bookorbit.R
import com.bookorbit.core.model.*
import com.bookorbit.feature.player.AutoTestDependencies
import com.bookorbit.ui.theme.BookOrbitTheme
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class DownloadSuggestionsIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun suggestionDownloadsThenRemovalRequiresConfirmation() = runBlocking {
        val context = compose.activity
        val deps = EntryPointAccessors.fromApplication(context, AutoTestDependencies::class.java)
        val bookId = 94751
        val server =
            MockWebServer().apply {
                dispatcher =
                    object : Dispatcher() {
                        override fun dispatch(request: RecordedRequest): MockResponse {
                            val path = request.requestUrl!!.encodedPath.removePrefix("/api/v1")
                            val body =
                                when {
                                    path == "/dashboard/scrollers/continue-reading" ->
                                        """[{"id":94751,"title":"Suggested fixture","authors":["Fixture author"],"addedAt":"now","files":[{"id":94752,"format":"txt","role":"primary","sizeBytes":4}]}]"""
                                    path == "/books/94751" ->
                                        """{"id":94751,"libraryId":1,"libraryName":"Fixture","status":"active","addedAt":"now","title":"Suggested fixture","files":[{"id":94752,"format":"txt","role":"primary","sizeBytes":4}]}"""
                                    path.endsWith("/94752/serve") -> "TEST"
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
        val wifiOnly = deps.settings().wifiOnlyDownloads.first()
        try {
            compose.runOnIdle {
                deps.session().setServerUrl(url)
                deps.session().signIn("fixture", AuthUser(94750, "suggestion-fixture"))
            }
            deps.settings().setWifiOnlyDownloads(false)
            deps.downloads().delete(bookId)
            val vm = DownloadsViewModel(deps.downloads(), deps.browse(), deps.api(), deps.session())
            compose.setContent { BookOrbitTheme { DownloadsScreen({}, vm) } }
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("Suggested fixture").fetchSemanticsNodes().isNotEmpty()
            }
            compose
                .onNodeWithText(context.getString(R.string.download_all_suggested))
                .performClick()
            compose.waitUntil(20000) {
                runBlocking {
                    deps.database().downloadDao().get(bookId)?.status?.isCompleteDownloadStatus() ==
                        true
                }
            }
            assertEquals(4L, deps.database().downloadDao().get(bookId)!!.sizeBytes)
            compose.onNodeWithContentDescription(context.getString(R.string.delete)).performClick()
            compose.onNodeWithText(context.getString(R.string.cancel)).performClick()
            assertNotNull(deps.database().downloadDao().get(bookId))
            compose.onNodeWithContentDescription(context.getString(R.string.delete)).performClick()
            compose
                .onNode(hasText(context.getString(R.string.delete)) and hasClickAction())
                .performClick()
            compose.waitUntil(10000) {
                runBlocking { deps.database().downloadDao().get(bookId) == null }
            }
        } finally {
            deps.downloads().delete(bookId)
            deps.settings().setWifiOnlyDownloads(wifiOnly)
            compose.runOnIdle { deps.session().signOut() }
            server.shutdown()
        }
    }
}
