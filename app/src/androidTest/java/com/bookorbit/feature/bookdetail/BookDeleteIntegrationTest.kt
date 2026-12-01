package com.bookorbit.feature.bookdetail

import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.SavedStateHandle
import com.bookorbit.R
import com.bookorbit.app.MainActivity
import com.bookorbit.core.model.AuthUser
import com.bookorbit.core.network.ImageUrls
import com.bookorbit.feature.player.AutoTestDependencies
import com.bookorbit.ui.LocalImageUrls
import com.bookorbit.ui.theme.BookOrbitTheme
import dagger.hilt.android.EntryPointAccessors
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class BookDeleteIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun unauthorizedActionHidden() = runDelete(false)

    @Test fun cancelAndFailedDeletionRetainDetailUntilConfirmedSuccess() = runDelete(true)

    @Test fun readonlyLibraryExplainsRecordOnlyDeletion() = runDelete(true, true)

    private fun runDelete(allowed: Boolean, readOnly: Boolean = false) {
        val context = compose.activity
        val deps = EntryPointAccessors.fromApplication(context, AutoTestDependencies::class.java)
        val deletes = CopyOnWriteArrayList<String>()
        val returned = AtomicBoolean()
        val server =
            MockWebServer().apply {
                dispatcher =
                    object : Dispatcher() {
                        override fun dispatch(request: RecordedRequest): MockResponse {
                            val path = request.requestUrl!!.encodedPath.removePrefix("/api/v1")
                            if (request.method == "DELETE") {
                                deletes.add(request.body.readUtf8())
                                assertEquals("/books", path)
                                return MockResponse()
                                    .setResponseCode(if (deletes.size == 1) 503 else 204)
                            }
                            val body =
                                when (path) {
                                    "/books/94795" ->
                                        """{"id":94795,"libraryId":1,"libraryName":"Fixture","status":"active","addedAt":"now","title":"Delete fixture","libraryReadOnly":$readOnly,"files":[]}"""
                                    else -> "[]"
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
                        AuthUser(
                            94794,
                            "delete-fixture",
                            permissions =
                                if (allowed) listOf("library_delete_books") else emptyList(),
                        ),
                    )
            }
            val vm =
                BookDetailViewModel(
                    SavedStateHandle(mapOf("id" to 94795)),
                    deps.detailRepository(),
                    deps.downloads(),
                    deps.session(),
                    deps.personalRatings(),
                )
            compose.runOnUiThread {
                context.setContent {
                    CompositionLocalProvider(LocalImageUrls provides ImageUrls(deps.session())) {
                        BookOrbitTheme {
                            BookDetailScreen(
                                { returned.set(true) },
                                {},
                                {},
                                {},
                                {},
                                {},
                                { _, _ -> },
                                { _, _ -> },
                                vm,
                            )
                        }
                    }
                }
            }
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("Delete fixture").fetchSemanticsNodes().isNotEmpty()
            }
            fun menu() {
                compose
                    .onNodeWithContentDescription(context.getString(R.string.detail_more_actions))
                    .performClick()
            }
            menu()
            if (!allowed) {
                compose
                    .onNodeWithText(context.getString(R.string.detail_delete_book))
                    .assertDoesNotExist()
                compose.runOnIdle { vm.deleteLibraryBook() }
                assertTrue(deletes.isEmpty())
                return
            }
            compose.onNodeWithText(context.getString(R.string.detail_delete_book)).performClick()
            compose
                .onNodeWithText(
                    context.getString(
                        if (readOnly) R.string.detail_delete_readonly_confirm
                        else R.string.detail_delete_book_confirm,
                        "Delete fixture",
                    )
                )
                .assertIsDisplayed()
            compose.onNodeWithText(context.getString(R.string.cancel)).performClick()
            assertTrue(deletes.isEmpty())
            menu()
            compose.onNodeWithText(context.getString(R.string.detail_delete_book)).performClick()
            compose
                .onAllNodesWithText(context.getString(R.string.detail_delete_book))
                .onLast()
                .performClick()
            compose.waitUntil(10000) {
                compose
                    .onAllNodesWithText(context.getString(R.string.detail_delete_book_failed))
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            assertFalse(returned.get())
            compose
                .onAllNodesWithText(context.getString(R.string.detail_delete_book))
                .onLast()
                .performClick()
            compose.waitUntil(10000) { returned.get() }
            assertEquals(2, deletes.size)
            deletes.forEach {
                assertEquals("{\"bookIds\":[94795]}", Json.parseToJsonElement(it).toString())
            }
        } finally {
            compose.runOnIdle { deps.session().signOut() }
            server.shutdown()
        }
    }
}
