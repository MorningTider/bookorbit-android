package com.bookorbit.feature.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.bookorbit.R
import com.bookorbit.core.model.*
import com.bookorbit.core.settings.*
import com.bookorbit.feature.stats.*
import com.bookorbit.ui.theme.BookOrbitTheme
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PremiumExperienceTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun selectedFinishPersistsAcrossStoreReads() = runBlocking {
        val store = AppSettingsStore(compose.activity)
        val original = store.appFinish.first()
        try {
            AppFinish.entries.forEach { finish ->
                store.setAppFinish(finish)
                assertEquals(finish, store.appFinish.first())
            }
        } finally {
            store.setAppFinish(original)
        }
    }

    @Test
    fun iconSwitchKeepsExactlyOneResolvableLauncherAndMainActivityEnabled() {
        val context = compose.activity
        val icons = LauncherIcons(context)
        val original = icons.current()
        try {
            AppIcon.entries.forEach { icon ->
                compose.runOnIdle { icons.select(icon) }
                assertEquals(icon, icons.current())
                val query =
                    android.content
                        .Intent(android.content.Intent.ACTION_MAIN)
                        .addCategory(android.content.Intent.CATEGORY_LAUNCHER)
                        .setPackage(context.packageName)
                val activities = context.packageManager.queryIntentActivities(query, 0)
                assertEquals(1, activities.size)
                assertEquals(
                    "com.bookorbit.app.MainActivity",
                    activities.single().activityInfo.targetActivity,
                )
                assertNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName))
            }
        } finally {
            compose.runOnIdle { icons.select(original) }
        }
    }

    @Test
    fun readingCalendarAndServerAchievementsAreInteractive() {
        val today = LocalDate.now()
        val achievement = AchievementEntry("first", "第一本书", "读完一本书", true)
        val ui =
            StatsViewModel.UiState(
                loading = false,
                history = mapOf(today to 3600L),
                historyAvailable = true,
                completions = listOf(ReadingCompletionMonth(today.year, today.monthValue, 2)),
                achievements =
                    AchievementCatalogue(
                        listOf(AchievementCategory("reading", "阅读", 1, 1, listOf(achievement))),
                        1,
                        1,
                    ),
            )
        compose.setContent {
            BookOrbitTheme {
                androidx.compose.foundation.layout.Column(
                    androidx.compose.ui.Modifier.then(androidx.compose.ui.Modifier)
                        .verticalScrollForTest()
                ) {
                    InsightsPanel(ui)
                }
            }
        }
        screenshot("activity-review")
        compose
            .onNodeWithText(compose.activity.getString(R.string.insights_achievements, 1, 1))
            .performScrollTo()
            .performClick()
        compose.onNodeWithText("✓ 第一本书").assertIsDisplayed()
        screenshot("activity-achievements")
        compose.onNodeWithText(compose.activity.getString(R.string.close)).performClick()
        compose
            .onNodeWithText(compose.activity.getString(R.string.insights_calendar))
            .performScrollTo()
            .assertIsDisplayed()
        screenshot("activity-calendar")
    }

    private fun screenshot(name: String) {
        compose.waitForIdle()
        Thread.sleep(500)
        val bitmap =
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                .uiAutomation
                .takeScreenshot()
        val folder =
            java.io
                .File(compose.activity.getExternalFilesDir(null), "premium-1.1-validation")
                .apply { mkdirs() }
        java.io.File(folder, "$name.png").outputStream().use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }
}

@androidx.compose.runtime.Composable
private fun androidx.compose.ui.Modifier.verticalScrollForTest(): androidx.compose.ui.Modifier =
    this.then(
        androidx.compose.ui.Modifier.verticalScroll(
            androidx.compose.foundation.rememberScrollState()
        )
    )
