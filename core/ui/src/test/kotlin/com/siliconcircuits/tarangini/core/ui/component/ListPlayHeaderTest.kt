/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The play keys of a list screen, which every list screen shares. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class ListPlayHeaderTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    private val done = mutableListOf<String>()

    @Test
    fun `the keys play, shuffle and open the menu, and the title and facts show`() {
        composeRule.setContent {
            TaranginiTheme {
                ListPlayHeader(
                    title = "Ravi Shankar",
                    subtitle = "4 SONGS",
                    onPlay = { done += "play" },
                    onShuffle = { done += "shuffle" },
                    menu = listOf(ListMenuItem("Add to queue", { done += "queue" })),
                )
            }
        }

        composeRule.onNodeWithText("Ravi Shankar").assertIsDisplayed()
        composeRule.onNodeWithText("4 SONGS").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Play").performClick()
        composeRule.onNodeWithContentDescription("Shuffle").performClick()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Add to queue").performClick()

        assertEquals(listOf("play", "shuffle", "queue"), done)
    }

    @Test
    fun `with no menu the menu key is left out`() {
        composeRule.setContent { TaranginiTheme { ListPlayHeader("Folder", "1 SONG", {}, {}) } }

        composeRule.onNodeWithContentDescription("More options").assertDoesNotExist()
    }
}
