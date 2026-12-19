/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The seek slider of the player and of car mode. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class SeekSliderTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    private val sought = mutableListOf<Long>()

    private fun show(thick: Boolean = false) {
        composeRule.setContent {
            TaranginiTheme {
                SeekSlider(20_000, 200_000, { sought += it }, "Seek", "0:20 of 3:20", thick = thick)
            }
        }
    }

    @Test
    fun `setting the progress to the middle seeks there once`() {
        show()

        composeRule.onNodeWithContentDescription("Seek")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(100_000f) }

        assertEquals(listOf(100_000L), sought)
    }

    @Test
    fun `the slider has its name and says the place`() {
        show()

        composeRule.onNodeWithContentDescription("Seek")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "0:20 of 3:20"))
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `a touch seeks once, when the finger lifts`() {
        show()

        composeRule.onNodeWithContentDescription("Seek").performTouchInput {
            down(
                Offset(
                    width * NEAR_THE_END,
                    height / 2f,
                ),
            )
        }
        composeRule.waitForIdle()
        assertEquals(emptyList<Long>(), sought)

        composeRule.onNodeWithContentDescription("Seek").performTouchInput { up() }
        composeRule.waitForIdle()
        assertEquals(1, sought.size)
        assertTrue("sought ${sought.first()}", sought.first() > 175_000L)
    }

    @Test
    fun `the handle stays where it was let go until the player reports a new place`() {
        var position by mutableLongStateOf(20_000)
        var redraws by mutableIntStateOf(0)
        composeRule.setContent {
            TaranginiTheme {
                // The text changes on every redraw, so the slider is composed again with the same place.
                SeekSlider(position, 200_000, { sought += it }, "Seek", "redraw $redraws")
            }
        }
        composeRule.onNodeWithContentDescription("Seek")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(100_000f) }

        redraws++
        composeRule.waitForIdle()
        assertEquals(100_000f, handle(), 1f)

        position = 101_000
        composeRule.waitForIdle()
        assertEquals(101_000f, handle(), 1f)
    }

    @Test
    fun `a new place reported during a drag does not pull the handle back after the lift`() {
        var position by mutableLongStateOf(20_000)
        var redraws by mutableIntStateOf(0)
        composeRule.setContent {
            TaranginiTheme { SeekSlider(position, 200_000, { sought += it }, "Seek", "redraw $redraws") }
        }
        val slider = composeRule.onNodeWithContentDescription("Seek")
        slider.performTouchInput {
            down(Offset(width * 0.2f, height / 2f))
            moveTo(Offset(width * NEAR_THE_END, height / 2f))
        }
        // The song plays on while the finger is down.
        position = 21_000
        composeRule.waitForIdle()
        slider.performTouchInput { up() }
        redraws++
        composeRule.waitForIdle()

        assertEquals(sought.single().toFloat(), handle(), 1f)
    }

    @Test
    fun `a next song of the same length starts the handle at its own place`() {
        var song by mutableIntStateOf(1)
        var position by mutableLongStateOf(20_000)
        composeRule.setContent {
            TaranginiTheme { SeekSlider(position, 200_000, { sought += it }, "Seek", "place", song = song) }
        }
        composeRule.onNodeWithContentDescription("Seek")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(100_000f) }
        assertEquals(100_000f, handle(), 1f)

        // The next song starts at the same place the first one had before the seek.
        song = 2
        position = 20_000
        composeRule.waitForIdle()

        assertEquals(20_000f, handle(), 1f)
    }

    private fun handle(): Float = composeRule.onNodeWithContentDescription("Seek")
        .fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current

    @Test
    fun `the thick slider of car mode is at least 96 dp high`() {
        show(thick = true)

        composeRule.onNodeWithContentDescription("Seek").assertHeightIsAtLeast(96.dp)
    }
}

private const val NEAR_THE_END = 0.95f
