/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.siliconcircuits.tarangini.core.domain.download.DownloadState
import com.siliconcircuits.tarangini.core.domain.download.SongDownload
import com.siliconcircuits.tarangini.core.domain.model.FavouriteSort
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.testing.savedPicture
import com.siliconcircuits.tarangini.core.ui.component.DownloadPick
import com.siliconcircuits.tarangini.core.ui.component.SongRowActions
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import com.siliconcircuits.tarangini.feature.library.album.AlbumContent
import com.siliconcircuits.tarangini.feature.library.favourites.FavouritesActions
import com.siliconcircuits.tarangini.feature.library.favourites.FavouritesContent
import com.siliconcircuits.tarangini.feature.library.list.PagedItems
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The album with its year and the marks of its rows, and the sort and header menu of Favourites.
 * The year and the marks come from the data of the songs, so the test songs carry them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class DesignGapsTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComponentActivityRule()).around(composeRule)

    private val cloudUri = StorageAddress("s3", "music/Yaman.mp3").uri
    private val songs = PagedItems(
        listOf(
            testSong(1, "Bhairavi", artist = "Ravi Shankar", durationMs = 300_000).copy(year = 1968),
            testSong(2, "Yaman", artist = "Ravi Shankar", durationMs = 125_000).copy(year = 1968, mediaUri = cloudUri),
        ),
        isLoading = false,
    )
    private val songActions = SongRowActions(
        onPlay = {},
        onPlayNext = {},
        onAddToQueue = {},
        favourites = MutableStateFlow(setOf(1L)),
        downloads = DownloadPick(
            states = MutableStateFlow(mapOf(cloudUri to SongDownload(DownloadState.DONE, 100))),
            onDownload = {},
            onRemove = {},
        ),
    )

    @Test
    fun `an album shows the year of its songs in the hero`() {
        composeRule.setContent { TaranginiTheme { album() } }

        composeRule.onNodeWithText("Album \u00B7 1968").assertIsDisplayed()
    }

    @Test
    fun `an album with songs of no year shows only the word Album`() {
        val bare = PagedItems(listOf(testSong(1, "Bhairavi")), isLoading = false)
        composeRule.setContent {
            TaranginiTheme { AlbumContent("Morning Ragas", "Ravi Shankar", bare, songActions, {}, {}, {}) }
        }

        // The top bar and the hero both say Album, and neither has a year.
        composeRule.onAllNodesWithText("Album").assertCountEquals(2)
    }

    @Test
    fun `the menu of the album header opens Settings`() {
        var opened = 0
        composeRule.setContent {
            TaranginiTheme {
                AlbumContent("Morning Ragas", "Ravi Shankar", songs, songActions, {}, {}, {}, onSettings = { opened++ })
            }
        }

        composeRule.onNodeWithContentDescription("Menu").performClick()
        composeRule.onNodeWithText("Settings").performClick()

        assertEquals(1, opened)
    }

    @Test
    fun `the sort menu of Favourites gives the chosen order`() {
        val chosen = mutableListOf<FavouriteSort>()
        composeRule.setContent {
            TaranginiTheme {
                FavouritesContent(songs, songActions, FavouritesActions(onSort = { chosen += it }))
            }
        }

        composeRule.onNodeWithContentDescription("Sort liked songs").performClick()
        composeRule.onNodeWithText("A to Z").performClick()

        assertEquals(listOf(FavouriteSort.TITLE), chosen)
    }

    @Test
    fun `the heading of Favourites names the order and the search pill opens Settings`() {
        var opened = 0
        composeRule.setContent {
            TaranginiTheme {
                FavouritesContent(
                    songs,
                    songActions,
                    FavouritesActions(onSettings = { opened++ }, sort = FavouriteSort.TITLE),
                )
            }
        }

        composeRule.onNodeWithText("Liked songs").assertIsDisplayed()
        composeRule.onNodeWithText("A to Z").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Settings").performClick()

        assertEquals(1, opened)
    }

    @Test
    fun `album with year and marks`() = capture("library_album_marks") { album() }

    @Test
    @Config(qualifiers = "+night")
    fun `album with year and marks in the dark look`() = capture("library_album_marks_dark") { album() }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun `album with year and marks with the largest font`() {
        RuntimeEnvironment.setFontScale(2f)
        capture("library_album_marks_largest_font") { album() }
    }

    @Test
    fun `favourites with the sort and menu keys`() = capture("favourites_sort") { favourites() }

    @Test
    @Config(qualifiers = "+night")
    fun `favourites with the sort and menu keys in the dark look`() = capture("favourites_sort_dark") { favourites() }

    @Composable
    private fun album() = AlbumContent(
        "Morning Ragas",
        "Ravi Shankar",
        songs,
        songActions,
        onMoreSongs = {},
        onRetry = {},
        onBack = {},
        onSearch = {},
        onSettings = {},
    )

    @Composable
    private fun favourites() = FavouritesContent(
        songs,
        songActions,
        FavouritesActions(sort = FavouriteSort.TITLE),
    )

    private fun capture(name: String, screen: @Composable () -> Unit) {
        captureRoboImage(savedPicture(name).path) { TaranginiTheme { screen() } }
    }
}
