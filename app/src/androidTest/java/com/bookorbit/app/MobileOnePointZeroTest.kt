package com.bookorbit.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso
import com.bookorbit.R
import com.bookorbit.core.db.DownloadEntity
import com.bookorbit.core.model.*
import com.bookorbit.core.settings.ThemeMode
import com.bookorbit.feature.downloads.DownloadedFile
import com.bookorbit.feature.main.*
import com.bookorbit.feature.player.AutoTestDependencies
import dagger.hilt.android.EntryPointAccessors
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.*
import okio.Buffer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class MobileOnePointZeroTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun officialNavigationAndCorePagesRemainReachableInBothThemes() = runBlocking {
        val context = compose.activity
        val deps = EntryPointAccessors.fromApplication(context, AutoTestDependencies::class.java)
        val session = deps.session()
        val settings = deps.settings()
        val requests = CopyOnWriteArrayList<String>()
        val cover = Bitmap.createBitmap(240, 360, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(cover)
        canvas.drawColor(Color.rgb(61, 76, 105))
        canvas.drawText(
            "山海书简",
            28f,
            155f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 38f
            },
        )
        val image =
            ByteArrayOutputStream()
                .also { cover.compress(Bitmap.CompressFormat.PNG, 100, it) }
                .toByteArray()
        cover.recycle()
        val card =
            """{"id":91001,"title":"山海书简","authors":["林间"],"hasCover":true,"readingProgress":38.5,"addedAt":"2026-11-28","files":[{"id":91002,"format":"epub","role":"primary"}]}"""
        val detail =
            """{"id":91001,"libraryId":1,"libraryName":"电子书","status":"active","addedAt":"2026-11-28","title":"山海书简","subtitle":"移动端界面验收","authors":[{"id":2,"name":"林间"}],"files":[{"id":91002,"format":"epub","role":"primary"}],"description":"在山海之间，读一卷好书。","publisher":"示例出版社","publishedYear":2026,"language":"zh","tags":["已完结"]}"""
        val server =
            MockWebServer().apply {
                dispatcher =
                    object : Dispatcher() {
                        override fun dispatch(request: RecordedRequest): MockResponse {
                            val path = request.requestUrl!!.encodedPath.removePrefix("/api/v1")
                            requests.add(path)
                            val body =
                                when {
                                    path.endsWith("/cover") ->
                                        return MockResponse()
                                            .setHeader("Content-Type", "image/png")
                                            .setBody(Buffer().write(image))
                                    path == "/user-statistics/summary" ->
                                        """{"startedBooks":3,"completedBooks":2,"meanProgressPercent":68.5}"""
                                    path == "/user-statistics/daily-reading" ->
                                        """[{"day":"${java.time.LocalDate.now()}","readingSeconds":3600,"eventsCount":3}]"""
                                    path == "/user-statistics/completion-timeline" ->
                                        """[{"year":${java.time.LocalDate.now().year},"month":${java.time.LocalDate.now().monthValue},"count":2}]"""
                                    path == "/user-statistics/reading-source-distribution" ->
                                        """{"totalSeconds":3600,"slices":[{"bucket":"android","readingSeconds":3600}]}"""
                                    path == "/achievements" ->
                                        """{"totalEarned":1,"totalAvailable":1,"categories":[{"key":"reading","label":"阅读","earnedCount":1,"totalCount":1,"achievements":[{"key":"first","name":"第一本书","description":"读完一本书","earned":true}]}]}"""
                                    path == "/app-info" -> """{"version":"3.10.0"}"""
                                    path == "/dashboard/widgets/batch" ->
                                        """{"items":[{"type":"reading-streak","failed":false,"data":{"currentStreak":3,"longestStreak":7,"lastSevenDays":[true,false,true,true,false,true,true]}},{"type":"reading-goal","failed":false,"data":{"goalBooks":12,"completedBooks":2,"year":2026}},{"type":"currently-reading","failed":false,"data":{"books":[{"bookId":91001,"title":"山海书简","authors":["林间"],"progress":38.5,"hasCover":true,"fileId":91002,"fileFormat":"epub","readFileId":91002,"readFileFormat":"epub","readAlongFileId":null,"hasAudio":false}]}}]}"""
                                    path.startsWith("/dashboard/scrollers/") ->
                                        """{"books":[$card],"total":1}"""
                                    path == "/libraries" ->
                                        """[{"id":1,"name":"电子书","bookCount":1,"createdAt":"test","updatedAt":"test"}]"""
                                    path == "/libraries/1/books" || path == "/books/query" ->
                                        """{"items":[$card],"total":1,"page":0,"size":50}"""
                                    path == "/books/search" ->
                                        """[{"id":91001,"title":"山海书简","authors":["林间"],"libraryId":1,"libraryName":"电子书"}]"""
                                    path == "/books/91001" -> detail
                                    path.endsWith("/follow") ->
                                        """{"downloadEnabled":true,"candidates":[],"files":[]}"""
                                    path.endsWith("/sessions") ->
                                        """{"items":[],"total":0,"stats":{}}"""
                                    path.endsWith("/progress") ->
                                        """[{"fileId":91002,"percentage":38.5}]"""
                                    path == "/annotations" -> """{"items":[],"total":0,"page":1}"""
                                    path == "/book-sources/status" ->
                                        """{"fanqie":{"enabled":true,"configured":true}}"""
                                    path == "/book-sources/jobs" -> """{"items":[]}"""
                                    path == "/book-requests/default-destinations" -> "{}"
                                    path.endsWith("/author-books") ||
                                        path.endsWith("/recommendations") ||
                                        path.endsWith("/annotations") ||
                                        path.endsWith("/collections") -> "[]"
                                    path == "/reader/defaults" -> "{}"
                                    path == "/server-fonts" || path == "/fonts" -> "[]"
                                    path.contains("serialization") -> "[]"
                                    path == "/series" || path == "/authors" ->
                                        """{"items":[],"total":0}"""
                                    else -> return MockResponse().setResponseCode(404)
                                }
                            return MockResponse()
                                .setHeader("Content-Type", "application/json")
                                .setBody(body)
                        }
                    }
                start()
            }
        try {
            settings.setNavItems(NavConfig.serialize(NavConfig.DEFAULT))
            settings.setAppFinish(com.bookorbit.core.settings.AppFinish.BRASS)
            settings.setDynamicColor(false)
            settings.setThemeMode(ThemeMode.LIGHT)
            val testUrl = server.url("/").toString()
            compose.runOnIdle {
                session.setServerUrl(testUrl)
                session.signIn("isolated-layout", AuthUser(91001, "林间", isSuperuser = true))
            }
            compose.waitUntil(15000) {
                compose.onAllNodesWithText("山海书简").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(context.getString(R.string.home_goal_of, 12)).assertIsDisplayed()
            screenshot("home-light")
            tab(NavItem.LIBRARY)
            compose.waitUntil(10000) { requests.contains("/libraries/1/books") }
            compose.onNodeWithText(context.getString(R.string.lib_chip_books)).assertExists()
            screenshot("library-light")
            compose.onAllNodesWithText("山海书简").onFirst().performTouchInput { click() }
            compose.waitUntil(10000) { requests.contains("/books/91001") }
            compose.onAllNodesWithText("林间").onFirst().assertExists()
            screenshot("detail-light")
            tab(NavItem.DOWNLOADS)
            screenshot("downloads-light")
            tab(NavItem.SEARCH)
            screenshot("search-light")
            tab(NavItem.YOU)
            compose
                .onNodeWithText(context.getString(R.string.settings))
                .performScrollTo()
                .performClick()
            compose.onNodeWithText(context.getString(R.string.appearance)).assertExists()
            screenshot("settings-light")
            compose.onNodeWithTag("appearance-settings-entry").performScrollTo().performClick()
            compose.onNodeWithTag("appearance-finish-grid").assertExists()
            screenshot("appearance-finishes")
            Espresso.pressBack()
            for (finish in com.bookorbit.core.settings.AppFinish.entries) {
                settings.setAppFinish(finish)
                screenshot("finish-${finish.name.lowercase()}-light")
                settings.setThemeMode(ThemeMode.DARK)
                screenshot("finish-${finish.name.lowercase()}-dark")
                settings.setThemeMode(ThemeMode.LIGHT)
            }
            settings.setAppFinish(com.bookorbit.core.settings.AppFinish.BRASS)
            Espresso.pressBack()
            compose
                .onNodeWithText(context.getString(R.string.sources_navigation))
                .performScrollTo()
                .performClick()
            compose.waitUntil(10000) { requests.contains("/book-sources/status") }
            screenshot("sources-light")
            tab(NavItem.YOU)
            compose.onNodeWithText(context.getString(R.string.settings)).assertExists()
            screenshot("more-light")
            compose
                .onNodeWithText(context.getString(R.string.you_reading_stats))
                .performScrollTo()
                .performClick()
            compose.waitUntil(10000) {
                compose
                    .onAllNodesWithText(context.getString(R.string.insights_review))
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            compose.onNodeWithText(context.getString(R.string.insights_monthly)).performScrollTo()
            screenshot("activity-annual")
            compose
                .onNodeWithText(java.time.LocalDate.now().dayOfMonth.toString())
                .performScrollTo()
            screenshot("activity-calendar")
            compose
                .onNodeWithText(context.getString(R.string.insights_achievements, 1, 1))
                .performScrollTo()
                .performClick()
            compose.onNodeWithText("✓ 第一本书").assertIsDisplayed()
            screenshot("activity-achievements")
            Espresso.pressBack()
            tab(NavItem.YOU)
            settings.setThemeMode(ThemeMode.DARK)
            compose.waitForIdle()
            tab(NavItem.HOME)
            screenshot("home-dark")
            tab(NavItem.LIBRARY)
            screenshot("library-dark")
            compose.onAllNodesWithText("山海书简").onFirst().performTouchInput { click() }
            compose.onAllNodesWithText("林间").onFirst().assertExists()
            screenshot("detail-dark")
            val audioId = 91009
            val wav = File(context.cacheDir, "layout-audio.wav")
            val length = 8000 * 2 * 120
            RandomAccessFile(wav, "rw").use { out ->
                fun int(v: Int) =
                    out.write(
                        byteArrayOf(
                            v.toByte(),
                            (v shr 8).toByte(),
                            (v shr 16).toByte(),
                            (v shr 24).toByte(),
                        )
                    )
                fun short(v: Int) = out.write(byteArrayOf(v.toByte(), (v shr 8).toByte()))
                out.writeBytes("RIFF")
                int(36 + length)
                out.writeBytes("WAVEfmt ")
                int(16)
                short(1)
                short(1)
                int(8000)
                int(16000)
                short(2)
                short(16)
                out.writeBytes("data")
                int(length)
                out.write(ByteArray(length))
            }
            val ref =
                BookFileRef(91010, "wav", "primary", durationSeconds = 120.0, filename = wav.name)
            val audio = BookDetail(audioId, 1, "Test", "", "", title = "山海有声", files = listOf(ref))
            val json = Json { encodeDefaults = true }
            val dao = deps.database().downloadDao()
            try {
                dao.upsert(
                    DownloadEntity(
                        audioId,
                        "山海有声",
                        "林间",
                        "",
                        true,
                        "wav",
                        0,
                        System.currentTimeMillis(),
                        null,
                        json.encodeToString(audio),
                        json.encodeToString(
                            listOf(
                                DownloadedFile(
                                    ref.id,
                                    Uri.fromFile(wav).toString(),
                                    wav.name,
                                    "wav",
                                    120.0,
                                )
                            )
                        ),
                        "COMPLETE",
                        1f,
                    )
                )
                compose.runOnIdle { deps.playerManager().loadAndPlay(audioId) }
                compose.waitUntil(15000) {
                    compose.onAllNodesWithText("山海有声").fetchSemanticsNodes().isNotEmpty()
                }
                compose.onAllNodesWithText("山海有声").onFirst().performClick()
                compose
                    .onNodeWithContentDescription(context.getString(R.string.player_more_actions))
                    .assertExists()
                screenshot("player-dark")
                settings.setThemeMode(ThemeMode.LIGHT)
                screenshot("player-light")
                Espresso.pressBack()
            } finally {
                compose.runOnIdle { deps.playerManager().stop() }
                dao.delete(audioId)
                wav.delete()
            }
            assertTrue(
                requests.none { it.contains("/bulk-books") || it.contains("/sources/fanqie") }
            )
        } finally {
            compose.runOnIdle { session.signOut() }
            server.shutdown()
        }
    }

    private fun tab(item: NavItem) {
        compose
            .onAllNodesWithContentDescription(
                compose.activity.getString(item.labelRes()),
                useUnmergedTree = true,
            )
            .onFirst()
            .performClick()
        compose.waitForIdle()
    }

    private fun screenshot(name: String) {
        compose.waitForIdle()
        Thread.sleep(350)
        val folder =
            File(compose.activity.getExternalFilesDir(null), "mobile-1.0-validation").apply {
                mkdirs()
            }
        val image =
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                .uiAutomation
                .takeScreenshot()
        File(folder, "$name.png").outputStream().use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        image.recycle()
    }
}
