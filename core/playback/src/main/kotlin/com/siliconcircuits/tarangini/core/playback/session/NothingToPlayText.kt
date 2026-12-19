/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.session

import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Tells a car why a spoken request played nothing.
 *
 * Android Auto shows a session error text only when the player is in its error state. A plain
 * session error (`sendError`) is dropped on the playback screen, so the driver waited in silence.
 * While nothing plays, the text is shown as a player error through [showError], which the car shows
 * like any player error. The service sends it to the platform session that the car reads; the
 * screens of this app keep the real player state.
 * While music plays, the text goes as a plain session error, so the playing song is not covered.
 *
 * The error is taken back after [SHOWN_MS], or sooner when something plays or the song changes, so
 * the car shows the paused player again. A real player error that comes in the meantime also takes
 * it back: the text on the session holds back every button, and the player's own error must not.
 *
 * @param C the caller, a controller of the session
 * @param later runs the given code after the given time in milliseconds, on the main thread
 */
internal class NothingToPlayText<C : Any>(
    private val isPlaying: () -> Boolean,
    private val later: (Long, () -> Unit) -> Unit,
    private val showError: (C, PlaybackException?) -> Unit,
    private val sendText: (C, String) -> Unit,
) : Player.Listener {
    private var shownTo: C? = null

    // Counts the texts shown, so the timer of an older text does not take back a newer one.
    private var shown = 0

    /** Gives [caller] the reason [text] that its request played nothing. */
    // A playback error with a code of the app's choice is API of Media3 that may still change.
    @OptIn(UnstableApi::class)
    fun show(caller: C, text: String) {
        if (isPlaying()) {
            sendText(caller, text)
            return
        }
        clear()
        shownTo = caller
        val number = ++shown
        showError(caller, PlaybackException(text, null, PlaybackException.ERROR_CODE_UNSPECIFIED))
        later(SHOWN_MS) { if (number == shown) clear() }
    }

    /** Takes back the error, if one is shown. */
    fun clear() {
        shownTo?.let { caller -> showError(caller, null) }
        shownTo = null
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) clear()
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = clear()

    override fun onPlayerErrorChanged(error: PlaybackException?) {
        // The player's own error speaks for itself, and the car needs its buttons to leave that song.
        if (error != null) clear()
    }

    companion object {
        /** How long the car shows the text before the player comes back: long enough to read it. */
        const val SHOWN_MS = 6_000L
    }
}

/** Adds to [player] what tells a caller that a spoken request found nothing, and returns it. */
internal fun MediaSession.addNothingToPlayText(player: Player, scope: CoroutineScope) =
    nothingToPlayText(scope).also { text ->
        player.addListener(text)
    }

// A player error for one caller and a session error text are API of Media3 that may still change.
@OptIn(UnstableApi::class)
private fun MediaSession.nothingToPlayText(scope: CoroutineScope) = NothingToPlayText<MediaSession.ControllerInfo>(
    isPlaying = { player.isPlaying },
    later = { delayMs, run ->
        scope.launch {
            delay(delayMs)
            run()
        }
    },
    // Android Auto reads the platform session, which follows the notification controller, not the
    // car's own controller. The phone screens of this app use their own controller and are left alone.
    showError = { caller, error -> setPlaybackException(mediaNotificationControllerInfo ?: caller, error) },
    sendText = { caller, text -> sendError(caller, SessionError(SessionError.ERROR_BAD_VALUE, text)) },
)
