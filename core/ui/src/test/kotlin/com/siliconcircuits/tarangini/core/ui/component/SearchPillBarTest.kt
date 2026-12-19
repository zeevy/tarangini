/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The search pill at the top of the Library and Favourites. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class SearchPillBarTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    private val done = mutableListOf<String>()

    @Test
    fun `the text opens search and the gear opens Settings`() {
        composeRule.setContent { TaranginiTheme { SearchPillBar({ done += "search" }, { done += "settings" }) } }

        composeRule.onNodeWithText("Search your library").performClick()
        composeRule.onNodeWithContentDescription("Settings").performClick()

        assertEquals(listOf("search", "settings"), done)
    }

    @Test
    fun `the pill has no car button`() {
        composeRule.setContent { TaranginiTheme { SearchPillBar({}, {}) } }

        composeRule.onNodeWithContentDescription("Car mode").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `at the largest font on a narrow phone the button keeps its size`() {
        composeRule.setContent { TaranginiTheme { SearchPillBar({}, {}) } }

        listOf("Settings").forEach {
            composeRule.onNodeWithContentDescription(it).assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun `the pill passes the accessibility checks in both looks`() {
        var dark by mutableStateOf(false)
        composeRule.setContent {
            TaranginiTheme(darkTheme = dark) {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)) {
                    SearchPillBar({}, {}, Modifier.padding(Spacing.screenMargin))
                }
            }
        }
        composeRule.checkAccessibility()

        dark = true
        composeRule.waitForIdle()
        composeRule.checkAccessibility()
    }
}
