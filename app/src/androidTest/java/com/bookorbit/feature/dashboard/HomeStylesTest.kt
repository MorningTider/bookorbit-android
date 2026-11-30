package com.bookorbit.feature.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.bookorbit.R
import com.bookorbit.core.model.*
import com.bookorbit.core.settings.*
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeStylesTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun weekSummaryDisplaysActualActiveDaysAndOpensStatistics() {
        var opened = false
        val ui =
            DashboardViewModel.UiState(
                weekSeconds = 600,
                weekDays = listOf(0, 120, 300, 0, 180, 0, 0),
            )
        compose.setContent {
            MaterialTheme { HomeFigures(ui, HomeFigureStyle.WEEK, { opened = true }, {}) }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose
            .onNodeWithText(context.getString(R.string.home_active_days, 3))
            .assertExists()
            .performClick()
        compose.runOnIdle { org.junit.Assert.assertTrue(opened) }
    }

    @Test
    fun shelfControlsChangeVisibilityAndOrder() {
        val options = mutableStateOf(HomeOptions())
        compose.setContent {
            MaterialTheme {
                HomeCustomizeSheet(
                    options.value,
                    {},
                    {},
                    {},
                    {},
                    {},
                    {},
                    {},
                    onShelfVisible = { shelf, visible ->
                        options.value =
                            options.value.copy(
                                hiddenShelves =
                                    if (visible) options.value.hiddenShelves - shelf
                                    else options.value.hiddenShelves + shelf
                            )
                    },
                    onMoveShelf = { shelf, direction ->
                        val order = options.value.shelfOrder.toMutableList()
                        val from = order.indexOf(shelf)
                        order.removeAt(from)
                        order.add(from + direction, shelf)
                        options.value = options.value.copy(shelfOrder = order)
                    },
                )
            }
        }
        compose
            .onNodeWithTag("home-style-list")
            .performScrollToNode(hasTestTag("home-visible-READING"))
        compose.onNodeWithTag("home-visible-READING").performClick().assertIsOff()
        compose.onNodeWithTag("home-down-READING").performClick()
        assertEquals(
            listOf(HomeShelf.LISTENING, HomeShelf.READING, HomeShelf.RECENT),
            options.value.shelfOrder,
        )
        compose.onNodeWithTag("home-visible-READING").performClick().assertIsOn()
        assertEquals(emptySet<HomeShelf>(), options.value.hiddenShelves)
        val reading = compose.onNodeWithTag("home-drag-READING")
        val listening = compose.onNodeWithTag("home-drag-LISTENING")
        val delta =
            listening.fetchSemanticsNode().boundsInRoot.center.y -
                reading.fetchSemanticsNode().boundsInRoot.center.y
        reading.performTouchInput {
            swipe(center, Offset(center.x, center.y + delta), durationMillis = 500)
        }
        compose.runOnIdle { assertEquals(HomeShelf.entries, options.value.shelfOrder) }
    }

    @Test
    fun allStyleChoicesApplyAndRemainSelected() {
        val options = mutableStateOf(HomeOptions())
        compose.setContent {
            MaterialTheme {
                HomeCustomizeSheet(
                    options.value,
                    {},
                    {},
                    {},
                    { options.value = options.value.copy(heroStyle = it) },
                    { options.value = options.value.copy(figureStyle = it) },
                    { options.value = options.value.copy(captionStyle = it) },
                    {},
                )
            }
        }
        compose.onNodeWithTag("home-styles").performClick()
        for ((group, values) in
            listOf(
                "hero" to HomeHeroStyle.entries.map { it.name },
                "figure" to HomeFigureStyle.entries.map { it.name },
                "caption" to HomeCaptionStyle.entries.map { it.name },
            )) {
            for (name in values) {
                val tag = "home-$group-$name"
                compose.onNodeWithTag("home-style-list").performScrollToNode(hasTestTag(tag))
                compose.onNodeWithTag(tag).performClick().assertIsSelected()
            }
        }
        assertEquals(HomeHeroStyle.ORBIT, options.value.heroStyle)
        assertEquals(HomeFigureStyle.TILES, options.value.figureStyle)
        assertEquals(HomeCaptionStyle.TITLE_AUTHOR, options.value.captionStyle)
    }

    @Test
    fun eachHeroStylePreservesReadAndReadAlongFileIdentity() {
        val style = mutableStateOf(HomeHeroStyle.GLASS)
        val current =
            CurrentlyReadingBook(
                1,
                title = "Fixture",
                readFileId = 31,
                readFileFormat = "epub",
                readAlongFileId = 32,
            )
        val entry = HomeShowcaseEntry(currentReadingCard(current, null), current)
        var opened: HomeResume? = null
        compose.setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.systemBarsPadding().verticalScroll(rememberScrollState())) {
                        HomeShowcase(
                            listOf(
                                entry,
                                entry.copy(book = entry.book.copy(id = 2, title = "Second")),
                                entry.copy(book = entry.book.copy(id = 3, title = "Third")),
                            ),
                            style.value,
                            {},
                            {},
                            { opened = it },
                        )
                    }
                }
            }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        for (value in HomeHeroStyle.entries) {
            compose.runOnIdle { style.value = value }
            compose
                .onNodeWithText(context.getString(R.string.read))
                .performScrollTo()
                .performClick()
            assertEquals(HomeResume(1, 31, "epub"), opened)
            compose
                .onNodeWithText(context.getString(R.string.read_along))
                .performScrollTo()
                .performClick()
            assertEquals(HomeResume(1, 32, "epub", readAlong = true), opened)
            compose.waitForIdle()
            val screenshot =
                InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            File(context.getExternalFilesDir(null), "home-style-${value.name}.png")
                .outputStream()
                .use { screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            screenshot.recycle()
        }
    }
}
