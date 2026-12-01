package com.bookorbit.feature.bookdetail

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.bookorbit.R
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PersonalRatingDialogTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun halfStarSelectionSavesExactFraction() {
        var saved: Double? = null
        compose.setContent {
            MaterialTheme { PersonalRatingDialog(2.0, true, false, {}, { saved = it }) }
        }
        compose
            .onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
            .performSemanticsAction(SemanticsActions.SetProgress) { it(3.5f) }
        compose
            .onNodeWithText(
                InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.save)
            )
            .performClick()
        compose.runOnIdle { assertEquals(3.5, saved) }
    }

    @Test
    fun clearingDoesNotTurnIntoZeroRating() {
        var called = false
        var saved: Double? = 2.0
        compose.setContent {
            MaterialTheme {
                PersonalRatingDialog(
                    2.0,
                    true,
                    false,
                    {},
                    {
                        saved = it
                        called = true
                    },
                )
            }
        }
        compose
            .onNodeWithText(
                InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.clear)
            )
            .performClick()
        compose.runOnIdle {
            assertTrue(called)
            assertNull(saved)
        }
    }
}
