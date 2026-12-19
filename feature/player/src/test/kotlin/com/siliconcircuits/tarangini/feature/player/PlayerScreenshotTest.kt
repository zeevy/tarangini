/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.github.takahirom.roborazzi.captureRoboImage
import com.siliconcircuits.tarangini.core.domain.model.PlaybackError
import com.siliconcircuits.tarangini.core.domain.model.PlaybackItem
import com.siliconcircuits.tarangini.core.domain.model.QueueSource
import com.siliconcircuits.tarangini.core.domain.model.QueueSourceKind
import com.siliconcircuits.tarangini.core.domain.model.RepeatMode
import com.siliconcircuits.tarangini.core.domain.model.SleepState
import com.siliconcircuits.tarangini.core.domain.model.SongFormat
import com.siliconcircuits.tarangini.core.domain.model.SongPlays
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.testing.savedPicture
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import com.siliconcircuits.tarangini.feature.player.nowplaying.FullPlayerContent
import com.siliconcircuits.tarangini.feature.player.nowplaying.NowPlayingActions
import com.siliconcircuits.tarangini.feature.player.nowplaying.NowPlayingContent
import com.siliconcircuits.tarangini.feature.player.nowplaying.NowPlayingUiState
import com.siliconcircuits.tarangini.feature.player.nowplaying.PlaybackOptionActions
import com.siliconcircuits.tarangini.feature.player.nowplaying.SongDetails
import com.siliconcircuits.tarangini.feature.player.nowplaying.SongDetailsCard
import com.siliconcircuits.tarangini.feature.player.nowplaying.SongPlace
import com.siliconcircuits.tarangini.feature.player.queue.QueueUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The player tab in each of its states, on a phone of 360 by 800 dp, at the narrowest width and on a wide screen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class PlayerScreenshotTest {
    private val actions = NowPlayingActions({}, {}, {}, {}, {}, {})
    private val song = NowPlayingUiState(
        title = "A very long title of a song that does not fit on one line and not on two",
        artist = "Ravi Shankar",
        album = "Morning Ragas",
        artworkUri = null,
        // Paused, to show the play button.
        showPause = false,
        isBuffering = false,
        positionMs = 65_000,
        durationMs = 185_000,
        bufferedMs = 120_000,
        shuffle = true,
        repeat = RepeatMode.ONE,
        isFavourite = true,
        albumId = 3,
        place = 2,
        queueSize = 4,
        source = QueueSource(QueueSourceKind.ALBUM, "Morning Ragas"),
    )
    private val playing = song.copy(title = "Bhairavi", showPause = true)
    private val station = playing.copy(
        title = "Radio Mirchi",
        artist = "A song on air",
        album = null,
        albumId = null,
        durationMs = null,
        isFavourite = null,
        place = 1,
        queueSize = 1,
        source = null,
    )
    private val queue = QueueUiState(
        items = listOf(
            PlaybackItem("a", "Morning raga", "Ravi Shankar", durationMs = 200_000),
            PlaybackItem("b", "Bhairavi", "Ravi Shankar", durationMs = 185_000),
            PlaybackItem("c", "A very long title of a song that does not fit on one line", null, durationMs = 410_000),
            PlaybackItem("d", "Evening raga", "Zakir Hussain", durationMs = 190_000),
        ),
        currentIndex = 1,
    )
    private val options = PlaybackOptionActions()

    private fun withFormat(state: NowPlayingUiState) = state.copy(format = SongFormat("AAC", 256, 44_100, 2))
    private val ravi = testSong(2, "Bhairavi", artist = "Ravi Shankar", album = "Morning Ragas")
        .copy(trackNumber = 2, year = 1968, dateAdded = 1_791_800_000_000)
    private val details = SongDetails(
        song = ravi,
        place = SongPlace.DOWNLOADED,
        genres = listOf("Hindustani classical"),
        trackTotal = 6,
        plays = SongPlays(count = 24, lastPlayedAt = 1_790_000_000_000),
        more = listOf("Ahir Bhairav", "Tabla Tales", "Thumri", "Kafi").mapIndexed { index, name ->
            testSong(index + 10L, name, artist = "Ravi Shankar", album = "Night Ragas")
        },
    )

    @Test
    fun `a song that plays`() = shot("player_song") { NowPlayingContent(playing, actions, queue = queue) }

    @Test
    @Config(qualifiers = "+night")
    fun `a song that plays in the dark look`() = shot("player_song_dark") {
        NowPlayingContent(playing, actions, queue = queue)
    }

    // Shuffle and Repeat off: no ground behind the icons, to set against the pictures where they are on.
    @Test
    fun `a song with shuffle and repeat off`() = shot("player_keys_off") {
        NowPlayingContent(playing.copy(shuffle = false, repeat = RepeatMode.OFF), actions, queue = queue)
    }

    @Test
    fun `a long title in a pause`() = shot("player_paused") {
        NowPlayingContent(song, actions, queue = queue)
    }

    @Test
    fun `a song with the sleep timer and a speed set`() = shot("player_chips") {
        NowPlayingContent(
            playing.copy(sleep = SleepState.Timed(600_000), speed = 1.25f),
            actions,
            queue = queue,
        )
    }

    @Test
    fun `a station`() = shot("player_station") {
        NowPlayingContent(
            station,
            actions,
            queue = QueueUiState(listOf(PlaybackItem("s", "Radio Mirchi", isStream = true)), 0),
        )
    }

    @Test
    fun `a song that cannot be played`() = shot("player_error") {
        NowPlayingContent(song.copy(error = PlaybackError.FILE_NOT_AVAILABLE), actions, queue = queue)
    }

    @Test
    fun `a cloud song whose key is refused`() = shot("player_error_sign_in") {
        NowPlayingContent(song.copy(error = PlaybackError.SIGN_IN_NEEDED), actions, queue = queue)
    }

    @Test
    fun `nothing loaded`() = shot("player_empty") { NowPlayingContent(null, actions) }

    @Test
    @Config(qualifiers = "+night")
    fun `nothing loaded in the dark look`() = shot("player_empty_dark") { NowPlayingContent(null, actions) }

    // The full player scrolls, so its pictures are taken on a screen high enough for the cards under the player.
    @Test
    @Config(qualifiers = "w360dp-h1300dp-xhdpi")
    fun `the full player`() = shot("full_player") {
        FullPlayerContent(withFormat(playing), actions, options, null, null, {}, details = details)
    }

    @Test
    @Config(qualifiers = "w360dp-h1300dp-night-xhdpi")
    fun `the full player in the dark look`() = shot("full_player_dark") {
        FullPlayerContent(withFormat(playing), actions, options, null, null, {}, details = details)
    }

    @Test
    @Config(qualifiers = "w320dp-h1500dp-xhdpi")
    fun `the full player with the largest font`() {
        RuntimeEnvironment.setFontScale(2f)
        shot("full_player_largest_font") {
            FullPlayerContent(withFormat(song), actions, options, null, null, {}, details = details)
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun `a song at the narrowest width`() = shot("player_song_narrow") {
        NowPlayingContent(song, actions, queue = queue)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun `a song with the largest font`() {
        RuntimeEnvironment.setFontScale(2f)
        shot("player_song_largest_font") { NowPlayingContent(song, actions, queue = queue) }
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-xhdpi")
    fun `a song on a wide screen`() = shot("player_song_wide") {
        NowPlayingContent(song, actions, queue = queue)
    }

    // A long queue: the places of three digits stay on one line, and every title starts at the same place.
    private val longQueue = QueueUiState(
        items = List(400) { PlaybackItem("song$it", "Song number ${it + 1}", "Ravi Shankar", durationMs = 185_000) },
        currentIndex = 320,
    )

    @Test
    fun `a long queue with places of three digits`() = shot("player_long_queue") {
        NowPlayingContent(playing.copy(place = 321, queueSize = 400), actions, queue = longQueue)
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun `a long queue with the largest font`() {
        RuntimeEnvironment.setFontScale(2f)
        shot("player_long_queue_largest_font") {
            NowPlayingContent(playing.copy(place = 321, queueSize = 400), actions, queue = longQueue)
        }
    }

    @Test
    fun `the song details with the plays and the date`() = shot("full_details") { DetailsCard() }

    @Test
    @Config(qualifiers = "+night")
    fun `the song details in the dark look`() = shot("full_details_dark") { DetailsCard() }

    @Composable
    private fun DetailsCard() {
        Column(Modifier.background(MaterialTheme.colorScheme.background)) {
            SongDetailsCard(details, SongFormat("AAC", 256, 44_100, 2), onViewAlbum = {}, onRemoveDownload = {})
        }
    }

    private fun shot(name: String, content: @Composable () -> Unit) {
        captureRoboImage(savedPicture(name).path) {
            TaranginiTheme { content() }
        }
    }
}
