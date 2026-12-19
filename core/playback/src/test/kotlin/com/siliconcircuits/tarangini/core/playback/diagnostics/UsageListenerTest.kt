/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.diagnostics

import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.siliconcircuits.tarangini.core.testing.diagnostics.FakeUsageLog
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UsageListenerTest {
    private val usage = FakeUsageLog()
    private val listener = UsageListener(usage)

    @Test
    fun `play, pause, songs and errors are logged with their reasons`() {
        val song = MediaItem.Builder()
            .setMediaMetadata(MediaMetadata.Builder().setTitle("Bhairavi").setArtist("Jasraj").build())
            .build()

        listener.onPlayWhenReadyChanged(true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
        listener.onMediaItemTransition(song, Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
        listener.onPlayWhenReadyChanged(false, Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS)
        listener.onPlayerErrorChanged(PlaybackException("gone", null, PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND))
        listener.onPlayerErrorChanged(null)

        assertEquals(
            listOf(
                "player.play reason=asked",
                "player.song title=Bhairavi artist=Jasraj reason=next by itself",
                "player.pause reason=focus lost",
                "player.error code=ERROR_CODE_IO_FILE_NOT_FOUND",
            ),
            usage.events,
        )
    }
}
