package com.bookorbit.feature.reader

import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.bookorbit.core.storage.LocalRef
import com.bookorbit.feature.reader.pdf.*
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PdfAnnotationInteractionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun drawingKeepsOriginalPdfCoordinatesThroughRotation() = runBlocking {
        val context = compose.activity
        val file = File(context.cacheDir, "pdf-annotation-${System.nanoTime()}.pdf")
        val document = PdfDocument()
        try {
            val page = document.startPage(PdfDocument.PageInfo.Builder(600, 800, 1).create())
            page.canvas.drawColor(Color.WHITE)
            page.canvas.drawText(
                "PDF annotation verification",
                40f,
                80f,
                Paint().apply { textSize = 24f },
            )
            document.finishPage(page)
            file.outputStream().use(document::writeTo)
        } finally {
            document.close()
        }
        val core = PdfRenderCore.open(context, LocalRef.PlainFile(file))
        val rotation = mutableIntStateOf(0)
        val selected = AtomicReference<RectF?>(null)
        try {
            compose.setContent {
                PdfPageView(
                    core,
                    0,
                    300,
                    800,
                    PdfReaderSettings(rotation = rotation.intValue),
                    emptyList(),
                    null,
                    onLink = {},
                    onLongPress = {},
                    onToggleZoom = {},
                    modifier = Modifier.testTag("pdf-page"),
                    annotationMode = true,
                    onAnnotate = { _, rect -> selected.set(rect) },
                )
            }
            compose.waitUntil(5000) {
                compose.onNodeWithTag("pdf-page").fetchSemanticsNode().boundsInRoot.height in
                    399f..401f
            }
            compose.onNodeWithTag("pdf-page").performTouchInput {
                swipe(percentOffset(.2f, .25f), percentOffset(.6f, .5f), 500)
            }
            compose.waitUntil(5000) { selected.get() != null }
            val first = selected.get()!!
            assertEquals(120f, first.left, 4f)
            assertEquals(200f, first.top, 4f)
            assertEquals(240f, first.width(), 4f)
            assertEquals(200f, first.height(), 4f)
            selected.set(null)
            compose.runOnIdle { rotation.intValue = 90 }
            compose.waitForIdle()
            compose.onNodeWithTag("pdf-page").performTouchInput {
                swipe(percentOffset(.2f, .25f), percentOffset(.6f, .5f), 500)
            }
            compose.waitUntil(5000) { selected.get() != null }
            val rotated = selected.get()!!
            assertEquals(150f, rotated.left, 4f)
            assertEquals(320f, rotated.top, 4f)
            assertEquals(150f, rotated.width(), 4f)
            assertEquals(320f, rotated.height(), 4f)
        } finally {
            core.close()
            file.delete()
        }
    }
}
