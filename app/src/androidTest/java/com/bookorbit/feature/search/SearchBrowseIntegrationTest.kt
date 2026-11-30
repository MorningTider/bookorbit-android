package com.bookorbit.feature.search

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.bookorbit.R
import com.bookorbit.core.model.AuthUser
import com.bookorbit.feature.player.AutoTestDependencies
import com.bookorbit.ui.theme.BookOrbitTheme
import dagger.hilt.android.EntryPointAccessors
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.serialization.json.*
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class SearchBrowseIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun realGenreCountSelectionAndReplacementPaging() {
        val context = compose.activity
        val deps = EntryPointAccessors.fromApplication(context, AutoTestDependencies::class.java)
        val requests = CopyOnWriteArrayList<String>()
        val server =
            MockWebServer().apply {
                dispatcher =
                    object : Dispatcher() {
                        override fun dispatch(request: RecordedRequest): MockResponse {
                            requests.add(request.path.orEmpty())
                            val path = request.requestUrl!!.encodedPath
                            val body =
                                if (path.endsWith("/genres")) {
                                    val page =
                                        request.requestUrl!!.queryParameter("page")?.toInt() ?: 0
                                    val name = if (page == 0) "Fixture genre" else "Later genre"
                                    """{"items":[{"id":7,"name":"$name","bookCount":61}],"total":31,"page":$page}"""
                                } else {
                                    val query =
                                        Json.parseToJsonElement(request.body.readUtf8()).jsonObject
                                    val pagination = query["pagination"]!!.jsonObject
                                    val page = pagination["page"]!!.jsonPrimitive.int
                                    """{"items":[{"id":$page,"title":"Genre page $page","addedAt":"now"}],"total":61,"page":$page,"size":30}"""
                                }
                            return MockResponse()
                                .setHeader("Content-Type", "application/json")
                                .setBody(body)
                        }
                    }
                start()
            }
        val url = server.url("/").toString()
        try {
            compose.runOnIdle {
                deps.session().setServerUrl(url)
                deps.session().signIn("fixture", AuthUser(94780, "browse-fixture"))
            }
            val vm = SearchBrowseViewModel(deps.api(), deps.session())
            val search = SearchViewModel(deps.browse())
            compose.setContent { BookOrbitTheme { SearchScreen({}, search, vm) } }
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("Fixture genre · 61").fetchSemanticsNodes().isNotEmpty()
            }
            val screenshot =
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                    .uiAutomation
                    .takeScreenshot()
            val output =
                java.io.File(
                    context.getExternalFilesDir(null),
                    "android-reference-work/search-browse.png",
                )
            output.parentFile!!.mkdirs()
            output.outputStream().use {
                screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
            screenshot.recycle()
            compose
                .onNodeWithText(context.getString(R.string.requests_next))
                .performScrollTo()
                .performClick()
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("Later genre · 61").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Fixture genre · 61").assertDoesNotExist()
            compose.onNodeWithText("Later genre · 61").performClick()
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("Genre page 1").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(context.getString(R.string.requests_next)).performClick()
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("Genre page 2").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Genre page 1").assertDoesNotExist()
            assertTrue(requests.any { it.contains("/genres/7/books/query") })
            assertTrue(requests.any { it.contains("size=30") && it.contains("sort=bookCount") })
        } finally {
            compose.runOnIdle { deps.session().signOut() }
            server.shutdown()
        }
    }
}
