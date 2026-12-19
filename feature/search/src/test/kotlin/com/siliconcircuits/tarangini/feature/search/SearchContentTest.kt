/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.search

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.siliconcircuits.tarangini.core.domain.download.DownloadState
import com.siliconcircuits.tarangini.core.domain.download.SongDownload
import com.siliconcircuits.tarangini.core.domain.model.Album
import com.siliconcircuits.tarangini.core.domain.model.Artist
import com.siliconcircuits.tarangini.core.domain.model.SearchPlace
import com.siliconcircuits.tarangini.core.domain.model.SearchResults
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.testing.library.testAlbum
import com.siliconcircuits.tarangini.core.testing.library.testArtist
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.ui.component.DownloadPick
import com.siliconcircuits.tarangini.core.ui.component.SongRowActions
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class SearchContentTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val registerActivity = RegisterComponentActivityRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(registerActivity).around(composeRule)

    private val done = mutableListOf<String>()
    private val songActions = SongRowActions(
        onPlay = { done += "play ${it.title}" },
        onPlayNext = { done += "next ${it.title}" },
        onAddToQueue = { done += "queue ${it.title}" },
    )
    private val results = SearchResults(
        songs = listOf(testSong(1, "Morning raga", artist = "Ravi")),
        albums = listOf(testAlbum(1, "Morning", artist = "Ravi", songCount = 3)),
        artists = listOf(testArtist(1, "Morning Star", songCount = 5)),
    )

    /** Counts how often the screen asked to close the keyboard. */
    private val keyboard = object : SoftwareKeyboardController {
        var hidden = 0

        override fun show() = Unit

        override fun hide() {
            hidden++
        }
    }

    private val cloudSong = testSong(2, "Morning cloud", artist = "Ravi").copy(
        mediaUri = StorageAddress("debug-folder", "morning.mp3").uri,
    )
    private val withCloud = results.copy(songs = results.songs + cloudSong)
    private val cloudActions = SongRowActions(
        onPlay = {},
        onPlayNext = {},
        onAddToQueue = {},
        downloads = DownloadPick(
            states = MutableStateFlow(mapOf(cloudSong.mediaUri to SongDownload(DownloadState.DONE, 100))),
            onDownload = {},
            onRemove = { done += "remove ${it.title}" },
        ),
    )
    private val picked = mutableListOf<SearchPlace>()
    private val kinds = mutableListOf<SearchKind>()
    private val recentTaps = mutableListOf<String>()
    private var cleared = 0

    private var openedAlbum: Album? = null
    private var openedArtist: Artist? = null
    private var typed by mutableStateOf("")

    /** Shows the screen; with [cloud] there is a cloud storage, so it has the place chips and downloads. */
    private fun show(state: SearchUiState, cloud: Boolean = false) {
        typed = state.searched
        composeRule.setContent {
            CompositionLocalProvider(LocalSoftwareKeyboardController provides keyboard) {
                TaranginiTheme {
                    SearchContent(
                        text = typed,
                        state = state,
                        songActions = if (cloud) cloudActions else songActions,
                        actions = SearchActions(
                            onTextChange = { typed = it },
                            onOpenAlbum = { openedAlbum = it },
                            onOpenArtist = { openedArtist = it },
                            onBack = { done += "back" },
                            onKindChange = { kinds += it },
                            onPlaceChange = if (cloud) ({ picked += it }) else null,
                            onRecent = { recentTaps += it },
                            onClearRecent = { cleared++ },
                            onSearchKey = { done += "key" },
                        ),
                    )
                }
            }
        }
    }

    @Test
    fun `the field has the cursor and takes what is typed`() {
        show(SearchUiState())

        composeRule.onNodeWithText("Search your music").assertIsDisplayed()
        composeRule.onNode(hasSetTextAction()).assertIsFocused()
        composeRule.onNode(hasSetTextAction()).performTextInput("mor")

        assertEquals("mor", typed)
    }

    @Test
    fun `a screen that comes back with a text does not take the cursor again`() {
        show(SearchUiState("mor", results))

        composeRule.onNode(hasSetTextAction()).assertIsNotFocused()
    }

    @Test
    fun `the results show in three groups with a heading and a count, and a tap plays or opens`() {
        show(SearchUiState("mor", results))

        composeRule.onNodeWithText("Songs · 1").assertIsDisplayed()
        composeRule.onNodeWithText("Albums · 1").assertIsDisplayed()
        composeRule.onNodeWithText("Artists · 1").assertIsDisplayed()

        composeRule.onNodeWithText("Morning raga").performClick()
        composeRule.onNodeWithText("Morning").performClick()
        // The rows are tall, so the last group can lie below the screen.
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Morning Star"))
        composeRule.onNodeWithText("Morning Star").performClick()

        assertEquals(listOf("play Morning raga"), done)
        assertEquals("Morning", openedAlbum?.title)
        assertEquals("Morning Star", openedArtist?.name)
    }

    @Test
    fun `a group with nothing in it has no heading`() {
        show(SearchUiState("mor", SearchResults(albums = results.albums), kind = SearchKind.ALBUMS))

        composeRule.onNodeWithText("Albums · 1").assertIsDisplayed()
        composeRule.onNodeWithText("Songs · 1").assertDoesNotExist()
        composeRule.onNodeWithText("Artists · 1").assertDoesNotExist()
    }

    @Test
    fun `a group with more rows has a plus in its count and a See all that picks that group`() {
        show(SearchUiState("mor", results, more = setOf(SearchKind.SONGS)))

        composeRule.onNodeWithText("Songs · 1+").assertIsDisplayed()
        composeRule.onNodeWithText("Albums · 1").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("See all Songs").performClick()

        assertEquals(listOf(SearchKind.SONGS), kinds)
        composeRule.onNodeWithContentDescription("See all Albums").assertDoesNotExist()
    }

    @Test
    fun `the kind chips show the picked kind and a tap picks another`() {
        show(SearchUiState("mor", results, kind = SearchKind.ALBUMS))

        composeRule.onNodeWithText("Albums").assertIsSelected()
        composeRule.onNodeWithText("All").assertIsNotSelected()
        composeRule.onNodeWithText("Artists").performClick()
        composeRule.onNodeWithText("Songs").performClick()

        assertEquals(listOf(SearchKind.ARTISTS, SearchKind.SONGS), kinds)
    }

    @Test
    fun `the clear button empties the field`() {
        show(SearchUiState("mor", results))

        composeRule.onNodeWithContentDescription("Clear the search text").performClick()

        assertEquals("", typed)
        composeRule.onNodeWithContentDescription("Clear the search text").assertDoesNotExist()
    }

    @Test
    fun `no result names the text that found nothing and gives tips`() {
        show(SearchUiState("xyz", SearchResults()))

        composeRule.onNodeWithContentDescription("No matches for xyz").assertIsDisplayed()
        composeRule.onNodeWithText("Check the spelling, or try fewer letters").assertIsDisplayed()
        composeRule.onNodeWithText("Search looks at titles, artists and albums").assertIsDisplayed()
        composeRule.onNodeWithText("Recent searches", ignoreCase = true).assertDoesNotExist()
    }

    @Test
    fun `no result shows the recent searches, and a tap on one tries it`() {
        show(SearchUiState("xyz", SearchResults(), recent = listOf("bhairavi", "thumri")))

        composeRule.onNodeWithText("Recent searches").assertIsDisplayed()
        composeRule.onNodeWithText("thumri").performClick()

        assertEquals(listOf("thumri"), recentTaps)
    }

    @Test
    fun `with no cloud storage there are no place chips`() {
        show(SearchUiState("mor", results))

        composeRule.onNodeWithText("Downloaded").assertDoesNotExist()
        composeRule.onNodeWithText("Cloud").assertDoesNotExist()
    }

    @Test
    fun `with a cloud storage the chips show the place and a tap picks another`() {
        show(SearchUiState("mor", withCloud, place = SearchPlace.CLOUD), cloud = true)

        composeRule.onNodeWithText("Cloud").assertIsSelected()
        composeRule.onNodeWithText("Everywhere").assertIsNotSelected()
        composeRule.onNodeWithText("Downloaded").performClick()
        composeRule.onNodeWithText("Phone").performClick()

        assertEquals(listOf(SearchPlace.DOWNLOADED, SearchPlace.PHONE), picked)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 2f)
    fun `the lit chip scrolls into sight on a narrow screen with a large font`() {
        show(SearchUiState("mor", withCloud, place = SearchPlace.DOWNLOADED), cloud = true)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Downloaded").assertIsDisplayed()
    }

    @Test
    fun `a downloaded song found has the mark and can be removed from its menu`() {
        show(SearchUiState("mor", withCloud), cloud = true)

        composeRule.onNodeWithContentDescription("Downloaded", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("More options for Morning cloud").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Remove download").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("remove Morning cloud"), done)
    }

    @Test
    fun `nothing found among the downloads says where it looked`() {
        show(SearchUiState("xyz", SearchResults(), place = SearchPlace.DOWNLOADED), cloud = true)

        composeRule.onNodeWithText("Only downloaded songs are searched.", substring = true).assertIsDisplayed()
    }

    @Test
    fun `nothing found in one kind says which kind was searched`() {
        show(SearchUiState("xyz", SearchResults(), kind = SearchKind.ARTISTS))

        composeRule.onNodeWithText("Only artists are searched.", substring = true).assertIsDisplayed()
    }

    @Test
    fun `before a search the recent searches show, and clear forgets them`() {
        show(SearchUiState(recent = listOf("bhairavi", "Zakir Hussain")))

        composeRule.onNodeWithText("Zakir Hussain").performClick()
        composeRule.onNodeWithContentDescription("Clear the recent searches").performClick()

        assertEquals(listOf("Zakir Hussain"), recentTaps)
        assertEquals(1, cleared)
    }

    @Test
    fun `before a search with no recent searches the screen says what to do`() {
        show(SearchUiState())

        composeRule.onNodeWithText("Search your music").assertIsDisplayed()
        composeRule.onNodeWithText("Recent searches").assertDoesNotExist()
    }

    @Test
    fun `a search that failed says so`() {
        show(SearchUiState("mor", failed = true))

        composeRule.onNodeWithText("The search did not work").assertIsDisplayed()
    }

    @Test
    fun `the keyboard closes when the results are scrolled`() {
        val many = SearchResults(songs = List(40) { testSong(it.toLong(), "Morning $it") })
        show(SearchUiState("mor", many))
        composeRule.waitForIdle()
        val before = keyboard.hidden

        composeRule.onRoot().performTouchInput { swipeUp() }
        composeRule.waitForIdle()

        assertTrue(keyboard.hidden > before)
    }

    @Test
    fun `back leaves the screen`() {
        show(SearchUiState())

        composeRule.onNodeWithContentDescription("Back").performClick()

        assertEquals(listOf("back"), done)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the screen passes the accessibility checks`() {
        show(SearchUiState("mor", withCloud, more = setOf(SearchKind.SONGS)), cloud = true)

        composeRule.checkAccessibility()
    }

    @Test
    @Config(qualifiers = "+night")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the screen passes the accessibility checks in the dark look`() {
        show(SearchUiState("mor", withCloud, more = setOf(SearchKind.SONGS)), cloud = true)

        composeRule.checkAccessibility()
    }

    // The matched letters are bold primary text; on the lit ground of the playing row they need 4.5 to 1 too.
    private val playingActions = SongRowActions(
        onPlay = {},
        onPlayNext = {},
        onAddToQueue = {},
        playing = MutableStateFlow(results.songs.first().mediaUri),
    )

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `a matched playing row passes the accessibility checks`() {
        showPlaying()

        composeRule.checkAccessibility()
    }

    @Test
    @Config(qualifiers = "+night")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `a matched playing row passes the accessibility checks in the dark look`() {
        showPlaying()

        composeRule.checkAccessibility()
    }

    private fun showPlaying() {
        val state = SearchUiState("mor", results, matches = SearchMatches.of("mor", results))
        composeRule.setContent {
            TaranginiTheme {
                SearchContent("mor", state, playingActions, SearchActions({}, {}, {}, {}))
            }
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the no result screen passes the accessibility checks`() {
        show(SearchUiState("malhar", SearchResults(), recent = listOf("bhairavi", "thumri")))

        composeRule.checkAccessibility()
    }

    @Test
    @Config(qualifiers = "+night")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the no result screen passes the accessibility checks in the dark look`() {
        show(SearchUiState("malhar", SearchResults(), recent = listOf("bhairavi", "thumri")))

        composeRule.checkAccessibility()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the start screen with recent searches passes the accessibility checks`() {
        show(SearchUiState(recent = listOf("bhairavi", "thumri")))

        composeRule.checkAccessibility()
    }
}
