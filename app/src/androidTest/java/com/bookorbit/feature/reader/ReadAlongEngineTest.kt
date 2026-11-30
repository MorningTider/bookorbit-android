package com.bookorbit.feature.reader

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.bookorbit.core.auth.*
import com.bookorbit.core.di.NetworkModule
import com.bookorbit.core.model.AuthUser
import com.bookorbit.core.network.ApiService
import com.bookorbit.core.storage.LocalRef
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class ReadAlongEngineTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun localSmilIsRecognizedAndPlaybackControlsReachTheRealWebView() {
        val context = compose.activity
        val json = NetworkModule.provideJson()
        val name = "read-along-${System.nanoTime()}"
        val server = MockWebServer().apply { start() }
        val session =
            SessionManager(SecureStorage(context, name, name, "$name-owner"), json).apply {
                setServerUrl(server.url("/").toString())
                signIn("isolated", AuthUser(1, name))
            }
        val api =
            Retrofit.Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(ApiService::class.java)
        val fonts = ReaderFontRepository(api, session, json, context)
        val file = File(context.cacheDir, "$name.epub")
        val ready = AtomicBoolean(false)
        val loaded = AtomicBoolean(false)
        val state = AtomicReference(ReaderEvent.ReadAlong(false, false, 1.0))
        val failure = AtomicReference<String?>(null)
        val controller = ReaderController()
        controller.listener = { event ->
            when (event) {
                ReaderEvent.Ready -> ready.set(true)
                is ReaderEvent.Loaded -> loaded.set(true)
                is ReaderEvent.ReadAlong -> state.set(event)
                is ReaderEvent.Error -> failure.set(event.message)
                else -> Unit
            }
        }
        try {
            writeReadAlongFixture(file)
            compose.setContent {
                ReaderWebView(
                    controller,
                    fonts,
                    Modifier.fillMaxSize(),
                    onRendererGone = { failure.set("Renderer gone") },
                )
            }
            compose.waitUntil(10000) { ready.get() }
            controller.open(
                OpenParams(LocalRef.PlainFile(file), "epub", null, null, ReaderSettings()),
                context,
            )
            compose.waitUntil(15000) { loaded.get() || failure.get() != null }
            assertNull(failure.get())
            assertTrue(state.get().available)
            compose.runOnIdle { controller.readAlong("toggle") }
            compose.waitUntil(10000) { state.get().playing || failure.get() != null }
            assertNull(failure.get())
            val highlighted = AtomicBoolean(false)
            compose.waitUntil(10000) {
                compose.runOnIdle {
                    findWebView(context.window.decorView)?.evaluateJavascript(
                        "!!document.querySelector('foliate-view')?.renderer?.getContents().some(x=>x.doc?.querySelector('.bo-readalong-active'))"
                    ) {
                        highlighted.set(it == "true")
                    }
                }
                highlighted.get()
            }
            compose.runOnIdle { controller.readAlong("pause") }
            compose.waitUntil(5000) { !state.get().playing }
            compose.runOnIdle { controller.readAlong("rate", 1.5) }
            compose.waitUntil(5000) { state.get().rate == 1.5 }
            compose.runOnIdle { controller.readAlong("stop") }
        } finally {
            file.delete()
            session.signOut()
            server.shutdown()
        }
    }

    private fun findWebView(view: android.view.View): android.webkit.WebView? {
        if (view is android.webkit.WebView) return view
        if (view is android.view.ViewGroup)
            for (index in 0 until view.childCount) findWebView(view.getChildAt(index))?.let {
                return it
            }
        return null
    }
}
