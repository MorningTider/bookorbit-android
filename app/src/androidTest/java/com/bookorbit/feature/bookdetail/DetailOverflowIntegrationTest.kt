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
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class DetailOverflowIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun overflowOpensExistingSheetsWithoutWritingOnDismiss() = runOverflow(false)

    @Test fun metadataRefreshRequiresPermissionAndConfirmation() = runOverflow(true)

    private fun runOverflow(canEdit: Boolean) {
        val context = compose.activity
        val deps = EntryPointAccessors.fromApplication(context, AutoTestDependencies::class.java)
        val cover =
            android.graphics.Bitmap.createBitmap(300, 400, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(cover)
        canvas.drawColor(android.graphics.Color.rgb(103, 75, 44))
        canvas.drawText(
            "BookOrbit",
            28f,
            175f,
            android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = 36f
            },
        )
        val coverBytes =
            java.io
                .ByteArrayOutputStream()
                .also { cover.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                .toByteArray()
        cover.recycle()
        val edits = CopyOnWriteArrayList<String>()
        val refreshes = CopyOnWriteArrayList<String>()
        val mutations = CopyOnWriteArrayList<String>()
        val server =
            MockWebServer().apply {
                dispatcher =
                    object : Dispatcher() {
                        override fun dispatch(request: RecordedRequest): MockResponse {
                            val path = request.requestUrl!!.encodedPath.removePrefix("/api/v1")
                            if (path == "/books/94795/cover")
                                return MockResponse()
                                    .setHeader("Content-Type", "image/png")
                                    .setBody(okio.Buffer().write(coverBytes))
                            if (request.method in listOf("PATCH", "PUT", "DELETE"))
                                mutations.add(request.path.orEmpty())
                            if (path == "/books/94795/refresh-metadata") refreshes.add(path)
                            if (path == "/books/94795/metadata") {
                                edits.add(request.body.readUtf8())
                                if (edits.size == 1) return MockResponse().setResponseCode(503)
                            }
                            val body =
                                when {
                                    path == "/books/94795" ||
                                        path == "/books/94795/refresh-metadata" ||
                                        path == "/books/94795/metadata" ->
                                        """{"id":94795,"libraryId":1,"libraryName":"Fixture","status":"active","addedAt":"now","title":"Overflow fixture","language":"zh","genres":["History","Fiction","Biography"],"authors":[{"id":1,"name":"Fixture author"}],"files":[{"id":94796,"format":"epub","role":"primary","filename":"Fixture.epub"}]}"""
                                    path == "/collections" -> "[]"
                                    path.endsWith("/annotations") ||
                                        path.endsWith("/recommendations") ||
                                        path.endsWith("/author-books") ||
                                        path.endsWith("/progress") -> "[]"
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
        fun menu(label: Int) {
            compose
                .onNodeWithContentDescription(context.getString(R.string.detail_more_actions))
                .performClick()
            compose.onAllNodesWithText(context.getString(label)).onLast().performClick()
        }
        try {
            compose.runOnIdle {
                deps.session().setServerUrl(url)
                deps
                    .session()
                    .signIn(
                        "fixture",
                        AuthUser(
                            94794,
                            "overflow-fixture",
                            permissions =
                                if (canEdit) listOf("library_edit_metadata") else emptyList(),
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
                            BookDetailScreen({}, {}, {}, {}, {}, {}, { _, _ -> }, { _, _ -> }, vm)
                        }
                    }
                }
            }
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("Overflow fixture").fetchSemanticsNodes().isNotEmpty()
            }
            compose.waitForIdle()
            val screenshot =
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                    .uiAutomation
                    .takeScreenshot()
            val screenshotFile =
                java.io.File(
                    context.getExternalFilesDir(null),
                    "android-reference-work/detail-main.png",
                )
            screenshotFile.parentFile!!.mkdirs()
            screenshotFile.outputStream().use {
                screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
            screenshot.recycle()
            menu(R.string.reading_status)
            compose.onNodeWithText(context.getString(R.string.status_unread)).assertExists()
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                .sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            menu(R.string.download)
            compose.onNodeWithText(context.getString(R.string.download_select_none)).assertExists()
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                .sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            menu(R.string.lib_chip_collections)
            compose
                .onAllNodesWithText(context.getString(R.string.add_to_collection))
                .onLast()
                .assertIsDisplayed()
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                .sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            assertTrue(mutations.isEmpty())
            if (canEdit) {
                menu(R.string.detail_refresh_metadata)
                compose.onNodeWithText(context.getString(R.string.cancel)).performClick()
                assertTrue(refreshes.isEmpty())
                menu(R.string.detail_refresh_metadata)
                compose
                    .onAllNodesWithText(context.getString(R.string.detail_refresh_metadata))
                    .onLast()
                    .performClick()
                compose.waitUntil(10000) { refreshes.size == 1 }
                assertEquals(1, refreshes.size)
                menu(R.string.detail_edit_metadata)
                compose
                    .onNodeWithText(context.getString(R.string.metadata_title))
                    .performTextReplacement("Edited fixture")
                compose.onNodeWithText(context.getString(R.string.save)).performClick()
                compose.waitUntil(10000) {
                    compose
                        .onAllNodesWithText(context.getString(R.string.metadata_save_failed))
                        .fetchSemanticsNodes()
                        .isNotEmpty()
                }
                compose
                    .onNodeWithText(context.getString(R.string.metadata_title))
                    .assertTextContains("Edited fixture")
                compose.onNodeWithText(context.getString(R.string.save)).performClick()
                compose.waitUntil(10000) { edits.size == 2 }
                compose.waitUntil(10000) {
                    compose
                        .onAllNodesWithText(context.getString(R.string.metadata_title))
                        .fetchSemanticsNodes()
                        .isEmpty()
                }
                assertTrue(
                    edits.all {
                        kotlinx.serialization.json.Json.parseToJsonElement(it).toString() ==
                            "{\"title\":\"Edited fixture\"}"
                    }
                )
            } else {
                compose
                    .onNodeWithContentDescription(context.getString(R.string.detail_more_actions))
                    .performClick()
                compose
                    .onNodeWithText(context.getString(R.string.detail_refresh_metadata))
                    .assertDoesNotExist()
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                    .sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
                assertTrue(refreshes.isEmpty())
            }
        } finally {
            compose.runOnIdle { deps.session().signOut() }
            server.shutdown()
        }
    }
}
