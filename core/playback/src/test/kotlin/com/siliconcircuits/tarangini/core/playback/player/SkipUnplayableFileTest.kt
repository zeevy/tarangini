/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.player

import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.siliconcircuits.tarangini.core.playback.controller.FakePlayer
import com.siliconcircuits.tarangini.core.playback.storage.ERROR_CODE_NOT_ALLOWED
import com.siliconcircuits.tarangini.core.playback.storage.ERROR_CODE_SIGN_IN_NEEDED
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SkipUnplayableFileTest {
    private val player = FakePlayer().also { player ->
        player.addListener(SkipUnplayableFile(player))
        player.setMediaItems(listOf("1", "2", "3").map(::song))
        player.prepare()
        player.report()
    }

    private fun failWith(code: Int) = player.report {
        setPlayerError(PlaybackException("test", null, code))
        setPlaybackState(Player.STATE_IDLE)
    }

    @Test
    fun `a file that is gone is skipped and the next item is prepared`() {
        failWith(PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND)

        assertEquals(1, player.currentMediaItemIndex)
        assertEquals("prepare", player.commands.last())
    }

    @Test
    fun `a file that cannot be read or decoded is skipped`() {
        // Sound after each skip starts the count of one round again, as in a real run.
        player.report { setPlayWhenReady(true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) }
        listOf(
            PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        ).forEach { code ->
            player.seekTo(0, 0)
            player.report()

            failWith(code)

            assertEquals("error $code", 1, player.currentMediaItemIndex)
        }
    }

    @Test
    fun `a storage that refuses the key stops on the song, as every song of it would fail the same way`() {
        failWith(ERROR_CODE_SIGN_IN_NEEDED)

        assertEquals(0, player.currentMediaItemIndex)
    }

    @Test
    fun `a file the key may not read is skipped, as the next file may be allowed`() {
        failWith(ERROR_CODE_NOT_ALLOWED)

        assertEquals(1, player.currentMediaItemIndex)
        assertEquals("prepare", player.commands.last())
    }

    @Test
    fun `a file the key may not read at the end of the queue keeps its error, so the car can say why`() {
        player.seekTo(2, 0)
        player.report()

        failWith(ERROR_CODE_NOT_ALLOWED)

        assertEquals(2, player.currentMediaItemIndex)
        assertEquals(ERROR_CODE_NOT_ALLOWED, player.playerError?.errorCode)
    }

    @Test
    fun `next after an error that does not skip loads the player again`() {
        failWith(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)
        assertEquals(0, player.currentMediaItemIndex)

        player.seekToNextMediaItem()
        player.report()

        assertEquals(1, player.currentMediaItemIndex)
        assertEquals("prepare", player.commands.last())
        assertNull(player.playerError)
    }

    @Test
    fun `a seek inside the song after an error loads the player again`() {
        failWith(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)
        val prepares = player.commands.count { it == "prepare" }

        player.seekTo(0)
        player.report()

        assertEquals(prepares + 1, player.commands.count { it == "prepare" })
    }

    @Test
    fun `a move without an error does not prepare`() {
        player.seekToNextMediaItem()
        player.report()

        assertEquals(1, player.commands.count { it == "prepare" })
    }

    @Test
    fun `a skip prepares the player once`() {
        failWith(PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND)

        assertEquals(2, player.commands.count { it == "prepare" })
    }

    @Test
    fun `an error of a stream is left to the stream retries`() {
        player.setMediaItems(listOf(MediaItem.fromUri("https://radio.example/live"), song("2")))
        player.prepare()
        player.report()

        failWith(PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED)

        assertEquals(0, player.currentMediaItemIndex)
    }

    @Test
    fun `a change of the queue after an error does not load the player again`() {
        failWith(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)
        val prepares = player.commands.count { it == "prepare" }

        player.removeMediaItem(0)
        player.report()

        assertEquals(prepares, player.commands.count { it == "prepare" })
    }

    @Test
    fun `another error does not skip`() {
        failWith(PlaybackException.ERROR_CODE_DECODING_FAILED)

        assertEquals(0, player.currentMediaItemIndex)
    }

    @Test
    fun `the last item is not skipped`() {
        player.seekTo(2, 0)
        player.report()

        failWith(PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND)

        assertEquals(2, player.currentMediaItemIndex)
    }

    @Test
    fun `a queue of files that are all gone stops after one round, also with repeat on`() {
        player.repeatMode = Player.REPEAT_MODE_ALL
        player.report()

        repeat(10) { failWith(PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND) }

        assertEquals(3, player.commands.count { it.startsWith("seek") })
    }

    private fun song(id: String) =
        MediaItem.Builder().setMediaId(id).setUri("content://media/external/audio/media/$id").build()
}
