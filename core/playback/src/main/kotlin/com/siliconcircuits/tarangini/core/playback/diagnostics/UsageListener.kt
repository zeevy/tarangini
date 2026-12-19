/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.diagnostics

import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.siliconcircuits.tarangini.core.domain.diagnostics.UsageLog

/**
 * Puts what the player does in the usage log: play and pause with the reason, each new song with
 * the reason it came, and each error. Added to the player only when the log is on.
 */
internal class UsageListener(private val usage: UsageLog) : Player.Listener {
    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        usage.record(if (playWhenReady) "player.play" else "player.pause", "reason" to (playReasons[reason] ?: reason))
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        usage.record(
            "player.song",
            "title" to mediaItem?.mediaMetadata?.title,
            "artist" to mediaItem?.mediaMetadata?.artist,
            "reason" to (songReasons[reason] ?: reason),
        )
    }

    override fun onPlayerErrorChanged(error: PlaybackException?) {
        // Only the code: the message of a player error can hold the address of the file.
        if (error != null) usage.record("player.error", "code" to error.errorCodeName)
    }

    private companion object {
        val playReasons = mapOf(
            Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST to "asked",
            Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS to "focus lost",
            Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY to "headphones out",
            Player.PLAY_WHEN_READY_CHANGE_REASON_REMOTE to "remote",
            Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM to "end of song",
            Player.PLAY_WHEN_READY_CHANGE_REASON_SUPPRESSED_TOO_LONG to "suppressed too long",
        )

        val songReasons = mapOf(
            Player.MEDIA_ITEM_TRANSITION_REASON_AUTO to "next by itself",
            Player.MEDIA_ITEM_TRANSITION_REASON_SEEK to "skip or tap",
            Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED to "new queue",
            Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT to "repeat",
        )
    }
}
