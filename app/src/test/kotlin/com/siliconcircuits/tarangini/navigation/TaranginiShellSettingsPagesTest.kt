/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.navigation

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import com.siliconcircuits.tarangini.feature.settings.SettingsPage
import com.siliconcircuits.tarangini.testing.NoPlaybackServiceRule
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Settings as a home and pages: a row opens a page, and Back leads from a page to the home. */
@RunWith(RobolectricTestRunner::class)
class TaranginiShellSettingsPagesTest {
    @get:Rule(order = 0)
    val registerActivity = RegisterComponentActivityRule()

    @get:Rule(order = 0)
    val noPlaybackService = NoPlaybackServiceRule()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun showShell() {
        composeRule.setContent {
            // Buttons stand in for the player and for the rows of the home, which need Hilt.
            TaranginiTheme {
                TaranginiShell(
                    player = { targets, _ -> TextButton(onClick = targets.onOpenSettings) { Text("Open Settings") } },
                    settings = { page, onOpenPage, _, _ ->
                        if (page == null) {
                            TextButton(onClick = { onOpenPage(SettingsPage.LIBRARY) }) { Text("Home row Library") }
                        } else {
                            Text("Rows of ${page.name}")
                        }
                    },
                )
            }
        }
        composeRule.onNode(hasText("Open Settings") and hasClickAction()).performClick()
    }

    @Test
    fun `a row of the home opens its page with the name of the page as title`() {
        composeRule.onNodeWithText("Home row Library").performClick()

        composeRule.onNodeWithText("Rows of LIBRARY").assertIsDisplayed()
        composeRule.onNodeWithText("Library").assertIsDisplayed()
    }

    @Test
    fun `Back from a page goes to the home, and Back from the home goes to the screen before`() {
        composeRule.onNodeWithText("Home row Library").performClick()

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Home row Library").assertIsDisplayed()

        pressBack()

        composeRule.onNodeWithText("Open Settings").assertIsDisplayed()
        assertFalse(composeRule.activity.isFinishing)
    }

    @Test
    fun `system Back on a page goes to the home`() {
        composeRule.onNodeWithText("Home row Library").performClick()

        pressBack()

        composeRule.onNodeWithText("Home row Library").assertIsDisplayed()
    }

    private fun pressBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }
}
