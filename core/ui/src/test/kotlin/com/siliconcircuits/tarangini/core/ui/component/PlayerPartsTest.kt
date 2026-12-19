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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.siliconcircuits.tarangini.core.domain.download.DownloadState
import com.siliconcircuits.tarangini.core.domain.download.SongDownload
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.testing.savedPicture
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The list header and the song menu sheet. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class PlayerPartsTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    private val song = testSong(1, "Ahir Bhairav", artist = "Ravi Shankar", album = "Morning Ragas")

    @Composable
    private fun Parts() {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(12.dp)) {
            ListHeader("Up next", "7 songs · 47 min")
        }
    }

    @Composable
    private fun Menu() {
        SongMenuContent(
            song = song,
            isFavourite = false,
            download = SongDownload(DownloadState.DONE, 100),
            actions = SongMenuActions({}, {}, {}, {}, {}, {}, {}, {}),
        )
    }

    @Test
    fun `the parts in the dark look`() = shot("player_parts_dark", dark = true) { Parts() }

    @Test
    fun `the parts in the light look`() = shot("player_parts_light", dark = false) { Parts() }

    @Test
    fun `the song menu in the dark look`() = shot("song_menu_dark", dark = true) { Menu() }

    @Test
    fun `the song menu in the light look`() = shot("song_menu_light", dark = false) { Menu() }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `the song menu at the largest font`() = shot("song_menu_largest_font", dark = false) { Menu() }

    @Test
    @Config(qualifiers = "w390dp-h780dp-xhdpi")
    fun `every first line of the song menu is one line on a 390 dp screen`() {
        composeRule.setContent { TaranginiTheme(darkTheme = false) { MenuFrame() } }

        listOf("Play next", "Add to queue", "Like").forEach { label ->
            val layouts = mutableListOf<TextLayoutResult>()
            val node = composeRule.onNodeWithText(label).fetchSemanticsNode()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            assertEquals("$label wraps", 1, layouts.single().lineCount)
        }
    }

    @Test
    fun `the song menu says the artist once, with no album and no length`() {
        composeRule.setContent { TaranginiTheme(darkTheme = false) { MenuFrame() } }

        composeRule.onAllNodesWithText("Ravi Shankar").assertCountEquals(1)
        composeRule.onNodeWithText("Morning Ragas", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("·", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Go to album").assertExists()
        composeRule.onNodeWithText("Go to artist").assertExists()
    }

    @Test
    fun `the song menu passes the accessibility checks in both looks`() {
        composeRule.setContent { TaranginiTheme(darkTheme = false) { MenuFrame() } }
        composeRule.checkAccessibility()
    }

    @Test
    @Config(qualifiers = "+night")
    fun `the song menu passes the accessibility checks in the dark look`() {
        composeRule.setContent { TaranginiTheme { MenuFrame() } }
        composeRule.checkAccessibility()
    }

    @Composable
    private fun MenuFrame() {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLow)) { Menu() }
    }

    private fun shot(name: String, dark: Boolean, content: @Composable () -> Unit) {
        composeRule.setContent {
            TaranginiTheme(darkTheme = dark) {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLow)) { content() }
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(savedPicture(name).path)
    }
}
