/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.player

import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.siliconcircuits.tarangini.core.playback.source.isStreamAddress
import com.siliconcircuits.tarangini.core.playback.storage.ERROR_CODE_NOT_ALLOWED

/**
 * Goes on with the next item when the file of the current one cannot be played: it is gone, its
 * content is broken or in a form the phone cannot read, or its cloud storage may not give it to the
 * key. A driver cannot pick another song, so the music goes on by itself. Other errors, such as no
 * network or a refused key, and every error of a stream stop the player as before.
 *
 * It stops after one round of the queue, so a queue of files that all fail does not go round for ever
 * with repeat on.
 *
 * After any error a move or a seek asked for, such as Next or Previous from the car or the steering
 * wheel, loads the player again. ExoPlayer stays in its error state until it is prepared. Previous far
 * into a song is a seek inside it, so the seek counts, not only the change of the song.
 */
internal class SkipUnplayableFile(private val player: Player) : Player.Listener {
    private var skipped = 0

    override fun onPlayerError(error: PlaybackException) {
        val canSkip = error.errorCode in UNPLAYABLE_FILE && isFile() && player.hasNextMediaItem()
        if (canSkip && skipped < player.mediaItemCount) {
            skipped++
            player.seekToNextMediaItem()
            // The move itself may have loaded the player already, through onMediaItemTransition.
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
        }
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        val askedFor = reason == Player.DISCONTINUITY_REASON_SEEK
        if (askedFor && player.playerError != null && player.playbackState == Player.STATE_IDLE) player.prepare()
    }

    // A stream has its own retries and other addresses, so its errors are left to them.
    private fun isFile() = player.currentMediaItem?.localConfiguration?.uri?.isStreamAddress() == false

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) skipped = 0
    }

    companion object {
        /** The errors that say this one file cannot be played, while the next one may well play. */
        val UNPLAYABLE_FILE = setOf(
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
            // A key may read one folder and not another. A refused key (sign-in) stops instead.
            ERROR_CODE_NOT_ALLOWED,
        )
    }
}
