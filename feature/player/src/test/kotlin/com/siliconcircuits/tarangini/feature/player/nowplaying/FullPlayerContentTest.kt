/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.nowplaying

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.siliconcircuits.tarangini.core.domain.model.RepeatMode
import com.siliconcircuits.tarangini.core.domain.model.SleepState
import com.siliconcircuits.tarangini.core.domain.model.SongFormat
import com.siliconcircuits.tarangini.core.domain.model.SongPlays
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import com.siliconcircuits.tarangini.feature.player.checkAccessibility
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The full player: close, the heart, the keys and the More menu with the player options. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class FullPlayerContentTest {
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
    private val options = PlaybackOptionActions(
        onSetSpeed = { done += "speed $it" },
        onSleepAfter = { done += "sleep $it" },
        onOpenCarMode = { done += "car" },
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
        place = 2,
        queueSize = 6,
    )

    private val ravi = testSong(2, "Bhairavi", artist = "Ravi Shankar", album = "Morning Ragas", albumId = 3)
        .copy(trackNumber = 2, year = 1968)
    private val details = SongDetails(
        song = ravi,
        place = SongPlace.PHONE,
        more = listOf("Ahir Bhairav", "Tabla Tales").mapIndexed { index, name ->
            testSong(index + 10L, name, artist = "Ravi Shankar", album = "Night Ragas")
        },
        albumMore = listOf(
            testSong(
                20,
                "Todi",
                artist = "Ravi Shankar",
                album = "Morning Ragas",
                albumId = 3,
            ).copy(durationMs = 251_000),
        ),
    )

    private fun show(
        state: NowPlayingUiState = song,
        lyrics: String? = null,
        about: SongDetails? = null,
        format: SongFormat? = null,
    ) {
        composeRule.setContent {
            TaranginiTheme {
                FullPlayerContent(
                    state.copy(format = format),
                    actions,
                    options,
                    null,
                    lyrics,
                    onClose = { done += "close" },
                    details = about,
                    onOpenAlbum = { id, title, artist -> done += "album $id $title $artist" },
                    onOpenArtist = { id, name -> done += "artist $id $name" },
                    onPlayMore = { index, fromAlbum -> done += if (fromAlbum) "album play $index" else "play $index" },
                    onRemoveDownload = { done += "remove download" },
                )
            }
        }
    }

    @Test
    fun `the song shows with its place, and Back and the heart work`() {
        show()

        composeRule.onNodeWithText("Bhairavi").assertIsDisplayed()
        composeRule.onNodeWithText("Ravi Shankar").assertIsDisplayed()
        composeRule.onNodeWithText("Morning Ragas · 2 of 6").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithContentDescription("Remove from favourites").performClick()

        assertEquals(listOf("close", "favourite"), done)
    }

    @Test
    fun `more from the artist shows its songs, and a tap plays from that song`() {
        show(song.copy(albumId = 3), about = details)

        composeRule.onNodeWithText("More from Ravi Shankar").assertIsDisplayed()
        composeRule.onNodeWithText("Tabla Tales").performScrollTo().assertIsDisplayed().performClick()

        assertEquals(listOf("play 1"), done)
    }

    @Test
    fun `more from the album shows its other songs, plays from one, and View album opens the album`() {
        show(song.copy(albumId = 3), about = details)

        composeRule.onNodeWithText("More from Morning Ragas").performScrollTo().assertIsDisplayed()
        // Scrolled into view the tile sits under the fixed top bar, so it is tapped through its click action.
        composeRule.onNodeWithText("Todi").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText("View album").performScrollTo().performClick()

        assertEquals(listOf("album play 0", "album 3 Morning Ragas Ravi Shankar"), done)
    }

    @Test
    fun `the artist under the title opens the page of the artist`() {
        show(song.copy(albumId = 3), about = details)

        composeRule.onNode(hasText("Ravi Shankar") and hasClickAction()).performClick()

        assertEquals(listOf("artist ${ravi.artistId} Ravi Shankar"), done)
    }

    @Test
    fun `View all opens the page of the artist`() {
        show(song.copy(albumId = 3), about = details)

        composeRule.onNodeWithText("View all").performScrollTo().performClick()

        assertEquals(listOf("artist ${ravi.artistId} Ravi Shankar"), done)
    }

    @Test
    fun `the details say how often the song played and when it was added`() {
        val heard = details.copy(
            song = details.song.copy(dateAdded = 1_791_800_000_000),
            plays = SongPlays(count = 2, lastPlayedAt = 1_000),
        )
        show(song.copy(albumId = 3), about = heard)

        composeRule.onNodeWithText("2 times · last on 1 Jan 1970").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Added").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a song never played says Never`() {
        show(song.copy(albumId = 3), about = details.copy(plays = SongPlays()))

        composeRule.onNodeWithText("Never").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `an artist with no other song has no more from card`() {
        show(song.copy(albumId = 3), about = details.copy(more = emptyList()))

        composeRule.onNodeWithText("More from Ravi Shankar").assertDoesNotExist()
        // Only the album row is left, with its own View album.
        composeRule.onAllNodesWithText("View all").assertCountEquals(0)
        composeRule.onAllNodesWithText("View album").assertCountEquals(1)
    }

    @Test
    fun `with no details there are no cards under the player`() {
        show(song, about = null)

        composeRule.onNodeWithText("Song details").assertDoesNotExist()
        composeRule.onNodeWithText("More from Ravi Shankar").assertDoesNotExist()
    }

    @Test
    fun `the song details card shows what is known and leaves the rest out`() {
        show(
            song.copy(albumId = 3),
            about = details.copy(song = ravi.copy(year = null)),
            format = SongFormat("MP3", 320, 44_100, 2),
        )

        composeRule.onNodeWithText("Song details").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("MP3").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("320").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("44.1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Stereo").performScrollTo().assertIsDisplayed()
        // The length is on the seek line and in the details.
        composeRule.onAllNodesWithText("3:05").assertCountEquals(2)
        composeRule.onNodeWithText("On this phone").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("2").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Year").assertDoesNotExist()
    }

    @Test
    fun `a tile with no value is left out, and no format gives no tiles`() {
        show(song, about = details, format = SongFormat("FLAC", null, 48_000, null))

        composeRule.onNodeWithText("FLAC").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("48").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Sample rate").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Bitrate").assertDoesNotExist()
    }

    @Test
    fun `with no format there are no tiles`() {
        show(song, about = details, format = null)

        composeRule.onNodeWithText("Format").assertDoesNotExist()
        composeRule.onNodeWithText("Bitrate").assertDoesNotExist()
    }

    @Test
    fun `the track says how many songs the album has when that is known`() {
        show(song, about = details.copy(trackTotal = 6, genres = listOf("Devotional", "Folk")))

        composeRule.onNodeWithText("2 of 6").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Devotional, Folk").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a song with no genre has no genre line`() {
        show(song, about = details)

        composeRule.onNodeWithText("Song details").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Genre").assertDoesNotExist()
    }

    @Test
    fun `the details say where the file is`() {
        show(song, about = details.copy(place = SongPlace.CLOUD))
        composeRule.onNodeWithText("In the cloud").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a downloaded song has a source card with Remove download`() {
        show(song, about = details.copy(place = SongPlace.DOWNLOADED))

        composeRule.onNodeWithText("Source").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Downloaded from cloud storage. It plays offline.")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Remove download").performScrollTo().performClick()

        assertEquals(listOf("remove download"), done)
    }

    @Test
    fun `a song in the cloud has a source card with no button`() {
        show(song, about = details.copy(place = SongPlace.CLOUD))

        composeRule.onNodeWithText(
            "In cloud storage. It needs a network to play.",
        ).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Remove download").assertDoesNotExist()
    }

    @Test
    fun `a song of the phone has no source card`() {
        show(song, about = details)

        composeRule.onNodeWithText("Source").assertDoesNotExist()
    }

    @Test
    fun `the album line of the details opens the album`() {
        show(song.copy(albumId = 3), about = details)

        composeRule.onNode(hasText("Morning Ragas") and hasClickAction()).performScrollTo().performClick()

        assertEquals(listOf("album 3 Morning Ragas Ravi Shankar"), done)
    }

    @Test
    fun `the keys reach the player`() {
        show()

        listOf("Shuffle", "Previous track", "Pause", "Next", "Repeat is off").forEach {
            composeRule.onNodeWithContentDescription(it).performClick()
        }

        assertEquals(listOf("shuffle", "previous", "toggle", "next", "repeat"), done)
    }

    @Test
    fun `the More menu keeps the speed and the sleep timer and adds Car mode`() {
        show(song.copy(speed = 1.5f, sleep = SleepState.Timed(125_000)))

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Speed 1.5x").performClick()
        composeRule.onNodeWithText("2x").performClick()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Sleep in 2:05").performClick()
        composeRule.onNodeWithText("30 minutes").performClick()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Car mode").performClick()

        assertEquals(listOf("speed 2.0", "sleep 30", "car"), done)
    }

    @Test
    fun `a song with lyrics has the lyrics line`() {
        show(lyrics = "La la")

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Lyrics").assertIsDisplayed()
    }

    @Test
    fun `a live stream has no speed line`() {
        show(song.copy(durationMs = null))

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Speed 1x").assertDoesNotExist()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the full player passes the accessibility checks`() {
        show(song.copy(albumId = 3), about = details, format = SongFormat("MP3", 320, 44_100, 2))

        composeRule.checkAccessibility()
    }

    @Test
    @Config(qualifiers = "+night")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the full player passes the accessibility checks in the dark look`() {
        show(song.copy(albumId = 3), about = details, format = SongFormat("MP3", 320, 44_100, 2))

        composeRule.checkAccessibility()
    }
}
