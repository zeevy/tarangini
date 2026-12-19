/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.session

import androidx.annotation.OptIn
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.siliconcircuits.tarangini.core.domain.model.PlaybackError
import com.siliconcircuits.tarangini.core.playback.mapper.toPlaybackError

/**
 * The player of the session with an error text a driver understands. Media3 has only its own text,
 * such as "Source error", which the car shows as it is. The error code stays the same, so the phone
 * still picks its own text by the code. The car reads the text from [getPlayerError].
 *
 * The text is not set on the session with `setPlaybackException`: Media3 then takes every play, pause
 * and seek command from every caller, and nobody can leave the failed song.
 */
// ForwardingPlayer is API that Media3 may still change.
@OptIn(UnstableApi::class)
internal class ReadableErrorPlayer(player: Player, private val textFor: (PlaybackError) -> String) :
    ForwardingPlayer(player) {
    // A playback error with its own code is API of Media3 that may still change.
    override fun getPlayerError(): PlaybackException? = super.getPlayerError()?.let {
        PlaybackException(textFor(it.toPlaybackError()), it.cause, it.errorCode)
    }
}
