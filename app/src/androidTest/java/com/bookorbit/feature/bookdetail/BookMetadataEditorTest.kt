package com.bookorbit.feature.bookdetail

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.bookorbit.R
import com.bookorbit.core.model.BookDetail
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class BookMetadataEditorTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun longFormScrollValidatesYearAndSendsOnlyChangedBottomFields() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var saved: JsonObject? = null
        val book =
            BookDetail(
                1,
                1,
                "Fixture",
                "active",
                "now",
                title = "Original",
                publishedYear = 2020,
                tags = listOf("Original tag"),
            )
        compose.setContent {
            MaterialTheme { BookMetadataEditor(book, false, false, {}, { saved = it }) }
        }
        compose.onNodeWithText(context.getString(R.string.save)).assertIsNotEnabled()
        val year = compose.onNodeWithText(context.getString(R.string.metadata_year))
        year.performScrollTo().performTextReplacement("999")
        compose.onNodeWithText(context.getString(R.string.save)).assertIsNotEnabled()
        year.performTextReplacement("2026")
        compose
            .onNodeWithText(context.getString(R.string.metadata_tags))
            .performScrollTo()
            .performTextReplacement("Tag one\nTag two")
        compose.onNodeWithText(context.getString(R.string.save)).performClick()
        compose.runOnIdle {
            assertEquals(setOf("publishedYear", "tags"), saved!!.keys)
            assertEquals(2026, saved!!["publishedYear"]!!.jsonPrimitive.int)
            assertEquals(
                listOf("Tag one", "Tag two"),
                saved!!["tags"]!!.jsonArray.map { it.jsonPrimitive.content },
            )
        }
    }
}
