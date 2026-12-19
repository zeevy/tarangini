/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.nowplaying

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import com.siliconcircuits.tarangini.core.domain.model.PlaybackError
import com.siliconcircuits.tarangini.core.domain.model.PlaybackItem
import com.siliconcircuits.tarangini.core.domain.model.RepeatMode
import com.siliconcircuits.tarangini.core.domain.model.SleepState
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.ui.component.AppMessages
import com.siliconcircuits.tarangini.core.ui.component.LocalAppMessages
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import com.siliconcircuits.tarangini.feature.player.checkAccessibility
import com.siliconcircuits.tarangini.feature.player.queue.PendingRemoval
import com.siliconcircuits.tarangini.feature.player.queue.QueueUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// A screen as high as a phone: on the small default screen of the tests the keys are below the fold.
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class NowPlayingContentTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val registerActivity = RegisterComponentActivityRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(registerActivity).around(composeRule)

    private val done = mutableListOf<String>()
    private val actions = NowPlayingActions(
        onTogglePlay = { done += "toggle" },
        onNext = { done += "next" },
        onPrevious = { done += "previous" },
        onSeek = { done += "seek $it" },
        onSeekBy = { done += "seek by $it" },
        onToggleShuffle = { done += "shuffle" },
        onCycleRepeat = { done += "repeat" },
        onToggleFavourite = { done += "favourite" },
    )
    private val targets = PlayerTargets(
        onOpenSearch = { done += "search" },
        onOpenSettings = { done += "settings" },
        onOpenLibrary = { done += "library" },
        onOpenAlbum = { id, title, artist -> done += "album $id $title $artist" },
        onOpenFullPlayer = { done += "full" },
        onOpenCarMode = { done += "car" },
    )
    private val options = PlaybackOptionActions(
        onSetSpeed = { done += "speed $it" },
        onSleepAfter = { done += "sleep $it" },
        onSleepAtEnd = { done += "sleep at end" },
        onCancelSleep = { done += "sleep off" },
        onOpenSettings = { done += "settings" },
        onOpenCarMode = { done += "car" },
    )
    private val song = NowPlayingUiState(
        title = "Bhairavi",
        artist = "Ravi",
        album = "Morning Ragas",
        artworkUri = null,
        showPause = true,
        isBuffering = false,
        positionMs = 65_000,
        durationMs = 185_000,
        shuffle = false,
        repeat = RepeatMode.OFF,
    )
    private val queue = QueueUiState(listOf(PlaybackItem("a", "Bhairavi", "Ravi", durationMs = 185_000)), 0)

    private fun show(
        state: NowPlayingUiState?,
        extras: PlayerExtras = PlayerExtras(options = options, onShuffleAll = { done += "shuffle all" }),
    ) {
        composeRule.setContent {
            TaranginiTheme {
                NowPlayingContent(
                    state,
                    actions,
                    targets = targets,
                    queue = if (state == null) QueueUiState() else queue,
                    player = extras,
                )
            }
        }
    }

    @Test
    fun `a song shows its texts, the time played and its length`() {
        show(song)

        composeRule.onNodeWithContentDescription("Bhairavi by Ravi").assertIsDisplayed()
        composeRule.onNodeWithText("Morning Ragas", substring = true, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("1:05").assertIsDisplayed()
        composeRule.onNodeWithText("3:05").assertIsDisplayed()
    }

    @Test
    fun `the place in the queue stands after the album`() {
        show(song.copy(place = 2, queueSize = 8))

        composeRule.onNodeWithText("Morning Ragas \u00B7 2 of 8", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `the sleep and speed chips are read out with the song and show only what is on`() {
        show(song.copy(speed = 1.5f, sleep = SleepState.Timed(125_000)))

        composeRule.onNodeWithContentDescription("Bhairavi by Ravi. Sleep timer on. Speed 1.5x").assertIsDisplayed()
        composeRule.onNodeWithText("Sleep", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("1.5x", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `with nothing on there are no chips`() {
        show(song)

        composeRule.onNodeWithText("Sleep", substring = true, useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("1.5x", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `the shuffle key says whether it is on`() {
        show(song.copy(shuffle = true))

        composeRule.onNodeWithContentDescription("Shuffle").assertIsOn()
    }

    @Test
    fun `the header has Search and Settings and no car button`() {
        show(song)

        composeRule.onNodeWithText("Tarangini").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Car mode").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.onNodeWithContentDescription("Search").performClick()

        assertEquals(listOf("settings", "search"), done)
    }

    @Test
    fun `each key does its own thing`() {
        show(song)

        listOf(
            "Shuffle",
            "Previous track",
            "Pause",
            "Next",
            "Repeat is off",
            "Search",
        ).forEach { composeRule.onNodeWithContentDescription(it).performClick() }

        assertEquals(listOf("shuffle", "previous", "toggle", "next", "repeat", "search"), done)
    }

    @Test
    fun `a heart likes the song that plays and takes the like away`() {
        show(song.copy(isFavourite = false))
        composeRule.onNodeWithContentDescription("Add to favourites").performClick()

        assertEquals(listOf("favourite"), done)
    }

    @Test
    fun `a liked song offers to remove the like`() {
        show(song.copy(isFavourite = true))

        composeRule.onNodeWithContentDescription("Remove from favourites").assertIsDisplayed().performClick()
        assertEquals(listOf("favourite"), done)
    }

    @Test
    fun `a song that is not in the library has no heart`() {
        show(song.copy(isFavourite = null))

        composeRule.onNodeWithContentDescription("Add to favourites").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Remove from favourites").assertDoesNotExist()
    }

    @Test
    fun `Up next has its title and the count`() {
        show(song)

        composeRule.onNodeWithText("Up next").assertIsDisplayed()
    }

    @Test
    fun `the title is plain text`() {
        show(song.copy(title = "A very long song title that cannot fit on one line of the player card at all"))

        composeRule.onNodeWithText("A very long song title", substring = true, useUnmergedTree = true).assertExists()
    }

    @Test
    fun `a live item shows no slider`() {
        show(song.copy(durationMs = null, title = "Radio Mirchi", album = null))

        composeRule.onNodeWithContentDescription("Position in the song").assertDoesNotExist()
        composeRule.onNodeWithText("Live", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `the player card has the heart of the current song`() {
        show(song.copy(isFavourite = false))
        composeRule.onNodeWithContentDescription("Add to favourites").assertIsDisplayed().performClick()
        assertEquals(listOf("favourite"), done)
    }

    @Test
    fun `a move of the seek bar seeks once, to the place it was let go at`() {
        show(song)

        composeRule.onNodeWithContentDescription("Position in the song")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(120_000f) }

        assertEquals(listOf("seek 120000"), done)
    }

    @Test
    fun `a tap on the display opens the full player`() {
        show(song.copy(albumId = 7))

        composeRule.onNodeWithContentDescription("Bhairavi by Ravi").performClick()

        assertEquals(listOf("full"), done)
    }

    @Test
    fun `the play key and the repeat key name what they show`() {
        show(song.copy(showPause = false, repeat = RepeatMode.ONE))

        composeRule.onNodeWithContentDescription("Play").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Repeat this song").assertIsDisplayed()
    }

    @Test
    fun `a station has no seek bar, no shuffle and no repeat, and says that it is live`() {
        show(song.copy(title = "Radio Mirchi", artist = "A song on air", album = null, durationMs = null))

        composeRule.onNodeWithText("Live", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Position in the song").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Shuffle").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Repeat is off").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Pause").assertIsDisplayed()
    }

    @Test
    fun `an error says why, and the play key tries again`() {
        show(song.copy(durationMs = null, showPause = false, error = PlaybackError.NETWORK))

        composeRule.onNodeWithText(
            "No connection to the station. Check the network.",
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Play").performClick()

        assertEquals(listOf("toggle"), done)
    }

    @Test
    fun `the error line has a Try again button that plays again, and the place is 0 00`() {
        show(song.copy(showPause = false, error = PlaybackError.FILE_NOT_AVAILABLE))

        composeRule.onNodeWithText("This file is not there any more.", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("0:00").assertIsDisplayed()
        composeRule.onNodeWithText("1:05").assertDoesNotExist()
        composeRule.onNodeWithText("Try again").performClick()

        assertEquals(listOf("toggle"), done)
    }

    @Test
    fun `a cloud storage that refuses the key says where to fix it`() {
        show(song.copy(showPause = false, error = PlaybackError.SIGN_IN_NEEDED))

        composeRule.onNodeWithText(
            "The cloud storage refused the key. Check it in Settings.",
            useUnmergedTree = true,
        ).assertIsDisplayed()
    }

    @Test
    fun `a removed song is told through the shared messages, with Undo`() {
        val said = mutableListOf<String>()
        val messages = object : AppMessages {
            override fun show(text: String, actionLabel: String?, onAction: () -> Unit) {
                said += "$text|$actionLabel"
                onAction()
            }
        }
        var undone = false
        composeRule.setContent {
            TaranginiTheme {
                CompositionLocalProvider(LocalAppMessages provides messages) {
                    NowPlayingContent(
                        song,
                        actions,
                        queue = queue,
                        player = PlayerExtras(
                            removal = PendingRemoval(1, "b", "Yaman"),
                            onUndoRemove = { undone = true },
                        ),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        assertEquals(listOf("Removed Yaman|Undo"), said)
        assertTrue(undone)
    }

    @Test
    fun `with nothing loaded the player offers to shuffle all songs or open the library`() {
        show(null)

        composeRule.onNodeWithText("Nothing playing", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Pick songs in the Library, or shuffle them all.", useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("Shuffle all songs").performClick()
        composeRule.onNodeWithText("Open library").performClick()

        assertEquals(listOf("shuffle all", "library"), done)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the screen passes the accessibility checks`() {
        show(song.copy(isFavourite = false, albumId = 7, speed = 1.5f))

        composeRule.checkAccessibility()
    }

    @Test
    @Config(qualifiers = "+night")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the screen passes the accessibility checks in the dark look`() {
        show(song.copy(isFavourite = true, albumId = 7))

        composeRule.checkAccessibility()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the empty player passes the accessibility checks`() {
        show(null)

        composeRule.checkAccessibility()
    }
}
