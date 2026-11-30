package com.bookorbit.feature.main

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class OrbitNavigationBarTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun defaultTabsIncludeSearchInTheSameBar() {
        val selected = mutableStateOf(NavItem.HOME.route)
        compose.setContent {
            MaterialTheme {
                OrbitNavigationBar(NavConfig.DEFAULT, selected.value) { selected.value = it }
            }
        }
        compose.onAllNodes(hasClickAction()).assertCountEquals(5)
        compose.onNodeWithTag("orbit-search").performClick().assertIsSelected()
        compose.onNodeWithTag("orbit-tab-downloads").performClick().assertIsSelected()
    }

    @Test
    fun customTabsRetainSourceEntryAndDoNotAddHiddenSearch() {
        val selected = mutableStateOf(NavItem.HOME.route)
        compose.setContent {
            MaterialTheme {
                OrbitNavigationBar(
                    listOf(NavItem.HOME, NavItem.SOURCES, NavItem.YOU),
                    selected.value,
                ) {
                    selected.value = it
                }
            }
        }
        compose.onAllNodes(hasClickAction()).assertCountEquals(3)
        compose.onNodeWithTag("orbit-search").assertDoesNotExist()
        compose.onNodeWithTag("orbit-tab-sources").performClick().assertIsSelected()
        compose.onNodeWithTag("orbit-tab-you").performClick().assertIsSelected()
    }
}
