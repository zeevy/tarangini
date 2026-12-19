/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.playlist

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.up
import com.github.takahirom.roborazzi.captureRoboImage
import com.siliconcircuits.tarangini.core.domain.model.PlaylistSong
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.testing.savedPicture
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import com.siliconcircuits.tarangini.feature.library.checkAccessibility
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class PlaylistEditContentTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    private val done = mutableListOf<String>()
    private val rows = listOf("Bhairavi", "Yaman", "Todi").mapIndexed { at, title ->
        PlaylistSong(at + 7L, testSong(at + 1L, title, artist = "Ravi Shankar"))
    }
    private val actions = PlaylistEditActions(
        onTick = { done += "tick $it" },
        onMove = { from, to -> done += "move $from to $to" },
        onRemove = { done += "remove" },
        onSave = { done += "save" },
    )
    private val unchanged = PlaylistEditState(rows, original = rows.map { it.itemId }, isLoading = false)
    private val changed = unchanged.copy(ticked = setOf(8L), original = listOf(9L, 8L, 7L))

    private fun show(state: PlaylistEditState) = composeRule.setContent { Screen(state) }

    @Composable
    private fun Screen(state: PlaylistEditState) {
        TaranginiTheme { PlaylistEditContent(state, actions, onBack = { done += "back" }) }
    }

    private fun back() = composeRule.onNodeWithContentDescription("Back").performClick()

    private fun actionsOf(title: String) =
        composeRule.onNodeWithText(title).fetchSemanticsNode().config[SemanticsActions.CustomActions]

    @Test
    fun `a tap ticks a song, and Remove and Save wait for something to do`() {
        show(unchanged)

        composeRule.onNodeWithText("Yaman").assertIsOff().performClick()
        composeRule.onNodeWithText("Remove").assertIsNotEnabled()
        composeRule.onNodeWithText("Save").assertIsNotEnabled()

        assertEquals(listOf("tick 8"), done)
    }

    @Test
    fun `with a ticked song and a change, Remove and Save act`() {
        show(changed)

        composeRule.onNodeWithText("Yaman").assertIsOn()
        composeRule.onNodeWithText("1 selected").assertExists()
        composeRule.onNodeWithText("Remove").assertIsEnabled().performClick()
        composeRule.onNodeWithText("Save").assertIsEnabled().performClick()

        assertEquals(listOf("remove", "save"), done)
    }

    @Test
    fun `back with no change leaves at once`() {
        show(unchanged)

        back()

        assertEquals(listOf("back"), done)
    }

    @Test
    fun `back with changes asks first, and only Discard leaves`() {
        show(changed)

        back()
        composeRule.onNodeWithText("Discard changes?").assertExists()
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.onNodeWithText("Discard changes?").assertDoesNotExist()
        assertEquals(emptyList<String>(), done)

        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.onNodeWithText("Discard").performClick()

        assertEquals(listOf("back"), done)
    }

    @Test
    fun `TalkBack can move a row up and down`() {
        show(unchanged)

        assertEquals(listOf("Move down"), actionsOf("Bhairavi").map { it.label })
        val middle = actionsOf("Yaman")
        assertEquals(listOf("Move up", "Move down"), middle.map { it.label })
        composeRule.runOnUiThread {
            middle[0].action()
            middle[1].action()
        }

        assertEquals(listOf("move 1 to 0", "move 1 to 2"), done)
    }

    @Test
    fun `a song is held and dragged to another place`() {
        var state by mutableStateOf(unchanged)
        composeRule.setContent {
            TaranginiTheme {
                val move = { from: Int, to: Int ->
                    state = state.copy(rows = state.rows.toMutableList().apply { add(to, removeAt(from)) })
                }
                PlaylistEditContent(state, PlaylistEditActions(onMove = move), onBack = {})
            }
        }
        val rowHeight = composeRule.onNodeWithText("Bhairavi").fetchSemanticsNode().size.height

        composeRule.onNodeWithText("Bhairavi").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            moveBy(Offset(0f, rowHeight * 0.4f))
            moveBy(Offset(0f, rowHeight * 0.4f))
            up()
        }
        composeRule.waitForIdle()

        assertEquals(listOf("Yaman", "Bhairavi", "Todi"), state.rows.map { it.song.title })
    }

    @Test
    fun `the screen passes the accessibility checks`() {
        show(changed)

        composeRule.checkAccessibility()
    }

    @Test
    fun `the edit screen in the light look`() = capture("playlist_edit_day")

    @Test
    @Config(qualifiers = "+night")
    fun `the edit screen in the dark look`() = capture("playlist_edit_night")

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun `the edit screen with the largest font`() {
        RuntimeEnvironment.setFontScale(2f)
        capture("playlist_edit_largest_font")
    }

    private fun capture(name: String) {
        captureRoboImage(savedPicture(name).path) { Screen(changed) }
    }
}
