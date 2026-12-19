/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.queue

import androidx.activity.ComponentActivity
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.siliconcircuits.tarangini.core.domain.model.PlaybackItem
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.ui.component.SongRowActions
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import com.siliconcircuits.tarangini.feature.player.checkAccessibility
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class UpNextTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    private val done = mutableListOf<String>()
    private val actions = QueueActions(
        onPlay = { done += "play $it" },
        onMove = { from, to -> done += "move $from to $to" },
        onRemove = { done += "remove $it" },
        onSave = { done += "save" },
        onClear = { done += "clear" },
    )
    private val items = listOf(
        PlaybackItem("a", "Morning raga", "Ravi Shankar", durationMs = 200_000),
        PlaybackItem("b", "Evening raga", "Zakir Hussain", durationMs = 185_000),
        PlaybackItem("c", "Night raga", "Hariprasad", durationMs = 190_000),
        PlaybackItem("d", "Dawn raga", null, durationMs = 180_000),
    )

    // Enough songs that the list is taller than its card and can scroll.
    private val more = (1..12).map { PlaybackItem("m$it", "Raga $it", "Ravi Shankar", durationMs = 180_000) }

    private fun show(state: QueueUiState, hidden: Int? = null, with: QueueActions = actions) {
        composeRule.setContent {
            TaranginiTheme { UpNextCard(state, with, rememberLazyListState(), hidden = hidden) }
        }
    }

    // The row that carries the semantic actions of the moves: the node over the title and the menu.
    private fun row(title: String) = composeRule.onNode(
        SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions).and(hasAnyDescendant(hasText(title))),
    )

    @Test
    fun `the header says Up next and what is left, and the list starts at the song that plays`() {
        show(QueueUiState(items, currentIndex = 1))

        composeRule.onNodeWithText("Up next").assertIsDisplayed()
        composeRule.onNodeWithText("2 songs · 6:10").assertIsDisplayed()
        composeRule.onNodeWithText("Evening raga").assertIsDisplayed()
        composeRule.onNodeWithText("Night raga").assertIsDisplayed()
        composeRule.onNodeWithText("Dawn raga").assertIsDisplayed()
    }

    @Test
    fun `played songs stay in the list above the song that plays, a scroll up away`() {
        val list = LazyListState()
        composeRule.setContent {
            TaranginiTheme { UpNextCard(QueueUiState(items + more, currentIndex = 2), actions, list) }
        }

        // The song that plays is the top row; the two before it are still in the queue list.
        composeRule.runOnIdle { assertEquals(2, list.firstVisibleItemIndex) }
        composeRule.runOnIdle { runBlocking { list.scrollToItem(0) } }
        composeRule.onNodeWithText("Morning raga").assertIsDisplayed()
        composeRule.onNodeWithText("Evening raga").performClick()

        assertEquals(listOf("play 1"), done)
    }

    @Test
    fun `a new song scrolls the list to it and takes nothing out`() {
        val list = LazyListState()
        var state by mutableStateOf(QueueUiState(items + more, currentIndex = 0))
        composeRule.setContent { TaranginiTheme { UpNextCard(state, actions, list) } }

        state = QueueUiState(items + more, currentIndex = 1)

        composeRule.runOnIdle {
            assertEquals(1, list.firstVisibleItemIndex)
            assertEquals(items.size + more.size, list.layoutInfo.totalItemsCount)
        }
    }

    @Test
    fun `a tap on a row plays it, and the tools reach the queue`() {
        show(QueueUiState(items, currentIndex = 0))

        composeRule.onNodeWithText("Night raga").performClick()
        composeRule.onNodeWithContentDescription("Save as a playlist").performClick()
        composeRule.onNodeWithContentDescription("Clear the queue").performClick()

        assertEquals(listOf("play 2", "save", "clear"), done)
    }

    @Test
    fun `TalkBack can move and remove a row`() {
        show(QueueUiState(items, currentIndex = 0))

        val actionsOf = { node: SemanticsNodeInteraction ->
            node.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        }
        val first = actionsOf(row("Evening raga"))
        assertEquals(listOf("Move down", "Remove from the queue"), first.map { it.label })
        val middle = actionsOf(row("Night raga"))
        assertEquals(listOf("Move up", "Move down", "Remove from the queue"), middle.map { it.label })
        composeRule.runOnUiThread {
            middle[0].action()
            middle[2].action()
        }

        assertEquals(listOf("move 2 to 1", "remove 2"), done)
    }

    @Test
    fun `a swipe to the left takes a song out`() {
        show(QueueUiState(items, currentIndex = 0))

        row("Dawn raga").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()

        assertEquals(listOf("remove 3"), done)
    }

    @Test
    fun `a song waiting for Undo is not shown`() {
        show(QueueUiState(items, currentIndex = 0), hidden = 2)

        composeRule.onNodeWithText("2 songs · 6:05").assertIsDisplayed()
        composeRule.onNodeWithText("Night raga", substring = true).assertDoesNotExist()
    }

    @Test
    fun `with shuffle on the rows follow the order of the player and move in it`() {
        show(QueueUiState(items, currentIndex = 0, playOrder = listOf(2, 0, 3, 1)))

        composeRule.onNodeWithText("2 songs · 6:05").assertIsDisplayed()
        // Dawn raga comes next, so it cannot move up past the song that plays.
        val moves = row("Dawn raga").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("Move down", "Remove from the queue"), moves.map { it.label })
        composeRule.runOnUiThread { moves[0].action() }

        assertEquals(listOf("move 3 to 1"), done)
    }

    @Test
    fun `an empty queue is one message with no header and no tools`() {
        show(QueueUiState())

        composeRule.onNodeWithText("Up next", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("Last song in the queue").assertDoesNotExist()
        composeRule.onNodeWithText("0 songs", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("The queue is empty").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Save as a playlist").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Clear the queue").assertDoesNotExist()
    }

    @Test
    fun `a live item says Live in the header, not a count`() {
        show(QueueUiState(listOf(PlaybackItem("http://radio", "Radio", isStream = true)), currentIndex = 0))

        composeRule.onNodeWithText("Live").assertIsDisplayed()
        composeRule.onNodeWithText("0 songs", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the last song says so in the header, not 0 songs`() {
        show(QueueUiState(listOf(PlaybackItem("song.1", "One"), PlaybackItem("song.2", "Two")), currentIndex = 1))

        composeRule.onNodeWithText("Last song in the queue").assertIsDisplayed()
        composeRule.onNodeWithText("0 songs", substring = true).assertDoesNotExist()
    }

    @Test
    fun `a stream has no tools`() {
        show(QueueUiState(listOf(PlaybackItem("http://radio", "Radio", isStream = true)), currentIndex = 0))

        composeRule.onNodeWithContentDescription("Save as a playlist").assertDoesNotExist()
    }

    @Test
    fun `up next passes the accessibility checks`() {
        show(QueueUiState(items, currentIndex = 1))

        composeRule.checkAccessibility()
    }

    private fun withMenu(songs: Map<String, Song>) = actions.copy(
        menu = QueueMenu(
            SongRowActions(
                onPlay = { done += "play song ${it.title}" },
                onPlayNext = { done += "next ${it.title}" },
                onAddToQueue = { done += "add ${it.title}" },
            ),
        ) { songs[it.id] },
    )

    @Test
    fun `a song of the library opens the song sheet with the queue lines, and Remove reaches the queue`() {
        val known = mapOf("c" to testSong(3, title = "Night raga"))
        show(QueueUiState(items, currentIndex = 0), with = withMenu(known))

        composeRule.onNodeWithContentDescription("More options for Night raga").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Play next").assertIsDisplayed()
        composeRule.onNodeWithText("Move up").assertIsDisplayed()
        composeRule.onNodeWithText("Move down").assertIsDisplayed()
        composeRule.onNodeWithText("Remove from the queue").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("remove 2"), done)
    }

    @Test
    fun `the song sheet keeps the actions of the Library`() {
        val known = mapOf("b" to testSong(2, title = "Evening raga"))
        show(QueueUiState(items, currentIndex = 0), with = withMenu(known))

        composeRule.onNodeWithContentDescription("More options for Evening raga").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Play next").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("next Evening raga"), done)
    }

    @Test
    fun `an item the library does not know keeps only the queue lines`() {
        show(QueueUiState(items, currentIndex = 0), with = withMenu(emptyMap()))

        composeRule.onNodeWithContentDescription("More options for Night raga").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Play next").assertDoesNotExist()
        composeRule.onNodeWithText("Move down").assertIsDisplayed()
        composeRule.onNodeWithText("Remove from the queue").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("remove 2"), done)
    }
}
