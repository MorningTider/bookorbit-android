package com.bookorbit.feature.bookdetail

import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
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
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PersonalRatingIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun ordinaryReaderWritesHalfStarsAndClearWithoutMetadataPermission() = verify(false)

    @Test fun serverFailureKeepsExactPendingValueThenRetries() = verify(true)

    private fun verify(failFirst: Boolean) {
        val context = compose.activity
        val deps = EntryPointAccessors.fromApplication(context, AutoTestDependencies::class.java)
        val accepted = AtomicBoolean(!failFirst)
        val rating = AtomicReference<Double?>(2.0)
        val writes = CopyOnWriteArrayList<String>()
        val legacy = CopyOnWriteArrayList<String>()
        fun book() =
            """{"id":94795,"libraryId":1,"libraryName":"Fixture","status":"active","addedAt":"now","title":"Personal rating fixture","rating":${rating.get()},"ratingExact":${rating.get()},"files":[]}"""
        val server =
            MockWebServer().apply {
                dispatcher =
                    object : Dispatcher() {
                        override fun dispatch(request: RecordedRequest): MockResponse {
                            val path = request.requestUrl!!.encodedPath.removePrefix("/api/v1")
                            if (request.method == "PATCH" && path != "/books/94795/personal-rating")
                                legacy.add(path)
                            val body =
                                when (path) {
                                    "/app-info" ->
                                        """{"version":"3.11.0","features":["personal-book-rating","half-star-ratings"]}"""
                                    "/books/94795" -> book()
                                    "/books/94795/personal-rating" -> {
                                        val body = request.body.readUtf8()
                                        writes.add(body)
                                        if (!accepted.get())
                                            return MockResponse().setResponseCode(503)
                                        rating.set(
                                            Json.parseToJsonElement(body)
                                                .jsonObject["rating"]!!
                                                .jsonPrimitive
                                                .doubleOrNull
                                        )
                                        book()
                                    }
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
                deps.session().signIn("fixture", AuthUser(94794, "personal-fixture"))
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
            compose.waitUntil(10000) { vm.ui.value.personalRatings && vm.ui.value.book != null }
            assertFalse(vm.canEditMetadata)
            compose
                .onNodeWithText(context.getString(R.string.detail_tap_to_rate))
                .performScrollTo()
                .performClick()
            compose
                .onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
                .performSemanticsAction(SemanticsActions.SetProgress) { it(3.5f) }
            compose.onNodeWithText(context.getString(R.string.save)).performClick()
            compose.waitUntil(10000) {
                !vm.ui.value.ratingUpdating && vm.ui.value.book?.ratingExact == 3.5
            }
            assertTrue(writes.isNotEmpty())
            assertTrue(
                writes.all {
                    Json.parseToJsonElement(it).jsonObject["rating"]!!.jsonPrimitive.double == 3.5
                }
            )
            if (failFirst) {
                accepted.set(true)
                runBlocking { assertFalse(deps.personalRatings().flushPending()) }
                compose.runOnIdle { vm.load() }
                compose.waitUntil(10000) { !vm.ui.value.loading }
            }
            compose
                .onNodeWithText(context.getString(R.string.detail_tap_to_rate))
                .performScrollTo()
                .performClick()
            compose.onNodeWithText(context.getString(R.string.clear)).performClick()
            compose.waitUntil(10000) {
                !vm.ui.value.ratingUpdating && vm.ui.value.book?.ratingExact == null
            }
            assertEquals(JsonNull, Json.parseToJsonElement(writes.last()).jsonObject["rating"])
            assertTrue(legacy.isEmpty())
        } finally {
            compose.runOnIdle { deps.session().signOut() }
            server.shutdown()
        }
    }
}
