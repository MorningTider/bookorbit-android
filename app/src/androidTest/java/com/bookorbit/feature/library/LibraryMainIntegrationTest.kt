package com.bookorbit.feature.library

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

class LibraryMainIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun quickSortChangesServerOrderAndDetailBackRefreshesGrid() {
        val context = compose.activity
        val deps = EntryPointAccessors.fromApplication(context, AutoTestDependencies::class.java)
        val queries = CopyOnWriteArrayList<JsonObject>()
        val server =
            MockWebServer().apply {
                dispatcher =
                    object : Dispatcher() {
                        override fun dispatch(request: RecordedRequest): MockResponse {
                            val path = request.requestUrl!!.encodedPath.removePrefix("/api/v1")
                            val body =
                                when {
                                    path == "/series/7/books" ->
                                        """{"items":[{"id":94820,"title":"Series volume fixture","addedAt":"now"}],"total":1,"page":0,"size":50}"""
                                    path == "/libraries" ->
                                        """[{"id":94781,"name":"Fixture library","bookCount":12,"createdAt":"now","updatedAt":"now"}]"""
                                    path == "/libraries/94781/books" -> {
                                        val query =
                                            Json.parseToJsonElement(request.body.readUtf8())
                                                .jsonObject
                                        queries.add(query)
                                        if (
                                            query["collapseSeries"]?.jsonPrimitive?.booleanOrNull ==
                                                true
                                        )
                                            return MockResponse()
                                                .setHeader("Content-Type", "application/json")
                                                .setBody(
                                                    """{"items":[{"id":94801,"title":"Representative","seriesId":7,"seriesName":"Grouped fixture","collapsedSeries":{"bookCount":12,"readCount":2,"coverBookIds":[94801]},"addedAt":"now"}],"total":1,"page":1,"size":50}"""
                                                )
                                        val sort = query["sort"]!!.jsonArray.first().jsonObject
                                        val prefix =
                                            if (sort["field"]!!.jsonPrimitive.content == "addedAt")
                                                "Added"
                                            else "Title"
                                        val items =
                                            (1..12).joinToString(",") {
                                                """{"id":${94800+it},"title":"$prefix fixture $it","authors":["Fixture author"],"seriesIndex":$it,"addedAt":"now","files":[{"id":${94900+it},"format":"epub","role":"primary"}]}"""
                                            }
                                        """{"items":[$items],"total":12,"page":1,"size":50}"""
                                    }
                                    path.startsWith("/books/948") &&
                                        path.count { it == '/' } == 2 ->
                                        """{"id":94801,"title":"Opened fixture","libraryId":94781,"libraryName":"Fixture library","status":"active","addedAt":"now","files":[]}"""
                                    path == "/auth/me" ->
                                        """{"id":94782,"username":"library-fixture"}"""
                                    path == "/dashboard/widgets/batch" -> """{"items":[]}"""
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
            kotlinx.coroutines.runBlocking {
                com.bookorbit.feature.library.filters
                    .FilterPrefsStore(context, Json)
                    .save(94781, com.bookorbit.feature.library.filters.StoredFilterPrefs())
            }
            compose.runOnIdle {
                deps.session().setServerUrl(url)
                deps.session().signIn("fixture", AuthUser(94782, "library-fixture"))
            }
            compose.waitUntil(10000) {
                compose
                    .onAllNodesWithContentDescription(context.getString(R.string.tab_library))
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            compose
                .onNodeWithContentDescription(context.getString(R.string.tab_library))
                .performClick()
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("Title fixture 1").fetchSemanticsNodes().isNotEmpty()
            }
            fun viewMenu() {
                compose
                    .onNodeWithContentDescription(context.getString(R.string.library_view_options))
                    .performClick()
            }
            viewMenu()
            compose.onNodeWithText(context.getString(R.string.library_group_series)).performClick()
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("Grouped fixture").fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue(queries.any { it["collapseSeries"]?.jsonPrimitive?.booleanOrNull == true })
            compose.onNodeWithText("Grouped fixture").performClick()
            compose.waitUntil(10000) {
                compose
                    .onAllNodesWithText("Series volume fixture")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            compose.onNodeWithContentDescription(context.getString(R.string.back)).performClick()
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("Grouped fixture").fetchSemanticsNodes().isNotEmpty()
            }
            viewMenu()
            compose.onNodeWithText(context.getString(R.string.library_group_series)).performClick()
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("Title fixture 1").fetchSemanticsNodes().isNotEmpty()
            }
            viewMenu()
            compose.onNodeWithText(context.getString(R.string.list_view)).performClick()
            compose.waitUntil(10000) {
                kotlinx.coroutines.runBlocking {
                    com.bookorbit.feature.library.filters
                        .FilterPrefsStore(context, Json)
                        .load(94781)
                        .display
                        .mode == com.bookorbit.feature.library.filters.LibraryViewMode.LIST
                }
            }
            viewMenu()
            compose.onNodeWithText(context.getString(R.string.grid_view)).performClick()
            viewMenu()
            compose.onNodeWithText(context.getString(R.string.library_columns, 2)).performClick()
            compose.waitUntil(10000) {
                kotlinx.coroutines.runBlocking {
                    com.bookorbit.feature.library.filters
                        .FilterPrefsStore(context, Json)
                        .load(94781)
                        .display
                        .columns == 2
                }
            }
            viewMenu()
            compose.onNodeWithText(context.getString(R.string.library_show_titles)).performClick()
            compose.onNodeWithTag("book-title-94801", useUnmergedTree = true).assertDoesNotExist()
            compose.onNodeWithText(context.getString(R.string.library_show_authors)).performClick()
            compose.onNodeWithTag("book-author-94801", useUnmergedTree = true).assertDoesNotExist()
            compose.onNodeWithText(context.getString(R.string.library_show_titles)).performClick()
            compose.onNodeWithText(context.getString(R.string.library_show_authors)).performClick()
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                .sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            compose.onNodeWithTag("book-title-94801", useUnmergedTree = true).assertIsDisplayed()
            compose.onNodeWithTag("book-author-94801", useUnmergedTree = true).assertIsDisplayed()
            compose.onNodeWithText("#1").assertIsDisplayed()
            compose.onNodeWithText("↑ " + context.getString(R.string.sort_title)).performClick()
            compose.onNodeWithText(context.getString(R.string.sort_added)).performClick()
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("Added fixture 1").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("↑ " + context.getString(R.string.sort_added)).performClick()
            compose.onNodeWithText(context.getString(R.string.sort_added)).performClick()
            compose.waitUntil(10000) {
                queries.any {
                    it["sort"]!!.jsonArray.first().jsonObject["dir"]!!.jsonPrimitive.content ==
                        "desc"
                }
            }
            compose.waitForIdle()
            val screenshot =
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                    .uiAutomation
                    .takeScreenshot()
            val file =
                java.io.File(
                    context.getExternalFilesDir(null),
                    "android-reference-work/library-main.png",
                )
            file.parentFile!!.mkdirs()
            file.outputStream().use {
                screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
            screenshot.recycle()
            compose.onNodeWithText("Added fixture 1").performClick()
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("Opened fixture").fetchSemanticsNodes().isNotEmpty()
            }
            val before = queries.size
            compose.onNodeWithContentDescription(context.getString(R.string.back)).performClick()
            compose.waitUntil(10000) { queries.size > before }
            compose
                .onNodeWithContentDescription(context.getString(R.string.search_books))
                .performClick()
            compose.onNodeWithText(context.getString(R.string.search_books)).assertIsDisplayed()
            assertTrue(
                queries.all { it["pagination"]!!.jsonObject["size"]!!.jsonPrimitive.int == 50 }
            )
        } finally {
            compose.runOnIdle { deps.session().signOut() }
            server.shutdown()
        }
    }
}
