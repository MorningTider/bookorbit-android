package com.bookorbit.feature.reader

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.bookorbit.ui.theme.BookOrbitTheme
import dagger.hilt.android.EntryPointAccessors
import java.util.Locale
import org.junit.Rule
import org.junit.Test

class VoiceFilterTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun selectedLanguageFiltersBothServerAndDeviceVoiceChoices() {
        val player =
            EntryPointAccessors.fromApplication(
                    compose.activity.applicationContext,
                    SpeechTestEntryPoint::class.java,
                )
                .speech()
        val state =
            SpeechState(
                ready = true,
                voice = "zh-a",
                voices =
                    listOf(
                        SpeechVoice("zh-a", "普通话甲", false, "zh-CN"),
                        SpeechVoice("en-a", "English fixture", true, "en-US"),
                    ),
            )
        compose.setContent {
            BookOrbitTheme { ReaderSpeechSheet(ReaderSettings(isDark = false), player, state, {}) }
        }
        compose
            .onNodeWithText(Locale.forLanguageTag("zh").getDisplayLanguage(Locale.getDefault()))
            .performScrollTo()
            .performClick()
        compose.onNodeWithText("普通话甲").performScrollTo().performClick()
        compose.onAllNodesWithText("普通话甲", substring = true).onFirst().assertExists()
        compose.onNodeWithText("English fixture", substring = true).assertDoesNotExist()
        player.stop()
    }
}
