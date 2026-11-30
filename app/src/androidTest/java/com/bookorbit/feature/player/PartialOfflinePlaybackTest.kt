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

class PartialOfflinePlaybackTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun unavailableResumeFileStartsTheDownloadedTrackAtItsOwnBeginning() = runBlocking {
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
        val wave = File(context.cacheDir, "partial-offline.wav")
        val size = 16000 * 6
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
                94201,
                1,
                "Fixture",
                "active",
                "now",
                title = "Partial offline",
                files =
                    listOf(
                        BookFileRef(94202, "wav", "primary", durationSeconds = 100.0),
                        BookFileRef(94203, "wav", "supplementary", durationSeconds = 6.0),
                        BookFileRef(94204, "wav", "supplementary", durationSeconds = 100.0),
                    ),
            )
        try {
            compose.runOnIdle {
                session.setServerUrl(url)
                session.signIn("fixture", AuthUser(94201, "partial-offline"))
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
                                94203,
                                Uri.fromFile(wave).toString(),
                                format = "wav",
                                durationSeconds = 6.0,
                            )
                        )
                    ),
                    "COMPLETE",
                    1f,
                )
            )
            progress.upsert(
                AudioProgressEntity(book.id, 94202, 75.0, 36.4, System.currentTimeMillis(), true)
            )
            compose.runOnIdle { deps.playerManager().loadAndPlay(book.id) }
            compose.waitUntil(15000) {
                val state = deps.playerManager().state.value
                state.isPlaying && state.positionSec >= 99
            }
            val state = deps.playerManager().state.value
            assertEquals(book.id, state.currentBook?.id)
            assertTrue(state.partialOffline)
            assertTrue(state.positionSec < 110)
            assertFalse(paths.any { it.endsWith("/94202/serve") })
        } finally {
            compose.runOnIdle { deps.playerManager().stop() }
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
