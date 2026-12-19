/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.player

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.siliconcircuits.tarangini.core.playback.kept.DefaultKeptSongs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Tells at the end of each play whether the song was heard: at least [HEARD_SHARE] of its length,
 * by the places the sound went through. So a part a seek jumped over does not count. A play ends
 * when another song starts and when the queue ends.
 *
 * @param ended is told the address of the song, whether it was heard, and the songs the player has
 *   now and next, which it may already be reading
 */
internal class KeepHeardSongs(
    private val player: Player,
    private val ended: (address: String, heard: Boolean, upNext: Set<String>) -> Unit,
) : Player.Listener {
    private val heard = HeardParts()
    private var song = player.currentMediaItem?.address()
    private var lengthMs = 0L

    /** Where the sound that plays now started, or null while nothing sounds. */
    private var from: Long? = null

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) from = player.currentPosition else stopAt(player.currentPosition)
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        val start = from ?: return
        heard.add(start, oldPosition.positionMs)
        from = newPosition.positionMs
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        val next = mediaItem?.address()
        // A queue that is built again around the song that plays does not start it again.
        if (next == song && reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) return
        finish()
        song = next
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState != Player.STATE_ENDED) return
        stopAt(player.currentPosition)
        finish()
    }

    // The length of the song is read here, as at the end of a play the player tells that of the next one.
    override fun onEvents(player: Player, events: Player.Events) {
        if (player.duration != C.TIME_UNSET) lengthMs = player.duration
    }

    private fun stopAt(ms: Long) {
        from?.let { heard.add(it, ms) }
        from = null
    }

    private fun finish() {
        val ending = song ?: return
        val enough = lengthMs > 0 && heard.totalMs() >= lengthMs * HEARD_SHARE
        heard.clear()
        lengthMs = 0
        ended(ending, enough, upNext())
    }

    private fun upNext(): Set<String> {
        if (player.playbackState == Player.STATE_ENDED) return emptySet()
        val next = player.nextMediaItemIndex.takeIf { it != C.INDEX_UNSET }?.let(player::getMediaItemAt)
        return setOfNotNull(player.currentMediaItem?.address(), next?.address())
    }

    private fun MediaItem.address() = localConfiguration?.uri?.toString()

    companion object {
        /** The part of a song that must be heard for its copy to stay. */
        const val HEARD_SHARE = 0.9
    }
}

/**
 * The listener that keeps the cloud songs that are heard to their end. What an earlier run left in
 * the middle of a song is removed now.
 */
internal fun keepHeardSongs(player: Player, songs: DefaultKeptSongs, scope: CoroutineScope): KeepHeardSongs {
    scope.launch { songs.tidy() }
    return KeepHeardSongs(player) { address, enough, upNext ->
        scope.launch { songs.playEnded(address, enough, upNext) }
    }
}
