package com.bookorbit.feature.bookdetail

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.bookorbit.R
import com.bookorbit.core.model.BookDetail
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class DetailSummaryTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun summaryKeepsUnknownDataAndPermissionGatedRating() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var allowed by mutableStateOf(false)
        var rated: Int? = null
        val book =
            BookDetail(
                7,
                1,
                "Fixture",
                "active",
                "now",
                language = "zh",
                genres = listOf("History", "Biography", "Fiction"),
            )
        compose.setContent {
            MaterialTheme { DetailSummary(book, allowed, false, onRating = { rated = it }) }
        }
        compose.onNodeWithText("ZH").assertIsDisplayed()
        compose.onNodeWithText("History").assertIsDisplayed()
        compose
            .onNodeWithText(context.getString(R.string.detail_more_genres, 2))
            .assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.detail_tap_to_rate)).assertDoesNotExist()
        compose.runOnIdle { allowed = true }
        compose.onNodeWithText(context.getString(R.string.detail_tap_to_rate)).performClick()
        compose
            .onAllNodesWithContentDescription(context.getString(R.string.stars, 4))
            .onLast()
            .performClick()
        compose.runOnIdle { assertEquals(4, rated) }
        compose.onNodeWithText(context.getString(R.string.close)).assertDoesNotExist()
    }
}
