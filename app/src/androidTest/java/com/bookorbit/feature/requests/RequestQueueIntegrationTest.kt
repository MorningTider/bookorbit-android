package com.bookorbit.feature.requests

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.bookorbit.R
import com.bookorbit.app.MainActivity
import com.bookorbit.core.model.AuthUser
import com.bookorbit.feature.player.AutoTestDependencies
import dagger.hilt.android.EntryPointAccessors
import java.util.concurrent.CopyOnWriteArrayList
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class RequestQueueIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun adminQueueRequiresConfirmationAndRefreshesAfterApproval() {
        val context = compose.activity
        val deps = EntryPointAccessors.fromApplication(context, AutoTestDependencies::class.java)
        val decisions = CopyOnWriteArrayList<String>()
        val userJson =
            """{"id":94802,"username":"queue-fixture","permissions":["book_request_access","manage_book_requests"]}"""
        fun row() =
            """{"id":1,"userId":94803,"title":"Queue fixture","mediaKind":"ebook","status":"${if (decisions.isEmpty()) "pending" else "approved"}"}"""
        val server =
            MockWebServer().apply {
                dispatcher =
                    object : Dispatcher() {
                        override fun dispatch(request: RecordedRequest): MockResponse {
                            val path = request.requestUrl!!.encodedPath.removePrefix("/api/v1")
                            val body =
                                when {
                                    path == "/auth/me" -> userJson
                                    path == "/admin/book-requests/1/approve" -> {
                                        decisions.add(request.body.readUtf8())
                                        row()
                                    }
                                    path == "/admin/book-requests" ->
                                        """{"items":[${row()}],"total":1}"""
                                    path == "/book-requests" -> """{"items":[],"total":0}"""
                                    path == "/dashboard/widgets/batch" -> """{"items":[]}"""
                                    path.startsWith("/dashboard/scrollers/") ||
                                        path == "/user-statistics/daily-reading" -> "[]"
                                    else -> return MockResponse().setResponseCode(404)
                                }
                            return MockResponse()
                                .setHeader("Content-Type", "application/json")
                                .setBody(body)
                        }
                    }
                start()
            }
        val fixtureUrl = server.url("/").toString()
        try {
            compose.runOnIdle {
                deps.session().setServerUrl(fixtureUrl)
                deps
                    .session()
                    .signIn(
                        "fixture",
                        AuthUser(
                            94802,
                            "queue-fixture",
                            permissions = listOf("book_request_access", "manage_book_requests"),
                        ),
                    )
            }
            val more = context.getString(R.string.tab_you)
            compose.waitUntil(10000) {
                compose.onAllNodesWithContentDescription(more).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithContentDescription(more).performClick()
            compose
                .onNodeWithText(context.getString(R.string.requests_navigation))
                .performScrollTo()
                .performClick()
            compose.onNodeWithText(context.getString(R.string.requests_queue)).performClick()
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("Queue fixture").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(context.getString(R.string.requests_approve)).performClick()
            compose.onNodeWithText(context.getString(R.string.cancel)).performClick()
            assertTrue(decisions.isEmpty())
            compose.onNodeWithText(context.getString(R.string.requests_approve)).performClick()
            compose
                .onNodeWithText(context.getString(R.string.requests_decision_note))
                .performTextInput("Fixture approval")
            compose
                .onAllNodesWithText(context.getString(R.string.requests_approve))
                .onLast()
                .performClick()
            compose.waitUntil(10000) { decisions.size == 1 }
            compose.waitUntil(10000) {
                compose
                    .onAllNodesWithText(context.getString(R.string.requests_approved))
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            assertTrue(decisions.single().contains("Fixture approval"))
        } finally {
            compose.runOnIdle { deps.session().signOut() }
            server.shutdown()
        }
    }
}
