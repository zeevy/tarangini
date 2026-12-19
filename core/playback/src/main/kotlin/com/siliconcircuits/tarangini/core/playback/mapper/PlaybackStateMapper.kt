/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.mapper

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.siliconcircuits.tarangini.core.domain.model.PlaybackError
import com.siliconcircuits.tarangini.core.domain.model.PlaybackItem
import com.siliconcircuits.tarangini.core.domain.model.PlaybackState
import com.siliconcircuits.tarangini.core.domain.model.RepeatMode
import com.siliconcircuits.tarangini.core.playback.source.STREAM_SCHEMES
import com.siliconcircuits.tarangini.core.playback.storage.ERROR_CODE_NOT_ALLOWED
import com.siliconcircuits.tarangini.core.playback.storage.ERROR_CODE_SIGN_IN_NEEDED

private const val FIRST_PARSING_ERROR = 3000
private const val LAST_DECODING_ERROR = 4999

/**
 * The queue as a screen shows it.
 *
 * @property items every song of the queue, in list order
 * @property currentIndex the place of the song that plays, or null with an empty queue
 * @property playOrder every place of the queue in the order a shuffled queue plays them, or null
 */
internal class QueueView(val items: List<PlaybackItem>, val currentIndex: Int?, val playOrder: List<Int>?)

/**
 * Reads everything a screen needs from the player, at this moment.
 *
 * @param queue the queue to show; by default the items the player holds
 */
internal fun Player.toPlaybackState(queue: QueueView = ownQueue()): PlaybackState {
    val current = queue.currentIndex
    return PlaybackState(
        queue = queue.items,
        currentIndex = current,
        isPlaying = isPlaying,
        playWhenReady = playWhenReady,
        isBuffering = playbackState == Player.STATE_BUFFERING,
        positionMs = currentPosition.coerceAtLeast(0),
        bufferedMs = bufferedPosition.coerceAtLeast(0),
        // Before the player has opened the file it does not know the length. The library gave it with the texts.
        // A live stream can report the length of the part it keeps. It has no end, so it has no length.
        durationMs = if (isCurrentMediaItemLive) {
            null
        } else {
            duration.takeIf { it != C.TIME_UNSET && current != null }
                ?: currentMediaItem?.mediaMetadata?.durationMs?.takeIf { current != null }
        },
        shuffle = shuffleModeEnabled,
        repeat = repeatMode.toRepeatMode(),
        speed = playbackParameters.speed,
        isEnded = playbackState == Player.STATE_ENDED,
        error = playerError?.toPlaybackError(),
        format = if (current != null) currentTracks.playingFormat() else null,
        // An empty player plays from no list, whatever name is left in its metadata.
        source = if (mediaItemCount == 0) null else playlistMetadata.toQueueSource(),
        playOrder = queue.playOrder.takeIf { shuffleModeEnabled && current != null },
    )
}

/** The items the player holds, in its order. It plays them in that order, so there is no play order of its own. */
internal fun Player.ownQueue(): QueueView {
    val current = currentMediaItemIndex.takeIf { mediaItemCount > 0 }
    val items = List(mediaItemCount) { index ->
        getMediaItemAt(index).toPlaybackItem(tags = mediaMetadata.takeIf { index == current })
    }
    return QueueView(items, current, playOrder = null)
}

/**
 * The item as a screen shows it. [tags] are what the player read from the file; it knows them only for
 * the song that plays.
 */
internal fun MediaItem.toPlaybackItem(tags: MediaMetadata?): PlaybackItem {
    // Compared as it is, with no lower case copy of the scheme for every item of a long queue.
    val scheme = localConfiguration?.uri?.scheme
    val isStream = scheme != null && STREAM_SCHEMES.any { it.equals(scheme, ignoreCase = true) }
    return mediaMetadata.toPlaybackItem(mediaId, tags, isStream)
}

private fun MediaMetadata.toPlaybackItem(id: String, tags: MediaMetadata?, isStream: Boolean): PlaybackItem =
    PlaybackItem(
        id = id,
        title = (tags?.title ?: title)?.toString(),
        artist = (tags?.artist ?: artist)?.toString(),
        album = (tags?.albumTitle ?: albumTitle)?.toString(),
        // The screens of the phone read the cover of a song from the phone itself, in full size
        // (PlaybackItem.artworkUri). The address in the item is the small picture this app serves to
        // the car, kept only for items with no such song.
        coverUri = (tags?.artworkUri ?: artworkUri)?.toString(),
        isStream = isStream,
        // A stream has no end, so whatever it reports is no length.
        durationMs = durationMs?.takeIf { it > 0 && !isStream },
    )

/** The repeat mode of the player as the app names it. */
internal fun Int.toRepeatMode(): RepeatMode = when (this) {
    Player.REPEAT_MODE_ONE -> RepeatMode.ONE
    Player.REPEAT_MODE_ALL -> RepeatMode.ALL
    else -> RepeatMode.OFF
}

/** The repeat mode as the player takes it. */
internal fun RepeatMode.toPlayerMode(): Int = when (this) {
    RepeatMode.OFF -> Player.REPEAT_MODE_OFF
    RepeatMode.ONE -> Player.REPEAT_MODE_ONE
    RepeatMode.ALL -> Player.REPEAT_MODE_ALL
}

internal fun PlaybackException.toPlaybackError(): PlaybackError = when (errorCode) {
    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
    PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
    -> PlaybackError.FILE_NOT_AVAILABLE

    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
    -> PlaybackError.NETWORK

    PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE,
    PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED,
    in FIRST_PARSING_ERROR..LAST_DECODING_ERROR,
    -> PlaybackError.CANNOT_PLAY

    ERROR_CODE_SIGN_IN_NEEDED -> PlaybackError.SIGN_IN_NEEDED

    ERROR_CODE_NOT_ALLOWED -> PlaybackError.NOT_ALLOWED

    else -> PlaybackError.UNKNOWN
}
