/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.session

import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NothingToPlayTextTest {
    private var playing = false
    private val errors = mutableListOf<Pair<String, PlaybackException?>>()
    private val texts = mutableListOf<Pair<String, String>>()
    private val timers = mutableListOf<Pair<Long, () -> Unit>>()
    private val nothingToPlay = NothingToPlayText<String>(
        isPlaying = { playing },
        later = { delayMs, run -> timers += delayMs to run },
        showError = { caller, error -> errors += caller to error },
        sendText = { caller, text -> texts += caller to text },
    )

    @Test
    fun `with nothing playing the caller gets the text as a player error`() {
        nothingToPlay.show("car", "Nothing found")

        assertEquals("car", errors.single().first)
        assertEquals("Nothing found", errors.single().second?.message)
        assertEquals(emptyList<Pair<String, String>>(), texts)
    }

    @Test
    fun `while music plays the text goes as a plain session error`() {
        playing = true

        nothingToPlay.show("car", "Nothing found")

        assertEquals(listOf("car" to "Nothing found"), texts)
        assertEquals(emptyList<Pair<String, PlaybackException?>>(), errors)
    }

    @Test
    fun `the error is taken back once something plays`() {
        nothingToPlay.show("car", "Nothing found")

        nothingToPlay.onIsPlayingChanged(true)

        assertEquals("car", errors.last().first)
        assertNull(errors.last().second)
    }

    @Test
    fun `the error is taken back when the song changes, and only once`() {
        nothingToPlay.show("car", "Nothing found")

        nothingToPlay.onMediaItemTransition(null, Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
        nothingToPlay.clear()

        assertEquals(2, errors.size)
        assertNull(errors.last().second)
    }

    @Test
    fun `a new text for another caller takes the old one back first`() {
        nothingToPlay.show("car", "Nothing found")

        nothingToPlay.show("phone", "No songs")

        assertEquals(listOf("car", "car", "phone"), errors.map { it.first })
        assertNull(errors[1].second)
    }

    @Test
    fun `the error is taken back after a few seconds, so the paused player comes back`() {
        nothingToPlay.show("car", "Nothing found")

        assertEquals(NothingToPlayText.SHOWN_MS, timers.single().first)
        timers.single().second()

        assertNull(errors.last().second)
    }

    @Test
    fun `the timer of an older text does not take back a newer one`() {
        nothingToPlay.show("car", "Nothing found")
        nothingToPlay.show("car", "No songs")

        timers.first().second()

        assertEquals("No songs", errors.last().second?.message)
    }

    @Test
    fun `a real player error takes the text back at once, so the car has its buttons again`() {
        nothingToPlay.show("car", "Nothing found")

        nothingToPlay.onPlayerErrorChanged(
            PlaybackException("file gone", null, PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND),
        )
        nothingToPlay.onMediaItemTransition(null, Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
        timers.single().second()

        assertEquals(2, errors.size)
        assertNull(errors.last().second)
    }

    @Test
    fun `clear with nothing shown does nothing`() {
        nothingToPlay.clear()

        assertEquals(emptyList<Pair<String, PlaybackException?>>(), errors)
    }
}
