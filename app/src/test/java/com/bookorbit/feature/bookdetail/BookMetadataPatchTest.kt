package com.bookorbit.feature.bookdetail

import com.bookorbit.core.model.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class BookMetadataPatchTest {
    private val book =
        BookDetail(
            1,
            1,
            "Fixture",
            "active",
            "now",
            title = "Original",
            publisher = "Publisher",
            genres = listOf("One", "Two"),
        )

    @Test
    fun onlyChangedFieldsAreSentAndListsUseLinesNotCommas() {
        val original = editableBookMetadata(book)
        assertTrue(metadataEditPatch(original, original).isEmpty())
        val patch =
            metadataEditPatch(
                original,
                original + ("title" to "Changed") + ("authors" to "Doe, Jane\nSecond Author"),
            )
        assertEquals(setOf("title", "authors"), patch.keys)
        assertEquals(
            listOf("Doe, Jane", "Second Author"),
            patch["authors"]!!.jsonArray.map { it.jsonPrimitive.content },
        )
    }

    @Test
    fun clearingUsesNullOrEmptyArrayAndInvalidNumbersAreRejected() {
        val original = editableBookMetadata(book)
        val patch = metadataEditPatch(original, original + ("publisher" to "") + ("genres" to ""))
        assertEquals(JsonNull, patch["publisher"])
        assertEquals(JsonArray(emptyList()), patch["genres"])
        listOf("999", "2201", "invalid").forEach { value ->
            assertTrue(
                runCatching { metadataEditPatch(original, original + ("publishedYear" to value)) }
                    .isFailure
            )
        }
        assertTrue(
            runCatching { metadataEditPatch(original, original + ("pageCount" to "-1")) }.isFailure
        )
    }
}
