package com.bookorbit.feature.reader

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.bookorbit.core.auth.*
import com.bookorbit.core.di.NetworkModule
import com.bookorbit.core.model.AuthUser
import com.bookorbit.core.network.ApiService
import com.bookorbit.core.storage.LocalRef
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class ReaderBackgroundEngineTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun actualReaderRendersThePrivateImageAndRemovingItRestoresPlainPaper() = runBlocking {
        val context = compose.activity
        val json = NetworkModule.provideJson()
        val name = "reader-background-${System.nanoTime()}"
        val server = MockWebServer().apply { start() }
        val session =
            SessionManager(SecureStorage(context, name, name, "$name-owner"), json).apply {
                setServerUrl(server.url("/").toString())
                signIn("fixture", AuthUser(1, name))
            }
        val api =
            Retrofit.Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(ApiService::class.java)
        val fonts = ReaderFontRepository(api, session, json, context)
        val backgrounds = ReaderBackgroundRepository(context, session)
        val image = File(context.cacheDir, "$name.png")
        val book =
            File(context.cacheDir, "$name.txt").apply {
                writeText("第一章 阅读测试\n" + "正文测试，中文排版。".repeat(300))
            }
        val bitmap =
            Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.rgb(170, 51, 34))
            }
        image.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        val id = backgrounds.importImage(Uri.fromFile(image))
        val ready = AtomicBoolean(false)
        val loaded = AtomicBoolean(false)
        val failure = AtomicReference<String?>(null)
        val controller = ReaderController()
        controller.listener = { event ->
            when (event) {
                ReaderEvent.Ready -> ready.set(true)
                is ReaderEvent.Loaded -> loaded.set(true)
                is ReaderEvent.Error -> failure.set(event.message)
                else -> Unit
            }
        }
        try {
            compose.setContent {
                ReaderWebView(
                    controller,
                    fonts,
                    Modifier.fillMaxSize(),
                    backgrounds = backgrounds,
                    onRendererGone = { failure.set("renderer") },
                )
            }
            compose.waitUntil(10000) { ready.get() }
            val settings =
                ReaderSettings(
                    fontSize = 20,
                    isDark = false,
                    backgroundImageId = id,
                    pageAnimation = false,
                )
            controller.open(
                OpenParams(LocalRef.PlainFile(book), "txt", null, null, settings),
                context,
            )
            compose.waitUntil(15000) { loaded.get() || failure.get() != null }
            assertNull(failure.get())
            val web = findWeb(context.window.decorView)!!
            fun evaluate(script: String): String {
                val result = AtomicReference("")
                val done = CountDownLatch(1)
                compose.runOnIdle {
                    web.evaluateJavascript(script) {
                        result.set(it)
                        done.countDown()
                    }
                }
                assertTrue(done.await(5, TimeUnit.SECONDS))
                return result.get()
            }
            compose.waitUntil(10000) {
                evaluate(
                    "document.querySelector('foliate-view').style.backgroundImage.includes('$id')"
                ) == "true"
            }
            Thread.sleep(700)
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val shot = instrumentation.uiAutomation.takeScreenshot()
            val color = shot.getPixel(12, shot.height / 2)
            val folder =
                File(context.getExternalFilesDir(null), "ios-parity-validation").apply { mkdirs() }
            File(folder, "reader-custom-background.png").outputStream().use {
                shot.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            shot.recycle()
            assertTrue(
                "The actual page must show the imported red image through its readable veil: $color",
                Color.red(color) - Color.green(color) > 8,
            )
            compose.runOnIdle { controller.applyStyles(settings.copy(backgroundImageId = null)) }
            compose.waitUntil(10000) {
                evaluate(
                    "document.querySelector('foliate-view').style.backgroundImage === 'none'"
                ) == "true"
            }
            Thread.sleep(300)
            val plain = instrumentation.uiAutomation.takeScreenshot()
            val paper = plain.getPixel(12, plain.height / 2)
            plain.recycle()
            assertTrue(kotlin.math.abs(Color.red(paper) - Color.green(paper)) < 4)
            assertNull(failure.get())
        } finally {
            image.delete()
            book.delete()
            File(context.filesDir, "reader-backgrounds/${fontDigest("${session.serverUrl}|1")}")
                .deleteRecursively()
            session.signOut()
            server.shutdown()
        }
    }

    private fun findWeb(view: View): WebView? {
        if (view is WebView) return view
        if (view is ViewGroup)
            for (i in 0 until view.childCount) findWeb(view.getChildAt(i))?.let {
                return it
            }
        return null
    }
}
