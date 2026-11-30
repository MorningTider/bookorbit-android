package com.bookorbit.feature.reader

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.bookorbit.R
import com.bookorbit.app.MainActivity
import com.bookorbit.core.model.AuthUser
import com.bookorbit.core.settings.ReadingOrientation
import com.bookorbit.feature.player.AutoTestDependencies
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ReaderOrientationSettingsTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun settingsSaveDirectionWithoutRotatingOtherPages() = runBlocking {
        val context = compose.activity
        val deps = EntryPointAccessors.fromApplication(context, AutoTestDependencies::class.java)
        val settings = deps.settings()
        val original = settings.readingOrientation.first()
        val orientation = context.resources.configuration.orientation
        val server =
            MockWebServer().apply {
                dispatcher =
                    object : Dispatcher() {
                        override fun dispatch(request: RecordedRequest): MockResponse {
                            val path = request.requestUrl!!.encodedPath.removePrefix("/api/v1")
                            val body =
                                when {
                                    path == "/auth/me" ->
                                        """{"id":95010,"username":"orientation-settings"}"""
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
        val url = server.url("/").toString()
        try {
            settings.setReadingOrientation(ReadingOrientation.SYSTEM)
            compose.runOnIdle {
                deps.session().setServerUrl(url)
                deps.session().signIn("fixture", AuthUser(95010, "orientation-settings"))
            }
            val more = context.getString(R.string.tab_you)
            compose.waitUntil(10000) {
                compose.onAllNodesWithContentDescription(more).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithContentDescription(more).performClick()
            compose
                .onNodeWithText(context.getString(R.string.settings))
                .performScrollTo()
                .performClick()
            for (value in
                listOf(
                    ReadingOrientation.LANDSCAPE,
                    ReadingOrientation.PORTRAIT,
                    ReadingOrientation.SYSTEM,
                )) {
                val tag = "reading-orientation-${value.name}"
                compose.onNodeWithTag("settings-list").performScrollToNode(hasTestTag(tag))
                compose.onNodeWithTag(tag).performClick()
                withTimeout(5000) { settings.readingOrientation.first { it == value } }
                compose.waitUntil(5000) {
                    compose
                        .onAllNodes(hasTestTag(tag) and isSelected())
                        .fetchSemanticsNodes()
                        .isNotEmpty()
                }
                assertEquals(orientation, compose.activity.resources.configuration.orientation)
            }
            val screenshot =
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                    .uiAutomation
                    .takeScreenshot()
            val output =
                java.io.File(
                    context.getExternalFilesDir(null),
                    "android-reference-work/reading-orientation.png",
                )
            output.parentFile!!.mkdirs()
            output.outputStream().use {
                screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
            screenshot.recycle()
        } finally {
            settings.setReadingOrientation(original)
            compose.runOnIdle { deps.session().signOut() }
            server.shutdown()
        }
    }
}
