package com.bookorbit.feature.reader

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.bookorbit.core.auth.*
import com.bookorbit.core.di.NetworkModule
import com.bookorbit.core.model.*
import com.bookorbit.core.network.ApiService
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.*
import okio.Buffer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class ServerSpeechEngineTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun wav(): ByteArray {
        val samples = 1600
        return ByteBuffer.allocate(44 + samples * 2)
            .order(ByteOrder.LITTLE_ENDIAN)
            .apply {
                put("RIFF".toByteArray())
                putInt(36 + samples * 2)
                put("WAVEfmt ".toByteArray())
                putInt(16)
                putShort(1)
                putShort(1)
                putInt(8000)
                putInt(16000)
                putShort(2)
                putShort(16)
                put("data".toByteArray())
                putInt(samples * 2)
                put(ByteArray(samples * 2))
            }
            .array()
    }

    @Test
    fun actualAudioPreviewLongTextFailureAndAccountChangeCleanUp() = runBlocking {
        MockWebServer().use { server ->
            val json = NetworkModule.provideJson()
            val name = "premium-speech-${System.nanoTime()}"
            val context = compose.activity
            val session = SessionManager(SecureStorage(context, name, name, "$name-owner"), json)
            session.setServerUrl(server.url("/").toString())
            session.signIn("fixture", AuthUser(991, "reader"))
            val api =
                Retrofit.Builder()
                    .baseUrl(server.url("/api/v1/"))
                    .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                    .build()
                    .create(ApiService::class.java)
            lateinit var engine: ServerSpeechEngine
            compose.runOnIdle { engine = ServerSpeechEngine(context, api, session) }
            val voice = ServerVoice("a", "Voice A", providerId = "7")
            fun audio() =
                MockResponse().setHeader("Content-Type", "audio/wav").setBody(Buffer().write(wav()))
            try {
                server.enqueue(audio())
                val preview = CountDownLatch(1)
                compose.runOnIdle {
                    engine.play(
                        "",
                        voice,
                        1f,
                        preview = true,
                        done = { preview.countDown() },
                        failed = { fail("preview failed") },
                    )
                }
                assertTrue(preview.await(10, TimeUnit.SECONDS))
                assertEquals("/api/v1/tts/preview", server.takeRequest().path)
                repeat(3) { server.enqueue(audio()) }
                val complete = CountDownLatch(1)
                compose.runOnIdle {
                    engine.play(
                        "文".repeat(10001),
                        voice,
                        1.5f,
                        done = { complete.countDown() },
                        failed = { fail("synthesis failed") },
                    )
                }
                assertTrue(complete.await(15, TimeUnit.SECONDS))
                val text =
                    (0..2).map {
                        val request = server.takeRequest()
                        assertEquals("/api/v1/tts/synthesize", request.path)
                        json.parseToJsonElement(request.body.readUtf8()).let {
                            (it as kotlinx.serialization.json.JsonObject)["text"].toString()
                        }
                    }
                assertEquals(3, text.size)
                server.enqueue(MockResponse().setResponseCode(503))
                val failed = CountDownLatch(1)
                compose.runOnIdle {
                    engine.play(
                        "failure",
                        voice,
                        1f,
                        done = { fail("must not succeed") },
                        failed = { failed.countDown() },
                    )
                }
                assertTrue(failed.await(10, TimeUnit.SECONDS))
                server.takeRequest()
                val gate = CountDownLatch(1)
                server.dispatcher =
                    object : Dispatcher() {
                        override fun dispatch(request: RecordedRequest): MockResponse {
                            gate.await(5, TimeUnit.SECONDS)
                            return audio()
                        }
                    }
                val stale = CountDownLatch(1)
                compose.runOnIdle {
                    engine.play(
                        "private",
                        voice,
                        1f,
                        done = { stale.countDown() },
                        failed = { stale.countDown() },
                    )
                }
                server.takeRequest(5, TimeUnit.SECONDS) ?: fail("missing request")
                compose.runOnIdle { session.signIn("other", AuthUser(992, "other")) }
                gate.countDown()
                assertFalse(stale.await(1, TimeUnit.SECONDS))
            } finally {
                compose.runOnIdle {
                    engine.stop()
                    session.signOut()
                }
            }
        }
    }
}
