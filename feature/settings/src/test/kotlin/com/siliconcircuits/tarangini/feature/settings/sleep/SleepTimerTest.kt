/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings.sleep

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.siliconcircuits.tarangini.core.domain.model.SleepState
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.testing.playback.FakeSleepTimer
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class SleepTimerTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    private val timer = FakeSleepTimer()
    private val picked = mutableListOf<SleepChoice>()

    private fun show(state: SleepState = SleepState.Off) = composeRule.setContent {
        TaranginiTheme { SleepTimerCard(state) { picked += it } }
    }

    @Test
    fun `the row says what the timer does and a tap opens the sheet with every choice`() {
        show(SleepState.Timed(30 * MS_PER_MINUTE))

        composeRule.onNodeWithText("30 minutes").assertExists()
        composeRule.onNodeWithText("Sleep timer").performClick()

        composeRule.onNodeWithText("Music stops when the timer ends.").assertExists()
        listOf("Off", "15 minutes", "30 minutes", "45 minutes", "60 minutes", "End of current song").forEach {
            composeRule.onAllNodesWithText(it).assertCountEquals(if (it == "30 minutes") 2 else 1)
        }
    }

    @Test
    fun `a pick is passed on and the sheet closes`() {
        show()

        composeRule.onNodeWithText("Sleep timer").performClick()
        composeRule.onNodeWithText("45 minutes").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf<SleepChoice>(SleepChoice.After(45)), picked)
        composeRule.onNodeWithText("Music stops when the timer ends.").assertDoesNotExist()
    }

    @Test
    fun `the end of the song and off are passed on`() {
        show(SleepState.EndOfTrack)

        composeRule.onNodeWithText("End of current song").assertExists()
        composeRule.onNodeWithText("Sleep timer").performClick()
        composeRule.onNode(hasText("End of current song") and isSelected()).assertExists()
        composeRule.onNodeWithText("Off").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf<SleepChoice>(SleepChoice.Off), picked)
    }

    @Test
    fun `a time that is no choice shows none as on and says the time left`() {
        show(SleepState.Timed(7 * MS_PER_MINUTE))

        composeRule.onNodeWithText("Stops in 7 min").assertExists()
        composeRule.onNodeWithText("Sleep timer").performClick()
        assertEquals(0, composeRule.onAllNodes(isSelected()).fetchSemanticsNodes().size)
    }

    @Test
    fun `with the largest font a pick is passed on`() {
        RuntimeEnvironment.setFontScale(2f)
        show()

        composeRule.onNodeWithText("Sleep timer").performClick()
        composeRule.onNodeWithText("45 minutes").performScrollTo().performClick()

        assertEquals(listOf<SleepChoice>(SleepChoice.After(45)), picked)
    }

    @Test
    fun `the choices set the timer of the player`() {
        val viewModel = SleepTimerViewModel(timer)

        viewModel.choose(SleepChoice.After(45))
        assertEquals(SleepState.Timed(45 * MS_PER_MINUTE), viewModel.state.value)
        viewModel.choose(SleepChoice.EndOfSong)
        assertEquals(SleepState.EndOfTrack, viewModel.state.value)
        viewModel.choose(SleepChoice.Off)
        assertEquals(SleepState.Off, viewModel.state.value)
    }

    @Test
    fun `a time left maps to the nearest choice that is not shorter`() {
        assertEquals(SleepChoice.After(15), choiceOf(SleepState.Timed(15 * MS_PER_MINUTE)))
        assertEquals(SleepChoice.After(15), choiceOf(SleepState.Timed(14 * MS_PER_MINUTE + 1)))
        assertNull(choiceOf(SleepState.Timed(16 * MS_PER_MINUTE)))
        assertEquals(SleepChoice.Off, choiceOf(SleepState.Off))
    }
}

private const val MS_PER_MINUTE = 60_000L
