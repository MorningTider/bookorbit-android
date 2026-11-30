package com.bookorbit.feature.bookdetail

import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.bookorbit.R
import com.bookorbit.app.MainActivity
import com.bookorbit.core.model.AuthUser
import com.bookorbit.core.model.BookDetail
import com.bookorbit.feature.player.AutoTestDependencies
import com.bookorbit.ui.theme.BookOrbitTheme
import dagger.hilt.android.EntryPointAccessors
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class BookEmailIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun explicitRecipientFailureRetryAndQueuedReceipt() {
        val context = compose.activity
        val deps = EntryPointAccessors.fromApplication(context, AutoTestDependencies::class.java)
        val sends = CopyOnWriteArrayList<String>()
        val server =
            MockWebServer().apply {
                dispatcher =
                    object : Dispatcher() {
                        override fun dispatch(request: RecordedRequest): MockResponse {
                            val path = request.requestUrl!!.encodedPath.removePrefix("/api/v1")
                            val body =
                                when (path) {
                                    "/email/recipients" ->
                                        """[{"id":1,"name":"Fixture reader","email":"fixture@example.invalid"}]"""
                                    "/email/send" -> {
                                        sends.add(request.body.readUtf8())
                                        if (sends.size == 1)
                                            return MockResponse().setResponseCode(503)
                                        """{"queued":1}"""
                                    }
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
        try {
            compose.runOnIdle {
                deps.session().setServerUrl(url)
                deps
                    .session()
                    .signIn(
                        "fixture",
                        AuthUser(94793, "email-fixture", permissions = listOf("email_send")),
                    )
            }
            val book =
                Json { ignoreUnknownKeys = true }
                    .decodeFromString<BookDetail>(
                        """{"id":94795,"libraryId":1,"libraryName":"Fixture","status":"active","addedAt":"now","title":"Email fixture","files":[{"id":94796,"format":"epub","role":"primary","filename":"Fixture.epub"}]}"""
                    )
            val vm = BookEmailViewModel(deps.api(), deps.session())
            compose.runOnUiThread {
                context.setContent { BookOrbitTheme { BookEmailSheet(book, {}, vm) } }
            }
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("Fixture reader").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(context.getString(R.string.email_book_send)).assertIsNotEnabled()
            assertTrue(sends.isEmpty())
            compose.onNodeWithText("Fixture reader").performScrollTo().performClick()
            compose.onNodeWithText(context.getString(R.string.email_book_send)).performClick()
            compose.waitUntil(10000) {
                compose
                    .onAllNodesWithText(context.getString(R.string.email_book_failed))
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            compose.onNodeWithText("Fixture reader").performScrollTo().assertIsDisplayed()
            compose
                .onNodeWithText(context.getString(R.string.email_book_send))
                .assertIsEnabled()
                .performClick()
            compose.waitUntil(10000) {
                compose
                    .onAllNodesWithText(context.getString(R.string.email_book_queued, 1))
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            assertEquals(2, sends.size)
            sends.forEach {
                assertEquals(
                    "{\"bookIds\":[94795],\"recipientIds\":[1]}",
                    Json.parseToJsonElement(it).toString(),
                )
            }
            compose.onNodeWithText(context.getString(R.string.email_book_send)).assertDoesNotExist()
        } finally {
            compose.runOnIdle { deps.session().signOut() }
            server.shutdown()
        }
    }
}
