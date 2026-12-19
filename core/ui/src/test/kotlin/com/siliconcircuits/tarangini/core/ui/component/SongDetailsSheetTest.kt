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
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.siliconcircuits.tarangini.core.domain.model.SongPlays
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.testing.savedPicture
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** "Song details" of the song menu and the sheet it opens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class SongDetailsSheetTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    private val song = testSong(1, "Bhairavi", artist = "Ravi Shankar", album = "Morning Ragas")
        .copy(durationMs = 185_000, dateAdded = 1_791_800_000_000)
    private val plays = SongPlays(count = 24, lastPlayedAt = 1_790_000_000_000)

    private fun actions(read: (suspend (Long) -> SongPlays)?) = SongRowActions(
        onPlay = {},
        onPlayNext = {},
        onAddToQueue = {},
        plays = read?.let { plays -> { song -> plays(song.id) } },
    )

    private fun openDetails(actions: SongRowActions) {
        composeRule.setContent { TaranginiTheme(darkTheme = false) { Column { SongRow(song, actions) } } }
        composeRule.onNodeWithContentDescription("More options for Bhairavi").performClick()
        composeRule.onNodeWithText("Song details").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `the menu opens the details of the song`() {
        openDetails(actions { plays })

        composeRule.onNodeWithText("Morning Ragas").assertIsDisplayed()
        composeRule.onNodeWithText("3:05").assertIsDisplayed()
        composeRule.onNodeWithText("24 times · last on 21 Sep 2026").assertIsDisplayed()
        composeRule.onNodeWithText("12 Oct 2026").assertIsDisplayed()
    }

    @Test
    fun `a read that fails leaves the played line out`() {
        openDetails(actions { error("disk full") })

        composeRule.onNodeWithText("Added").assertIsDisplayed()
        composeRule.onNodeWithText("Played").assertDoesNotExist()
    }

    @Test
    fun `a list with no history has no details entry`() {
        composeRule.setContent { TaranginiTheme(darkTheme = false) { Column { SongRow(song, actions(null)) } } }

        composeRule.onNodeWithContentDescription("More options for Bhairavi").performClick()

        composeRule.onNodeWithText("Play next").assertExists()
        composeRule.onNodeWithText("Song details").assertDoesNotExist()
    }

    @Test
    fun `the sheet in the light look`() = shot("song_details_sheet", darkTheme = false)

    @Test
    fun `the sheet in the dark look`() = shot("song_details_sheet_dark", darkTheme = true)

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun `the sheet at the largest font on a narrow phone`() {
        RuntimeEnvironment.setFontScale(2f)
        shot("song_details_sheet_largest_font", darkTheme = false)
    }

    private fun shot(name: String, darkTheme: Boolean) {
        composeRule.setContent {
            TaranginiTheme(darkTheme = darkTheme) {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLow)) {
                    SongDetailsContent(song, plays)
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.checkAccessibility()
        composeRule.onRoot().captureRoboImage(savedPicture(name).path)
    }
}
