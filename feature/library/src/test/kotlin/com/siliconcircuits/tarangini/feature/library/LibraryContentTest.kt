/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.domain.model.Album
import com.siliconcircuits.tarangini.core.domain.model.ArtistPhoto
import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.model.SongSort
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.testing.library.testAlbum
import com.siliconcircuits.tarangini.core.testing.library.testArtist
import com.siliconcircuits.tarangini.core.testing.library.testFolder
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.ui.component.SongRowActions
import com.siliconcircuits.tarangini.core.ui.extension.LocalArtistPhotos
import com.siliconcircuits.tarangini.core.ui.extension.LocalCloudSetup
import com.siliconcircuits.tarangini.core.ui.extension.offered
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import com.siliconcircuits.tarangini.feature.library.artist.ArtistContent
import com.siliconcircuits.tarangini.feature.library.list.PagedItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// A phone density: at 1x thin text strokes are part filled pixels, which the contrast check reads too light.
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "xhdpi")
class LibraryContentTest {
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
    private val lists = LibraryState(
        songs = PagedItems(listOf(testSong(1, "Bhairavi", artist = "Ravi"), testSong(2, "Yaman", artist = "")), false),
        albums = PagedItems(listOf(testAlbum(1, "Morning", artist = "Ravi", songCount = 1)), false),
        artists = PagedItems(listOf(testArtist(1, "Ravi")), false),
        folders = listOf(testFolder(1, "Music")),
    )

    private fun show(lists: LibraryState = this.lists, actions: LibraryActions = LibraryActions()) {
        composeRule.setContent {
            TaranginiTheme { LibraryContent(lists, songActions, actions) }
        }
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-xhdpi")
    fun `the artist screen in landscape with a large font still shows the songs`() {
        RuntimeEnvironment.setFontScale(2f)
        val photo = ArtistPhoto("file:///ravi.jpg", "A. Person", "CC BY 4.0")
        composeRule.setContent {
            TaranginiTheme {
                CompositionLocalProvider(LocalArtistPhotos provides mapOf("Ravi" to photo)) {
                    ArtistContent("Ravi", emptyList(), lists.songs, songActions, {}, {}, {}, {})
                }
            }
        }

        // The list has most of the height, not the strip a fixed header would leave.
        composeRule.onNode(hasScrollToNodeAction()).assertHeightIsAtLeast(200.dp)
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Yaman"))

        composeRule.onNodeWithText("Yaman").assertIsDisplayed()
    }

    @Test
    fun `the artist screen names the author and licence of the photo, and nothing when they are not known`() {
        var photo by mutableStateOf(ArtistPhoto("file:///ravi.jpg", "A. Person", "CC BY 4.0"))
        composeRule.setContent {
            TaranginiTheme {
                CompositionLocalProvider(LocalArtistPhotos provides mapOf("Ravi" to photo)) {
                    ArtistContent("Ravi", emptyList(), PagedItems(isLoading = false), songActions, {}, {}, {}, {})
                }
            }
        }
        composeRule.onNodeWithText("Photo: A. Person").assertIsDisplayed()
        composeRule.onNodeWithText("CC BY 4.0").assertIsDisplayed()

        photo = ArtistPhoto("file:///ravi.jpg", "A very long name of an author ".repeat(7), "CC BY 4.0")
        composeRule.onNodeWithText("CC BY 4.0").assertIsDisplayed()

        photo = ArtistPhoto("file:///ravi.jpg", licence = "CC0")
        composeRule.onNodeWithText("Photo: CC0").assertIsDisplayed()

        photo = ArtistPhoto("file:///ravi.jpg")
        composeRule.onNodeWithText("Photo:", substring = true).assertDoesNotExist()
    }

    @Test
    fun `a row says the title, the artist with the album and the length, and a tap plays the song`() {
        show()

        // The artist and the time are two texts, so the artist shrinks first and the time stays whole.
        composeRule.onNodeWithText("Ravi").assertIsDisplayed()
        composeRule.onNodeWithText("Unknown artist").assertIsDisplayed()
        composeRule.onAllNodesWithText(" · 3:05").assertCountEquals(2)
        composeRule.onNodeWithText("2 songs").assertIsDisplayed()
        composeRule.onNodeWithText("A-Z").assertIsDisplayed()
        composeRule.onNodeWithText("Bhairavi").performClick()

        assertEquals(listOf("play Bhairavi"), done)
    }

    @Test
    fun `a swipe to the left opens the next list and a swipe to the right goes back`() {
        show()

        composeRule.onNodeWithText("Bhairavi").performTouchInput { swipeLeft() }
        composeRule.onNode(hasText("Albums") and isSelected()).assertIsDisplayed()
        composeRule.onNodeWithText("Morning").performTouchInput { swipeRight() }

        composeRule.onNode(hasText("Songs") and isSelected()).assertIsDisplayed()
        composeRule.onNodeWithText("Bhairavi").assertIsDisplayed()
    }

    @Test
    fun `the menu of a row is named after its song and puts the song in the queue`() {
        show()

        composeRule.onNodeWithContentDescription("More options for Yaman").performClick()
        composeRule.onNodeWithText("Play next").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("More options for Bhairavi").performClick()
        composeRule.onNodeWithText("Add to queue").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("next Yaman", "queue Bhairavi"), done)
    }

