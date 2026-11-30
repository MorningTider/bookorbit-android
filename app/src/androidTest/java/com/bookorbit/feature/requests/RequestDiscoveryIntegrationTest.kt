package com.bookorbit.feature.requests

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.bookorbit.R
import com.bookorbit.app.MainActivity
import com.bookorbit.core.model.AuthUser
import com.bookorbit.feature.player.AutoTestDependencies
import dagger.hilt.android.EntryPointAccessors
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.serialization.json.*
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class RequestDiscoveryIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun lookupAvailabilityChooseAndSubmitPreservesEditionIdentity() = runLookup(false)

    @Test fun combinedLookupChoosesAudiobookWithoutLosingEditionIdentity() = runLookup(true)

    private fun runLookup(both: Boolean) {
        val context = compose.activity
        val deps = EntryPointAccessors.fromApplication(context, AutoTestDependencies::class.java)
        val submissions = CopyOnWriteArrayList<String>()
        val searches = CopyOnWriteArrayList<RecordedRequest>()
        val server = MockWebServer()
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = request.requestUrl!!.encodedPath.removePrefix("/api/v1")
                    val body =
                        when {
                            path == "/auth/me" ->
                                """{"id":94802,"username":"discovery","permissions":["book_request_access"]}"""
                            path == "/metadata-fetch/providers" ->
                                """[{"key":"catalogue","label":"测试书目"}]"""
                            path == "/metadata-fetch/stream" -> {
                                searches.add(request)
                                return MockResponse()
                                    .setHeader("Content-Type", "text/event-stream")
                                    .setBody(
                                        "data: {\"provider\":\"catalogue\",\"providerId\":\"owned\",\"title\":\"已有馆藏测试\"}\n\n" +
                                            "data: {\"provider\":\"catalogue\",\"providerId\":\"following\",\"title\":\"已关注测试\"}\n\n" +
                                            "data: {\"provider\":\"catalogue\",\"providerId\":\"edition-1\",\"title\":\"所选版本测试\",\"authors\":[\"作者甲\",\"作者乙\"],\"isbn13\":\"9780306406157\",\"publishedYear\":2020,\"language\":\"zh\"}\n\n"
                                    )
                            }
                            path == "/book-requests/availability" -> {
                                assertEquals(
                                    if (both) 6 else 3,
                                    Json.parseToJsonElement(request.body.readUtf8())
                                        .jsonObject["items"]!!
                                        .jsonArray
                                        .size,
                                )
                                val rows =
                                    """{"ownedBookId":9,"alreadySubscribed":false},{"existingRequestId":4,"alreadySubscribed":true},{"existingRequestId":5,"existingRequestStatus":"pending","alreadySubscribed":false}"""
                                "[" + rows + (if (both) "," + rows else "") + "]"
                            }
                            path == "/book-requests" && request.method == "POST" -> {
                                submissions.add(request.body.readUtf8())
                                """{"request":{"id":5,"userId":1,"title":"所选版本测试","mediaKind":"ebook","status":"pending"},"subscribed":true}"""
                            }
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
        server.start()
        val url = server.url("/").toString()
        fun scroll(text: String): SemanticsNodeInteraction {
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
                        AuthUser(94802, "discovery", permissions = listOf("book_request_access")),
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
            compose.onNodeWithText(context.getString(R.string.requests_find)).performClick()
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("测试书目").fetchSemanticsNodes().isNotEmpty()
            }
            scroll(context.getString(R.string.requests_find_query)).performTextInput("版本测试")
            scroll(context.getString(R.string.requests_find_author)).performTextInput("作者条件")
            if (both) scroll(context.getString(R.string.requests_media_all)).performClick()
            scroll(context.getString(R.string.requests_find_search)).performClick()
            compose.waitUntil(5000) {
                compose.runOnIdle {
                    androidx.core.view.ViewCompat.getRootWindowInsets(context.window.decorView)
                        ?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()) != true
                }
            }
            val chooseTag = "request-choose-$both-edition-1"
            compose.waitUntil(10000) {
                compose
                    .onAllNodesWithTag(chooseTag)
                    .filter(isEnabled())
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            if (!both) {
                scroll(context.getString(R.string.requests_find_owned)).assertIsDisplayed()
                scroll(context.getString(R.string.requests_find_following)).assertIsDisplayed()
            }
            val screenshot =
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                    .uiAutomation
                    .takeScreenshot()
            val output =
                java.io.File(
                    context.getExternalFilesDir(null),
                    "android-reference-work/request-discovery.png",
                )
            output.parentFile!!.mkdirs()
            output.outputStream().use {
                screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
            screenshot.recycle()
            compose.onNodeWithTag("requests-list").performScrollToNode(hasTestTag(chooseTag))
            compose.onNodeWithTag(chooseTag).performClick()
            scroll(context.getString(R.string.requests_title)).assertTextContains("所选版本测试")
            scroll(context.getString(R.string.requests_submit)).performClick()
            compose.waitUntil(10000) { submissions.isNotEmpty() }
            compose.waitUntil(10000) {
                compose
                    .onAllNodesWithText(context.getString(R.string.requests_joined))
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            val body = Json.parseToJsonElement(submissions.single()).jsonObject
            assertTrue(searches.all { it.requestUrl!!.queryParameter("author") == "作者条件" })
            assertEquals("catalogue", body["providerKey"]!!.jsonPrimitive.content)
            assertEquals("edition-1", body["providerId"]!!.jsonPrimitive.content)
            assertEquals(2, body["authors"]!!.jsonArray.size)
            assertEquals("9780306406157", body["isbn13"]!!.jsonPrimitive.content)
            assertEquals(
                if (both) "audiobook" else "ebook",
                body["mediaKind"]!!.jsonPrimitive.content,
            )
            assertEquals(
                if (both) listOf("ebook", "audiobook") else listOf("ebook"),
                searches.map { it.requestUrl!!.queryParameter("mediaKind") },
            )
        } finally {
            compose.runOnIdle { deps.session().signOut() }
            server.shutdown()
        }
    }
}
