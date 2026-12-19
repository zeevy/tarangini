/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.session

import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.siliconcircuits.tarangini.core.domain.model.PlaybackError
import com.siliconcircuits.tarangini.core.playback.controller.FakePlayer
import com.siliconcircuits.tarangini.core.playback.storage.ERROR_CODE_NOT_ALLOWED
import com.siliconcircuits.tarangini.core.playback.storage.ERROR_CODE_SIGN_IN_NEEDED
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ReadableErrorPlayerTest {
    private val inner = FakePlayer()
    private val player = ReadableErrorPlayer(inner) { kind -> "text for $kind" }

    private fun failWith(code: Int) = inner.report {
        setPlayerError(PlaybackException("Source error", null, code))
        setPlaybackState(Player.STATE_IDLE)
    }

    @Test
    fun `an error gets the text of its kind and keeps its code`() {
        val code = PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED

        failWith(code)

        assertEquals("text for ${PlaybackError.CANNOT_PLAY}", player.playerError?.message)
        assertEquals(code, player.playerError?.errorCode)
    }

    @Test
    fun `a refused key and a refused read each get their own text`() {
        failWith(ERROR_CODE_SIGN_IN_NEEDED)
        assertEquals("text for ${PlaybackError.SIGN_IN_NEEDED}", player.playerError?.message)

        failWith(ERROR_CODE_NOT_ALLOWED)
        assertEquals("text for ${PlaybackError.NOT_ALLOWED}", player.playerError?.message)
    }

    @Test
    fun `an error takes no command away`() {
        val before = player.availableCommands

        failWith(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)

        assertEquals("text for ${PlaybackError.NETWORK}", player.playerError?.message)
        assertEquals(before, player.availableCommands)
        assertTrue(player.isCommandAvailable(Player.COMMAND_PLAY_PAUSE))
    }

    @Test
    fun `no error gives no text`() {
        assertNull(player.playerError)
    }
}
