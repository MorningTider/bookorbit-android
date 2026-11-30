package com.bookorbit.feature.player

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.bookorbit.core.db.AudioProgressEntity
import com.bookorbit.core.db.DownloadEntity
import com.bookorbit.core.model.*
import com.bookorbit.feature.downloads.DownloadedFile
import dagger.hilt.android.EntryPointAccessors
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class SleepTimerPlaybackTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun selectedChapterPausesRealAudioAtItsFixedBoundary() = runBlocking {
        val context = compose.activity
        val deps = EntryPointAccessors.fromApplication(context, AutoTestDependencies::class.java)
        val session = deps.session()
        val dao = deps.database().downloadDao()
        val progress = deps.database().audioProgressDao()
        val paths = CopyOnWriteArrayList<String>()
        val server =
            MockWebServer().apply {
                dispatcher =
                    object : Dispatcher() {
                        override fun dispatch(request: RecordedRequest): MockResponse {
                            paths.add(request.requestUrl!!.encodedPath)
                            return MockResponse().setResponseCode(503)
                        }
                    }
                start()
            }
        val url = server.url("/").toString()
        val wave = File(context.cacheDir, "sleep-timer.wav")
        val size = 16000 * 12
        val data = ByteBuffer.allocate(44 + size).order(ByteOrder.LITTLE_ENDIAN)
        data
            .put("RIFF".toByteArray())
            .putInt(36 + size)
            .put("WAVEfmt ".toByteArray())
            .putInt(16)
            .putShort(1)
            .putShort(1)
            .putInt(8000)
            .putInt(16000)
            .putShort(2)
            .putShort(16)
            .put("data".toByteArray())
            .putInt(size)
        wave.writeBytes(data.array())
        val book =
            BookDetail(
                94901,
                1,
                "Fixture",
                "active",
                "now",
                title = "Sleep timer",
                files = listOf(BookFileRef(94903, "wav", "primary", durationSeconds = 12.0)),
                audioMetadata =
                    AudioMetadata(
                        durationSeconds = 12.0,
                        chapters =
                            listOf(
                                AudiobookChapter("One", 0),
                                AudiobookChapter("Two", 3000),
                                AudiobookChapter("Three", 6000),
                                AudiobookChapter("Four", 9000),
                            ),
                    ),
            )
        try {
            compose.runOnIdle {
                session.setServerUrl(url)
                session.signIn("fixture", AuthUser(94901, "sleep-timer"))
            }
            dao.upsert(
                DownloadEntity(
                    book.id,
                    book.title,
                    "",
                    "",
                    true,
                    "wav",
                    wave.length(),
                    0,
                    null,
                    Json.encodeToString(book),
                    Json.encodeToString(
                        listOf(
                            DownloadedFile(
                                94903,
                                Uri.fromFile(wave).toString(),
                                format = "wav",
                                durationSeconds = 12.0,
                            )
                        )
                    ),
                    "COMPLETE",
                    1f,
                )
            )
            progress.upsert(
                AudioProgressEntity(book.id, 94903, 0.0, 0.0, System.currentTimeMillis(), true)
            )
            compose.runOnIdle { deps.playerManager().loadAndPlay(book.id) }
            compose.waitUntil(15000) {
                val state = deps.playerManager().state.value
                state.isPlaying && state.positionSec < 3
            }
            compose.runOnIdle {
                deps.playerManager().setSpeed(2f, forThisBook = true)
                deps.playerManager().setSleepTimerEndAtChapter(1)
            }
            compose.waitUntil(15000) {
                val state = deps.playerManager().state.value
                !state.isPlaying && state.sleepTimerRemainingSec == null && state.positionSec >= 6.0
            }
            val stopped = deps.playerManager().state.value
            assertTrue(stopped.positionSec < 9.0)
            assertNull(stopped.sleepTimerChapterTitle)
            compose.runOnIdle {
                deps.playerManager().setSleepTimer(1)
                assertEquals(60L, deps.playerManager().state.value.sleepTimerRemainingSec)
                deps.playerManager().setSleepTimerEndAtChapter(0)
                assertEquals(60L, deps.playerManager().state.value.sleepTimerRemainingSec)
                deps.playerManager().cancelSleepTimer()
                assertNull(deps.playerManager().state.value.sleepTimerRemainingSec)
            }
        } finally {
            compose.runOnIdle { deps.playerManager().stop() }.join()
            AudioSettingsStore(context).saveBookSpeed(book.id, null)
            dao.delete(book.id)
            deps
                .database()
                .openHelper
                .writableDatabase
                .execSQL("DELETE FROM audio_progress WHERE bookId = ?", arrayOf(book.id))
            compose.runOnIdle { session.signOut() }
            wave.delete()
            server.shutdown()
        }
    }
}
