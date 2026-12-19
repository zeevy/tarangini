/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.carmode

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.siliconcircuits.tarangini.core.domain.model.RepeatMode
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import com.siliconcircuits.tarangini.feature.player.checkAccessibility
import com.siliconcircuits.tarangini.feature.player.nowplaying.NowPlayingActions
import com.siliconcircuits.tarangini.feature.player.nowplaying.NowPlayingUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Car mode: the keys reach the player, Back and Exit leave, and the window stays on while it shows. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class CarModeContentTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    private val done = mutableListOf<String>()
    private val actions = NowPlayingActions(
        onTogglePlay = { done += "toggle" },
        onNext = { done += "next" },
        onPrevious = { done += "previous" },
        onSeek = { done += "seek $it" },
        onToggleShuffle = { done += "shuffle" },
        onCycleRepeat = { done += "repeat" },
        onToggleFavourite = { done += "favourite" },
    )
    private val song = NowPlayingUiState(
        title = "Bhairavi",
        artist = "Ravi Shankar",
        album = "Morning Ragas",
        artworkUri = null,
        showPause = true,
        isBuffering = false,
        positionMs = 65_000,
        durationMs = 185_000,
        shuffle = false,
        repeat = RepeatMode.OFF,
        isFavourite = true,
    )

    private fun show(state: NowPlayingUiState? = song) {
        composeRule.setContent {
            TaranginiTheme { CarModeContent(state, actions, onClose = { done += "close" }) }
        }
    }

    @Test
    fun `the song shows with its times`() {
        show()

        composeRule.onNodeWithText("Bhairavi").assertIsDisplayed()
        composeRule.onNodeWithText("Ravi Shankar").assertIsDisplayed()
        composeRule.onNodeWithText("Morning Ragas").assertIsDisplayed()
        composeRule.onNodeWithText("1:05").assertIsDisplayed()
        composeRule.onNodeWithText("3:05").assertIsDisplayed()
    }

    @Test
    fun `the big keys, Like and Shuffle reach the player`() {
        show()

        composeRule.onNodeWithContentDescription("Previous track").performClick()
        composeRule.onNodeWithContentDescription("Pause").performClick()
        composeRule.onNodeWithContentDescription("Next").performClick()
        composeRule.onNodeWithText("Liked").performClick()
        composeRule.onNodeWithText("Shuffle").performClick()

        assertEquals(listOf("previous", "toggle", "next", "favourite", "shuffle"), done)
    }

    @Test
    fun `every button is at least 96 dp each way`() {
        show()

        val keys = listOf("Previous track", "Pause", "Next", "Exit car mode").map {
            it to composeRule.onNodeWithContentDescription(it).fetchSemanticsNode().size
        }
        val options = listOf("Shuffle", "Like").map {
            it to composeRule.onNodeWithText(it, substring = true).fetchSemanticsNode().size
        }
        (keys + options).forEach { (name, size) ->
            val dp = minOf(size.width, size.height) / composeRule.density.density
            assertTrue("$name is $dp dp", dp >= 96f)
        }
    }

    @Test
    fun `a song that is not in the library has no Like button`() {
        show(song.copy(isFavourite = null))

        composeRule.onNodeWithText("Like").assertDoesNotExist()
        composeRule.onNodeWithText("Liked").assertDoesNotExist()
        composeRule.onNodeWithText("Shuffle").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun `at the largest font Liked and Shuffle show and the buttons stay 96 dp`() {
        RuntimeEnvironment.setFontScale(2f)
        show()

        composeRule.onNodeWithText("Liked").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Shuffle").performScrollTo().assertIsDisplayed()
        listOf("Previous track", "Pause", "Next", "Exit car mode").forEach {
            val size = composeRule.onNodeWithContentDescription(it).fetchSemanticsNode().size
            val dp = minOf(size.width, size.height) / composeRule.density.density
            assertTrue("$it is $dp dp", dp >= 96f)
        }
        listOf("Liked", "Shuffle").forEach {
            val size = composeRule.onNodeWithText(it, substring = true).fetchSemanticsNode().size
            assertTrue("$it is too low", size.height / composeRule.density.density >= 24f)
        }
    }

    @Test
    fun `the Exit button leaves`() {
        show()

        composeRule.onNodeWithContentDescription("Exit car mode").performClick()

        assertEquals(listOf("close"), done)
    }

    @Test
    fun `Back leaves`() {
        show()

        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

        assertEquals(listOf("close"), done)
    }

    @Test
    fun `nothing playing shows a title and still has the keys`() {
        show(null)

        composeRule.onNodeWithText("Nothing playing").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Play").assertIsDisplayed()
    }

    @Test
    fun `the screen stays on while car mode shows and may sleep when it leaves`() {
        var shown by mutableStateOf(true)
        composeRule.setContent {
            TaranginiTheme { if (shown) CarModeContent(song, actions, onClose = {}) }
        }
        val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        var kept = false
        composeRule.activityRule.scenario.onActivity { kept = it.window.attributes.flags and flag != 0 }
        assertTrue(kept)

        shown = false
        composeRule.waitForIdle()
        composeRule.activityRule.scenario.onActivity { kept = it.window.attributes.flags and flag != 0 }
        assertFalse(kept)
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-xhdpi")
    fun `on its side the song and the keys are side by side`() {
        show()

        val song = composeRule.onNodeWithText("Bhairavi").fetchSemanticsNode().boundsInRoot
        val play = composeRule.onNodeWithContentDescription("Pause").fetchSemanticsNode().boundsInRoot
        assertTrue(play.left >= song.right)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `car mode passes the accessibility checks`() {
        show()

        composeRule.checkAccessibility()
    }

    @Test
    @Config(qualifiers = "+night")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `car mode passes the accessibility checks in the dark look`() {
        show()

        composeRule.checkAccessibility()
    }
}
