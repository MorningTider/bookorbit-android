package com.bookorbit.feature.requests

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.bookorbit.R
import com.bookorbit.app.MainActivity
import com.bookorbit.core.model.AuthUser
import com.bookorbit.feature.player.AutoTestDependencies
import dagger.hilt.android.EntryPointAccessors
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.serialization.json.*
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class BookRequestsIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun nativeEntrySubmitPaginationAndCancellationConfirmation() {
        val context = compose.activity
        val deps = EntryPointAccessors.fromApplication(context, AutoTestDependencies::class.java)
        val submitted = CopyOnWriteArrayList<String>()
        val cancelled = AtomicBoolean(false)
        val urls = CopyOnWriteArrayList<String>()
        val server = MockWebServer()
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = request.requestUrl!!.encodedPath.removePrefix("/api/v1")
                    urls.add(request.path.orEmpty())
                    fun row(id: Int, title: String, status: String = "pending") =
                        """{"id":$id,"userId":94801,"title":"$title","authors":["测试作者"],"mediaKind":"ebook","status":"$status","download":null}"""
                    val body =
                        when {
                            path == "/auth/me" ->
                                """{"id":94801,"username":"requests","permissions":["book_request_access"]}"""
                            path == "/book-requests" && request.method == "POST" -> {
                                submitted.add(request.body.readUtf8())
                                """{"request":${row(3,"新书测试")},"subscribed":true}"""
                            }
                            path == "/book-requests/1/cancel" -> {
                                val body =
                                    Json.parseToJsonElement(request.body.readUtf8()).jsonObject
                                assertFalse(body["deleteFiles"]?.jsonPrimitive?.boolean ?: false)
                                cancelled.set(true)
                                row(1, "待审批测试", "cancelled")
                            }
                            path == "/book-requests" -> {
                                if (request.requestUrl!!.queryParameter("page") == "2")
                                    """{"items":[${row(2,"第二页测试")}],"total":21}"""
                                else
                                    """{"items":[${row(1,"待审批测试", if(cancelled.get()) "cancelled" else "pending")}],"total":21}"""
                            }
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
        server.start()
        val url = server.url("/").toString()
        fun scrollTo(id: Int): SemanticsNodeInteraction {
            val text = context.getString(id)
            compose.onNodeWithTag("requests-list").performScrollToNode(hasText(text))
            return compose.onNodeWithText(text)
        }
        try {
            compose.runOnIdle {
                deps.session().setServerUrl(url)
                deps
                    .session()
                    .signIn(
                        "fixture",
                        AuthUser(94801, "requests", permissions = listOf("book_request_access")),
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
            compose.onNodeWithText(context.getString(R.string.requests_mine)).performClick()
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("待审批测试").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(context.getString(R.string.requests_pending)).assertExists()
            val screenshot =
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                    .uiAutomation
                    .takeScreenshot()
            val output =
                java.io.File(
                    context.getExternalFilesDir(null),
                    "android-reference-work/requests-list.png",
                )
            output.parentFile!!.mkdirs()
            output.outputStream().use {
                screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
            screenshot.recycle()
            scrollTo(R.string.requests_next).performClick()
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("第二页测试").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("待审批测试").assertDoesNotExist()
            scrollTo(R.string.requests_previous).performClick()
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("待审批测试").fetchSemanticsNodes().isNotEmpty()
            }
            scrollTo(R.string.requests_cancel_title).performClick()
            compose.onNodeWithText(context.getString(R.string.cancel)).performClick()
            assertFalse(cancelled.get())
            scrollTo(R.string.requests_cancel_title).performClick()
            compose
                .onNodeWithText(context.getString(R.string.requests_confirm_cancel))
                .performClick()
            compose.waitUntil(10000) {
                compose
                    .onAllNodesWithText(context.getString(R.string.requests_cancelled))
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            compose.onNodeWithText(context.getString(R.string.requests_find)).performClick()
            scrollTo(R.string.requests_title).performTextInput("新书测试")
            scrollTo(R.string.requests_submit).performClick()
            compose.waitUntil(10000) { submitted.size == 1 }
            compose.waitUntil(10000) {
                compose
                    .onAllNodesWithText(context.getString(R.string.requests_joined))
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            assertTrue(urls.any { it.contains("page=2") && it.contains("limit=20") })
            assertEquals(
                "新书测试",
                Json.parseToJsonElement(submitted.single())
                    .jsonObject["title"]!!
                    .jsonPrimitive
                    .content,
            )
        } finally {
            compose.runOnIdle { deps.session().signOut() }
            server.shutdown()
        }
    }
}