    @Test
    fun `the sort menu marks the order that is on and tells the choice`() {
        var chosen: SongSort? = null
        show(lists.copy(sort = SongSort.ARTIST), LibraryActions(onSort = { chosen = it }))

        composeRule.onNodeWithContentDescription("Sort songs").performClick()
        composeRule.onNodeWithText("Shortest first").performClick()

        assertEquals(SongSort.DURATION, chosen)
    }

    @Test
    fun `each tab shows its list, and a row opens what it shows`() {
        var opened: Album? = null
        show(actions = LibraryActions(onOpenAlbum = { opened = it }))

        composeRule.onNodeWithText("Albums").performClick()
        composeRule.onNodeWithText("Albums").assertIsSelected()
        // An album is a tile of the grid: its cover, its title, and its artist with the song count.
        composeRule.onNodeWithText("1 album").assertIsDisplayed()
        composeRule.onNodeWithText("Ravi \u00B7 1 song").assertIsDisplayed()
        composeRule.onNodeWithText("Morning").performClick()
        assertEquals("Morning", opened?.title)

        composeRule.onNodeWithText("Artists").performClick()
        composeRule.onNodeWithText("12 songs · 1 album").assertIsDisplayed()

        composeRule.onNodeWithText("Folders").performClick()
        composeRule.onNodeWithText("Music").assertIsDisplayed()
    }

    @Test
    fun `an empty library says so and offers to look again`() {
        var rescans = 0
        show(
            LibraryState(songs = PagedItems(emptyList<Song>(), isLoading = false), folders = emptyList()),
            LibraryActions(onRescan = { rescans++ }),
        )

        composeRule.onNodeWithText("No music found").assertIsDisplayed()
        composeRule.onNodeWithText("Rescan").performScrollTo().performClick()

        assertEquals(1, rescans)
    }

    @Test
    fun `an empty library offers to connect a cloud storage when there is one`() {
        composeRule.setContent {
            TaranginiTheme {
                CompositionLocalProvider(LocalCloudSetup provides listOf(FakeCloudSetup)) {
                    LibraryContent(
                        LibraryState(songs = PagedItems(emptyList<Song>(), isLoading = false), folders = emptyList()),
                        SongRowActions({}, {}, {}),
                        LibraryActions(),
                    )
                }
            }
        }

        composeRule.onNodeWithText("Connect Amazon S3").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `an empty library has one button for each storage, in their order`() {
        val setups = listOf(
            NamedCloudSetup("WebDAV", order = 2),
            NamedCloudSetup("Locked", order = 0, isAvailable = false),
            NamedCloudSetup("Amazon S3", order = 1),
        ).offered()
        composeRule.setContent {
            TaranginiTheme {
                CompositionLocalProvider(LocalCloudSetup provides setups) {
                    LibraryContent(
                        LibraryState(songs = PagedItems(emptyList<Song>(), isLoading = false), folders = emptyList()),
                        SongRowActions({}, {}, {}),
                        LibraryActions(),
                    )
                }
            }
        }

        val first = composeRule.onNodeWithText("Connect Amazon S3").performScrollTo()
        val second = composeRule.onNodeWithText("Connect WebDAV")
        assertTrue(first.getUnclippedBoundsInRoot().top < second.getUnclippedBoundsInRoot().top)
        composeRule.onNodeWithText("Connect Locked").assertDoesNotExist()
    }

    @Test
    fun `an empty library has no cloud button when no cloud setup is given`() {
        show(LibraryState(songs = PagedItems(emptyList<Song>(), isLoading = false), folders = emptyList()))

        composeRule.onNodeWithText("Connect Amazon S3").assertDoesNotExist()
    }

    @Test
    fun `a list that could not be read says so and offers to try again`() {
        var retries = 0
        show(
            LibraryState(songs = PagedItems(emptyList<Song>(), isLoading = false, failed = true)),
            LibraryActions(onRetry = { retries++ }),
        )

        composeRule.onNodeWithText("The library could not be read").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performScrollTo().performClick()

        assertEquals(1, retries)
    }

    @Test
    fun `a list with more rows asks for them when its end is on screen`() {
        var asked = 0
        val few = PagedItems(listOf(testSong(1), testSong(2)), isLoading = false, hasMore = true)

        show(lists.copy(songs = few), LibraryActions(onMoreSongs = { asked++ }))
        composeRule.waitForIdle()

        assertEquals(1, asked)
    }

    @Test
    fun `the search button opens the search`() {
        var searches = 0
        show(actions = LibraryActions(onSearch = { searches++ }))

        composeRule.onNodeWithText("Search your library").performClick()

        assertEquals(1, searches)
    }

    @Test
    fun `the shuffle all button is shown only on the songs list`() {
        var shuffled = 0
        show(actions = LibraryActions(onShuffleAll = { shuffled++ }))

        composeRule.onNodeWithContentDescription("Shuffle all").performClick()
        assertEquals(1, shuffled)

        composeRule.onNodeWithText("Albums").performClick()
        composeRule.onNodeWithContentDescription("Shuffle all").assertDoesNotExist()
    }

    @Test
    fun `a list that is not read yet shows that it loads`() {
        show(LibraryState())

        composeRule.onNodeWithContentDescription("Loading").assertIsDisplayed()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the screen passes the accessibility checks`() {
        show()

        composeRule.checkAccessibility()
    }

    @Test
    @Config(qualifiers = "+night")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the screen passes the accessibility checks in the dark look`() {
        show()

        composeRule.checkAccessibility()
    }
}
