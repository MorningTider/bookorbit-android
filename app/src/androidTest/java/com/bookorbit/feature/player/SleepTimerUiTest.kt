package com.bookorbit.feature.player

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.bookorbit.R
import com.bookorbit.ui.theme.BookOrbitTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class SleepTimerUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun customMinutesValidateBeforeApplying() {
        var selected = 0
        var dismissed = 0
        compose.setContent {
            BookOrbitTheme {
                SleepTimerSheet(
                    null,
                    false,
                    emptyList(),
                    0.0,
                    0.0,
                    null,
                    { selected = it },
                    {},
                    {},
                    {},
                    { dismissed++ },
                )
            }
        }
        val context = compose.activity
        val input = context.getString(R.string.sleep_custom_minutes)
        val apply = context.getString(R.string.sleep_apply_custom)
        compose.onNodeWithTag("sleep-timer-list").performScrollToNode(hasText(input))
        compose.onNodeWithText(input).performTextInput("721")
        compose.onNodeWithTag("sleep-timer-list").performScrollToNode(hasText(apply))
        compose.onNodeWithText(apply).assertIsNotEnabled()
        compose.onNodeWithTag("sleep-timer-list").performScrollToNode(hasText(input))
        compose.onNodeWithText(input).performTextReplacement("1000")
        compose.onNodeWithTag("sleep-timer-list").performScrollToNode(hasText(apply))
        compose.onNodeWithText(apply).assertIsNotEnabled()
        compose.onNodeWithTag("sleep-timer-list").performScrollToNode(hasText(input))
        compose.onNodeWithText(input).performTextReplacement("37")
        compose.onNodeWithTag("sleep-timer-list").performScrollToNode(hasText(apply))
        compose.onNodeWithText(apply).assertIsEnabled().performClick()
        assertEquals(37, selected)
        assertEquals(1, dismissed)
    }

    @Test
    fun largeChapterListStartsAtCurrentRangeAndChoosesLaterChapter() {
        val chapters = (0 until 20000).map { ResolvedChapter("Chapter $it", it * 60.0) }
        var selected = -1
        compose.setContent {
            BookOrbitTheme {
                SleepTimerSheet(
                    null,
                    false,
                    chapters,
                    600000.0,
                    1200000.0,
                    null,
                    {},
                    {},
                    { selected = it },
                    {},
                    {},
                )
            }
        }
        compose
            .onNodeWithTag("sleep-timer-list")
            .performScrollToNode(hasTestTag("sleep-chapter-10002"))
        compose.onNodeWithTag("sleep-chapter-10002").performClick()
        assertEquals(10002, selected)
        assertTrue(
            compose.onAllNodes(hasTestTag("sleep-chapter-19999")).fetchSemanticsNodes().isEmpty()
        )
    }
}
