package com.bookorbit.feature.reader

import com.bookorbit.core.db.*
import com.bookorbit.core.di.NetworkModule
import com.bookorbit.core.model.*
import com.bookorbit.core.network.ApiService
import com.bookorbit.feature.reader.pdf.PdfBookmarkLocation
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class PdfParityContractTest {
    @Test
    fun `pdf writes coordinates without a CFI using real transport serializer`() = runBlocking {
        val server = MockWebServer().apply { start() }
        try {
            val json = NetworkModule.provideJson()
            val api =
                Retrofit.Builder()
                    .baseUrl(server.url("/api/v1/"))
                    .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                    .build()
                    .create(ApiService::class.java)
            server.enqueue(
                MockResponse()
                    .setBody(
                        """{"id":9,"bookId":2,"text":"","pdf":{"page":1,"rect":{"x":10,"y":20,"width":30,"height":5},"rects":[{"x":10,"y":20,"width":30,"height":5}]}}"""
                    )
            )
            val rect = PdfAnnotationRect(10.0, 20.0, 30.0, 5.0)
            val result =
                api.createAnnotation(
                    2,
                    CreateAnnotation(
                        null,
                        3,
                        "",
                        "#FACC15",
                        "highlight",
                        "note",
                        null,
                        PdfAnnotationPosition(1, rect, listOf(rect)),
                    ),
                )
            val request = server.takeRequest()
            assertEquals("/api/v1/books/2/annotations", request.path)
            val body = json.parseToJsonElement(request.body.readUtf8()).jsonObject
            assertFalse(body.containsKey("cfi"))
            assertEquals(3, body["bookFileId"]?.jsonPrimitive?.int)
            assertEquals(1, result.pdf?.page)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `offline PDF geometry survives overlay and editing`() {
        val rect = PdfAnnotationRect(10.0, 20.0, 30.0, 5.0)
        val position = PdfAnnotationPosition(7, rect, listOf(rect))
        val json = Json.encodeToString(PdfAnnotationPosition.serializer(), position)
        val ops =
            listOf(
                PendingAnnotationOpEntity(
                    bookId = 2,
                    annotationId = -1,
                    kind = AnnotationOp.CREATE,
                    bookFileId = 3,
                    pdfJson = json,
                ),
                PendingAnnotationOpEntity(
                    bookId = 2,
                    annotationId = -1,
                    kind = AnnotationOp.UPDATE,
                    note = "offline",
                    noteSet = true,
                ),
            )
        val note = overlayPendingOps(emptyList(), ops).single()
        assertNull(note.cfi)
        assertEquals(position, note.pdf)
        assertEquals("offline", note.note)
        assertEquals(3, note.jumpFileId)
        assertTrue(
            overlayPendingOps(
                    listOf(note),
                    listOf(
                        PendingAnnotationOpEntity(
                            bookId = 2,
                            annotationId = -1,
                            kind = AnnotationOp.DELETE,
                        )
                    ),
                )
                .isEmpty()
        )
    }

    @Test
    fun `page bookmarks cannot jump into another PDF file`() {
        val location = PdfBookmarkLocation.encode(3, 7)
        assertEquals(7, PdfBookmarkLocation.parse(location, 3))
        assertNull(PdfBookmarkLocation.parse(location, 4))
        assertNull(PdfBookmarkLocation.parse("pdf:3:page=-1", 3))
    }
}
