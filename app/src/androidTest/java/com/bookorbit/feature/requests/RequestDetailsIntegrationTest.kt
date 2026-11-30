package com.bookorbit.feature.requests

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso
import com.bookorbit.R
import com.bookorbit.app.MainActivity
import com.bookorbit.core.model.AuthUser
import com.bookorbit.feature.player.AutoTestDependencies
import dagger.hilt.android.EntryPointAccessors
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class RequestDetailsIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun serverFiltersFreshDetailsAndPersonalHideRestore() {
        val context = compose.activity
        val deps = EntryPointAccessors.fromApplication(context, AutoTestDependencies::class.java)
        val hidden = AtomicBoolean(false)
        val calls = CopyOnWriteArrayList<RecordedRequest>()
        val server = MockWebServer()
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    calls.add(request)
                    val path = request.requestUrl!!.encodedPath.removePrefix("/api/v1")
                    fun row() =
                        """{"id":1,"userId":94803,"title":"详情筛选测试","authors":["测试作者"],"mediaKind":"audiobook","status":"available","dismissed":${hidden.get()},"requesterName":"申请读者","decidedByName":"审批管理员","decidedAt":"2026-11-30T00:01:00Z","createdAt":"2026-11-29T00:00:00Z","updatedAt":"2026-11-30T00:02:00Z","note":"申请备注测试","decisionNote":"审批备注测试","providerKey":"catalogue","providerId":"edition-1","isbn13":"9780306406157","matchedBookId":99}"""
                    val body =
                        when {
                            path == "/auth/me" ->
                                """{"id":94803,"username":"details","permissions":["book_request_access"]}"""
                            path == "/book-requests/1/dismiss" -> {
                                hidden.set(true)
                                row()
                            }
                            path == "/book-requests/1/restore" -> {
                                hidden.set(false)
                                row()
                            }
                            path == "/book-requests/1" -> row()
                            path == "/book-requests" -> {
                                val wantHidden =
                                    request.requestUrl!!.queryParameter("view") == "hidden"
                                if (hidden.get() == wantHidden) """{"items":[${row()}],"total":1}"""
                                else """{"items":[],"total":0}"""
                            }
                            path == "/metadata-fetch/providers" -> "[]"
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
        fun filter(group: String, option: String) {
            val tag = "request-$group-filters"
            compose.onNodeWithTag("requests-list").performScrollToNode(hasTestTag(tag))
            compose.onNodeWithTag(tag).performScrollToNode(hasTestTag("request-$group-$option"))
            compose.onNodeWithTag("request-$group-$option").performClick()
        }
        fun detailAction(id: Int) {
            val text = context.getString(id)
            compose.onNodeWithTag("request-detail-list").performScrollToNode(hasText(text))
            compose
                .onNode(hasText(text) and hasAnyAncestor(hasTestTag("request-detail-list")))
                .performClick()
        }
        fun openDetail() {
            compose.waitUntil(10000) {
                compose
                    .onAllNodesWithTag("request-details-open-1")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            compose
                .onNodeWithTag("requests-list")
                .performScrollToNode(hasTestTag("request-details-open-1"))
            compose.onNodeWithTag("request-details-open-1").performClick()
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("申请读者").fetchSemanticsNodes().isNotEmpty()
            }
        }
        try {
            compose.runOnIdle {
                deps.session().setServerUrl(url)
                deps
                    .session()
                    .signIn(
                        "fixture",
                        AuthUser(94803, "details", permissions = listOf("book_request_access")),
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
            filter("view", "FINISHED")
            filter("medium", "AUDIOBOOK")
            compose.waitUntil(10000) {
                calls.any {
                    it.requestUrl!!.queryParameter("view") == "finished" &&
                        it.requestUrl!!.queryParameter("mediaKind") == "audiobook"
                }
            }
            openDetail()
            compose.onNodeWithTag("request-detail-list").performScrollToNode(hasText("审批管理员"))
            compose.onNodeWithText("审批管理员").assertIsDisplayed()
            compose.onNodeWithTag("request-detail-list").performScrollToNode(hasText("edition-1"))
            compose.onNodeWithText("edition-1").assertIsDisplayed()
            compose.waitForIdle()
            // Compose idleness does not include the Android dialog window fade.
            android.os.SystemClock.sleep(400)
            val screenshot =
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                    .uiAutomation
                    .takeScreenshot()
            val output =
                java.io.File(
                    context.getExternalFilesDir(null),
                    "android-reference-work/request-details.png",
                )
            output.parentFile!!.mkdirs()
            output.outputStream().use {
                screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
            screenshot.recycle()
            detailAction(R.string.requests_hide)
            compose.waitUntil(10000) { hidden.get() }
            Espresso.pressBack()
            compose.waitUntil(5000) {
                compose.onAllNodesWithTag("request-detail-list").fetchSemanticsNodes().isEmpty()
            }
            filter("view", "HIDDEN")
            openDetail()
            detailAction(R.string.requests_restore)
            compose.waitUntil(10000) { !hidden.get() }
            Espresso.pressBack()
            compose.waitUntil(5000) {
                compose.onAllNodesWithTag("request-detail-list").fetchSemanticsNodes().isEmpty()
            }
            filter("view", "FINISHED")
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("详情筛选测试").fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(1, calls.count { it.requestUrl!!.encodedPath.endsWith("/dismiss") })
            assertEquals(1, calls.count { it.requestUrl!!.encodedPath.endsWith("/restore") })
            assertFalse(
                calls.any {
                    it.requestUrl!!.encodedPath.endsWith("/cancel") ||
                        it.requestUrl!!.encodedPath.contains("/books/")
                }
            )
        } finally {
            compose.runOnIdle { deps.session().signOut() }
            server.shutdown()
        }
    }
}
