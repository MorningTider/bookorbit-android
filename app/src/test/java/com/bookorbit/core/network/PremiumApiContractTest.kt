package com.bookorbit.core.network

import com.bookorbit.core.di.NetworkModule
import com.bookorbit.core.model.*
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class PremiumApiContractTest {
    private val json = NetworkModule.provideJson()

    private fun api(server: MockWebServer) =
        Retrofit.Builder()
            .baseUrl(server.url("/api/v1/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(ApiService::class.java)

    private fun response(body: String) =
        MockResponse().setHeader("Content-Type", "application/json").setBody(body)

    @Test
    fun `voices synthesis and preview match validated server DTOs`() = runTest {
        MockWebServer().use { server ->
            server.enqueue(
                response(
                    """[{"id":"voice-a","name":"Voice A","providerId":"5","locale":"zh-CN"}]"""
                )
            )
            server.enqueue(MockResponse().setBody("audio"))
            server.enqueue(MockResponse().setBody("preview"))
            val api = api(server)
            assertEquals("zh-CN", api.speechVoices().single().locale)
            assertEquals("/api/v1/tts/voices", server.takeRequest().path)
            api.synthesizeSpeech(SpeechRequest("正文", "voice-a", "5", 1.5f)).use {
                assertEquals("audio", it.string())
            }
            val request = server.takeRequest()
            assertEquals("/api/v1/tts/synthesize", request.path)
            val body = json.parseToJsonElement(request.body.readUtf8()).jsonObject
            assertEquals(setOf("text", "voiceId", "providerId", "speed"), body.keys)
            assertEquals("正文", body["text"]!!.jsonPrimitive.content)
            api.previewSpeech(VoicePreviewRequest("5", "voice-a")).close()
            val preview = server.takeRequest()
            assertEquals("/api/v1/tts/preview", preview.path)
            assertEquals(
                setOf("providerId", "voiceId"),
                json.parseToJsonElement(preview.body.readUtf8()).jsonObject.keys,
            )
        }
    }

    @Test
    fun `achievement locale and bounded completion history decode actual response names`() =
        runTest {
            MockWebServer().use { server ->
                server.enqueue(
                    response(
                        """{"categories":[{"key":"reading","label":"阅读","earnedCount":1,"totalCount":1,"achievements":[{"key":"first","name":"第一本","description":"读完一本","earned":true}]}],"totalEarned":1,"totalAvailable":1}"""
                    )
                )
                server.enqueue(response("""[{"year":2026,"month":11,"count":3}]"""))
                val api = api(server)
                assertTrue(
                    api.achievements("zh-CN").categories.single().achievements.single().earned
                )
                assertEquals("zh-CN", server.takeRequest().getHeader("Accept-Language"))
                assertEquals(3, api.completionMonths(697).single().count)
                assertEquals(
                    "/api/v1/user-statistics/completion-timeline?days=697",
                    server.takeRequest().path,
                )
            }
        }
}
