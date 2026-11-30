package com.bookorbit.feature.dashboard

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

class HomeLibrariesIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun savePreservesConfigAndRefreshesHomeWhileCancelDoesNotWrite() {
        val context = compose.activity
        val deps = EntryPointAccessors.fromApplication(context, AutoTestDependencies::class.java)
        val writes = CopyOnWriteArrayList<String>()
        fun user() =
            """{"id":94790,"username":"home-fixture","settings":{"dashboardConfig":{"readingGoal":12,"futureField":"keep","libraryIds":[${if(writes.isEmpty()) "1" else "2"}]}}}"""
        val server =
            MockWebServer().apply {
                dispatcher =
                    object : Dispatcher() {
                        override fun dispatch(request: RecordedRequest): MockResponse {
                            val path = request.requestUrl!!.encodedPath.removePrefix("/api/v1")
                            val body =
                                when {
                                    path == "/auth/me" -> user()
                                    path == "/users/me/settings" -> {
                                        writes.add(request.body.readUtf8())
                                        user()
                                    }
                                    path == "/libraries" ->
                                        """[{"id":1,"name":"Library One","createdAt":"now","updatedAt":"now"},{"id":2,"name":"Library Two","createdAt":"now","updatedAt":"now"}]"""
                                    path == "/dashboard/scrollers/recently-added" ->
                                        """[{"id":1,"title":"${if(writes.isEmpty()) "Initial book" else "Scoped book"}","addedAt":"now"}]"""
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
        fun open() {
            compose
                .onNodeWithContentDescription(context.getString(R.string.home_customize))
                .performClick()
            compose.onNodeWithText(context.getString(R.string.home_libraries)).performClick()
            compose.waitUntil(10000) {
                compose.onAllNodesWithText("Library Two").fetchSemanticsNodes().isNotEmpty()
            }
        }
        try {
            compose.runOnIdle {
                deps.session().setServerUrl(url)
                deps.session().signIn("fixture", AuthUser(94790, "home-fixture"))
            }
            compose.waitUntil(10000) {
                compose
                    .onAllNodesWithContentDescription(context.getString(R.string.home_customize))
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            open()
            compose.onNodeWithText("Library One").assertIsOn().performClick().assertIsOff()
            compose.onNodeWithText("Library Two").performClick().assertIsOn()
            compose.onNodeWithText(context.getString(R.string.cancel)).performClick()
            assertTrue(writes.isEmpty())
            open()
            compose.onNodeWithText("Library One").performClick()
            compose.onNodeWithText("Library Two").performClick()
            compose.onNodeWithText(context.getString(R.string.save)).performClick()
            compose.waitUntil(10000) { writes.size == 1 }
            val config =
                Json.parseToJsonElement(writes.single())
                    .jsonObject["settings"]!!
                    .jsonObject["dashboardConfig"]!!
                    .jsonObject
            assertEquals("[2]", config["libraryIds"].toString())
            assertEquals(12, config["readingGoal"]!!.jsonPrimitive.int)
            assertEquals("keep", config["futureField"]!!.jsonPrimitive.content)
            compose.waitUntil(10000) {
                compose
                    .onAllNodes(hasText("Scoped book") or hasContentDescription("Scoped book"))
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
        } finally {
            compose.runOnIdle { deps.session().signOut() }
            server.shutdown()
        }
    }
}
