package com.bookorbit.feature.notes

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.bookorbit.R
import com.bookorbit.core.model.AuthUser
import com.bookorbit.feature.player.AutoTestDependencies
import com.bookorbit.ui.theme.BookOrbitTheme
import dagger.hilt.android.EntryPointAccessors
import java.util.concurrent.CopyOnWriteArrayList
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class NotesIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun nativePagingSortAndNoteFilterUseServerQueries() {
        val context = compose.activity
        val deps = EntryPointAccessors.fromApplication(context, AutoTestDependencies::class.java)
        val queries = CopyOnWriteArrayList<String>()
        val server =
            MockWebServer().apply {
                dispatcher =
                    object : Dispatcher() {
                        override fun dispatch(request: RecordedRequest): MockResponse {
                            queries.add(request.path.orEmpty())
                            val page = request.requestUrl!!.queryParameter("page")?.toInt() ?: 1
                            val filtered = request.requestUrl!!.queryParameter("hasNote") == "true"
                            val text = if (filtered) "Only note fixture" else "Page $page fixture"
                            return MockResponse()
                                .setHeader("Content-Type", "application/json")
                                .setBody(
                                    """{"items":[{"id":$page,"bookId":1,"text":"$text","note":"Fixture note"}],"total":61,"page":$page,"pageSize":30}"""
                                )
                        }
                    }
                start()
            }
        val url = server.url("/").toString()
        try {
            compose.runOnIdle {
                deps.session().setServerUrl(url)
                deps.session().signIn("fixture", AuthUser(94770, "notes-fixture"))
            }
            val vm = NotesViewModel(deps.api(), deps.session())
            compose.setContent { BookOrbitTheme { NotesScreen({}, vm) } }
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("Page 1 fixture").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(context.getString(R.string.requests_next)).performClick()
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("Page 2 fixture").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Page 1 fixture").assertDoesNotExist()
            compose.onNodeWithText(context.getString(R.string.notes_oldest)).performClick()
            compose.waitUntil(10000) {
                queries.any { it.contains("sortDir=asc") && it.contains("page=1") }
            }
            compose.onNodeWithText(context.getString(R.string.with_notes)).performClick()
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("Only note fixture").fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue(queries.any { it.contains("hasNote=true") && it.contains("pageSize=30") })
        } finally {
            compose.runOnIdle { deps.session().signOut() }
            server.shutdown()
        }
    }
}
