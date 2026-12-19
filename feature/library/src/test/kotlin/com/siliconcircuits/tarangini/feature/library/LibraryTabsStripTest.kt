/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.ui.component.AppSnackbarHost
import com.siliconcircuits.tarangini.core.ui.component.LocalAppMessages
import com.siliconcircuits.tarangini.core.ui.component.rememberSnackbarMessages
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import com.siliconcircuits.tarangini.feature.library.component.AddedToQueueMessage
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The tab row of the Library has a tab for each list, and a list that adds to the queue says so. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class LibraryTabsStripTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    @Test
    fun `all nine lists are tabs and the picked one is selected`() {
        var tab by mutableStateOf(LibraryTab.SONGS)
        composeRule.setContent { TaranginiTheme { LibraryTabs(tab, onPick = { tab = it }) } }

        LibraryTab.entries.forEach { entry ->
            tab = entry
            composeRule.waitForIdle()
            val name = composeRule.activity.getString(entry.title)
            composeRule.onNode(hasText(name) and isSelected()).assertIsDisplayed()
        }
        assertEquals(9, LibraryTab.entries.size)
    }

    @Test
    fun `a tap on a tab picks it`() {
        var picked: LibraryTab? = null
        composeRule.setContent { TaranginiTheme { LibraryTabs(LibraryTab.SONGS, onPick = { picked = it }) } }

        composeRule.onNodeWithText("Folders").performClick()

        assertEquals(LibraryTab.FOLDERS, picked)
    }

    @Test
    fun `adding a list to the queue says so in the snackbar`() {
        val added = MutableSharedFlow<Int>(extraBufferCapacity = 1)
        composeRule.setContent {
            TaranginiTheme {
                val messages = rememberSnackbarMessages()
                CompositionLocalProvider(LocalAppMessages provides messages) {
                    AddedToQueueMessage(added)
                    AppSnackbarHost(messages)
                }
            }
        }

        composeRule.runOnIdle { added.tryEmit(3) }

        composeRule.onNodeWithText("3 songs added to the queue").assertExists()
    }
}
