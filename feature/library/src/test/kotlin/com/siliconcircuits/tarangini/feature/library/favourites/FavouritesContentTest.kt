/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.favourites

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.testing.savedPicture
import com.siliconcircuits.tarangini.core.ui.component.SongRowActions
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import com.siliconcircuits.tarangini.feature.library.list.PagedItems
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Favourites screen: the summary box, its buttons, the list and the empty card. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class FavouritesContentTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    private val songActions = SongRowActions(onPlay = {}, onPlayNext = {}, onAddToQueue = {})
    private val songs = PagedItems(
        listOf(
            testSong(1, "Bhairavi", artist = "Ravi Shankar", durationMs = 300_000),
            testSong(2, "Yaman", artist = "Ravi Shankar", durationMs = 125_000),
        ),
        isLoading = false,
    )
    private val none = PagedItems(emptyList<Song>(), isLoading = false)

    @Test
    fun `the summary gives the count and the length of the liked songs`() {
        composeRule.setContent {
            TaranginiTheme { FavouritesContent(songs, songActions, FavouritesActions()) }
        }

        composeRule.onNodeWithText("2 liked songs \u00B7 7 min").assertIsDisplayed()
    }

    @Test
    fun `play and shuffle reach the actions`() {
        var played = 0
        var shuffled = 0
        val actions = FavouritesActions(onPlay = { played++ }, onShuffle = { shuffled++ })
        composeRule.setContent { TaranginiTheme { FavouritesContent(songs, songActions, actions) } }

        composeRule.onNodeWithContentDescription("Play favourites").performClick()
        composeRule.onNodeWithContentDescription("Shuffle favourites").performClick()

        assertEquals(1, played)
        assertEquals(1, shuffled)
    }

    @Test
    fun `with no liked song a card says how to like one`() {
        composeRule.setContent {
            TaranginiTheme { FavouritesContent(none, songActions, FavouritesActions()) }
        }

        composeRule.onNodeWithText("No liked songs yet").assertIsDisplayed()
        composeRule.onNodeWithText("Find songs").assertIsDisplayed()
    }

    @Test
    fun `favourites in the light look`() = capture("favourites_day")

    @Test
    @Config(qualifiers = "+night")
    fun `favourites in the dark look`() = capture("favourites_night")

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun `favourites with the largest font`() {
        RuntimeEnvironment.setFontScale(LARGEST_FONT_SCALE)
        capture("favourites_largest_font")
    }

    @Test
    fun `no liked song`() = capture("favourites_empty", none)

    private fun capture(name: String, list: PagedItems<Song> = songs) {
        captureRoboImage(savedPicture(name).path) {
            TaranginiTheme { FavouritesContent(list, songActions, FavouritesActions()) }
        }
    }
}

private const val LARGEST_FONT_SCALE = 2f
