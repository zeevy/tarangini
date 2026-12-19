/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.nowplaying

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SongChangeTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    private var song by mutableStateOf("Bhairavi" to 1)

    private fun show() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            SongChange(song, song = { it.first }, step = { it.second }, size = { 9 }) { Text(it.first) }
        }
        composeRule.mainClock.advanceTimeBy(1_000)
    }

    /** Writes the new song and runs the first part of the change. */
    private fun change(to: Pair<String, Int>) {
        composeRule.runOnUiThread {
            song = to
            Snapshot.sendApplyNotifications()
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(100)
    }

    @Test
    fun `a later step slides forward, and the wrap of the queue goes the same way as the key`() {
        assertEquals(1, slideSide(from = 2, to = 3, size = 5))
        assertEquals(-1, slideSide(from = 3, to = 2, size = 5))
        assertEquals(1, slideSide(from = 4, to = 0, size = 5))
        assertEquals(-1, slideSide(from = 0, to = 4, size = 5))
    }

    @Test
    fun `the old song leaves while the new one comes in`() {
        show()

        change("Yaman" to 2)

        composeRule.onNodeWithText("Bhairavi").assertExists()
        composeRule.onNodeWithText("Yaman").assertExists()
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.onNodeWithText("Bhairavi").assertDoesNotExist()
        composeRule.onNodeWithText("Yaman").assertIsDisplayed()
    }

    @Test
    fun `the same song with a new place is not changed`() {
        show()

        change("Bhairavi" to 5)

        composeRule.onNodeWithText("Bhairavi").assertIsDisplayed()
    }
}
