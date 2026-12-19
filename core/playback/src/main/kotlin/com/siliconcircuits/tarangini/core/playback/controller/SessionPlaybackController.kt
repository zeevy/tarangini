/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.controller

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.siliconcircuits.tarangini.core.domain.model.PlaybackState
import com.siliconcircuits.tarangini.core.domain.model.QueueSource
import com.siliconcircuits.tarangini.core.domain.playback.PlaybackController
import com.siliconcircuits.tarangini.core.playback.di.PlaybackCoroutineScope
import com.siliconcircuits.tarangini.core.playback.mapper.QueueView
import com.siliconcircuits.tarangini.core.playback.mapper.ownQueue
import com.siliconcircuits.tarangini.core.playback.mapper.toPlaybackState
import com.siliconcircuits.tarangini.core.playback.queue.QueueCommands
import com.siliconcircuits.tarangini.core.playback.queue.QueueWindowLink
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val POSITION_STEP = 500.milliseconds

/**
 * The playback controller of the phone UI. It shows what the player of the media session does
 * and passes commands to it. [PlayerLink] keeps the connection. The queue, the place in it and the
 * play order come from the whole queue of the service ([QueueWindowLink]); the player of the session
 * holds only a window of a long queue.
 *
 * The scope it is given must run on the main thread: a media controller may be used only there.
 */
@Singleton
internal class SessionPlaybackController @Inject constructor(
    private val link: PlayerLink,
    private val windows: QueueWindowLink,
    @param:PlaybackCoroutineScope private val scope: CoroutineScope,
) : PlaybackController {
    private val current = MutableStateFlow(PlaybackState())
    override val state: StateFlow<PlaybackState> = current.asStateFlow()

    private var shown: Player? = null

    // Sends one command to the player, now or once it is reachable. A value and not a function, so
    // the class stays inside the function limit of the code rules.
    private val send: ((Player) -> Unit) -> Unit = { command -> scope.launch { link.send(command) } }

    private var reader = QueueReader()
    private var queue: QueueCommands? = null

    // Values and not functions, so the class stays inside the function limit of the code rules.
    private val update: (Player, Boolean) -> Unit = { player, songChanged ->
        val view = queue?.let { reader.read(it.window, player, current.value.queueView(), songChanged) }
        current.value = player.toPlaybackState(view ?: player.ownQueue())
    }
    private val queueChanged: () -> Unit = { shown?.let { update(it, true) } }
    private val onQueue: ((QueueCommands) -> Unit) -> Unit = { command -> send { windows.queue?.let(command) } }

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) =
            update(player, events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_MEDIA_METADATA_CHANGED))
    }

    init {
        link.onPlayerChanged = ::follow
        follow(link.player)
        scope.launch { current.followPositionWhileWatched { shown } }
    }

    override fun play(mediaUris: List<String>, startIndex: Int, source: QueueSource?, shuffle: Boolean?) =
        onQueue { it.replace(mediaUris, startIndex, source, shuffle) }

    // The list keeps its order; the shuffle mode of the player picks the songs, from a random first one.
    override fun playShuffled(mediaUris: List<String>, source: QueueSource?) {
        if (mediaUris.isNotEmpty()) {
            val start = Random.nextInt(mediaUris.size)
            onQueue { it.replace(mediaUris, start, source, shuffle = true) }
        }
    }

    // The words go to the session as a search request, the way a voice assistant sends them, so a
    // request spoken on the phone and one spoken in the car are answered by the same code.
    override fun playSpoken(words: String) = send { player ->
        val request = MediaItem.RequestMetadata.Builder().setSearchQuery(words).build()
        // The session starts to play when the words found something. A "play" from here would also
        // start the old queue when they found nothing.
        player.setMediaItem(MediaItem.Builder().setRequestMetadata(request).build())
    }

    override fun resume() = send { player ->
        // After an error or a stop the player is idle and must be prepared again before it can play.
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        // At the end of the queue play alone does nothing: the item must start again.
        if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition()
        player.play()
    }

    override fun pause() = send(Player::pause)

    override fun seekTo(positionMs: Long) = send { player -> player.seekTo(positionMs) }

    override fun next() = send(Player::seekToNext)

    override fun previous() = send(Player::seekToPrevious)

    // Media3 keeps the pitch when only the speed is set.
    override fun setSpeed(speed: Float) = send { player ->
        // A value that is no number has no place between the limits, and the player would refuse it.
        if (!speed.isNaN()) {
            player.setPlaybackSpeed(speed.coerceIn(PlaybackController.MIN_SPEED, PlaybackController.MAX_SPEED))
        }
    }

    /** Starts to show [player], or the empty state when the player is gone. */
    private fun follow(player: Player?) {
        shown?.removeListener(playerListener)
        queue?.window?.removeQueueListener(queueChanged)
        // A reader keeps the last queue it read, and with it the player of a service that may have ended.
        reader = QueueReader()
        shown = player
        // The service runs while its session is connected, so its queue is there.
        queue = windows.queue.takeIf { player != null }
        player?.addListener(playerListener)
        queue?.window?.addQueueListener(queueChanged)
        current.value = PlaybackState()
        if (player != null) update(player, true)
    }
}

private fun PlaybackState.queueView() = QueueView(queue, currentIndex, playOrder)

/**
 * The player sends no event while the position or the loaded part moves, so both are read on a timer.
 * The timer runs only while somebody collects the state: with no screen there is nothing to wake up for.
 */
private suspend fun MutableStateFlow<PlaybackState>.followPositionWhileWatched(shown: () -> Player?) {
    subscriptionCount.map { it > 0 }.distinctUntilChanged().collectLatest { watched ->
        while (watched) {
            val player = shown()
            if (player != null) {
                // Both are read also while paused: the player loads ahead, and a seek that is slow or
                // fails can change the place with no event.
                value = value.copy(
                    positionMs = player.currentPosition.coerceAtLeast(0),
                    bufferedMs = player.bufferedPosition.coerceAtLeast(0),
                )
            }
            delay(POSITION_STEP)
        }
    }
}
