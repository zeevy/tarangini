/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.session

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import com.siliconcircuits.tarangini.core.domain.library.SongLookup
import com.siliconcircuits.tarangini.core.domain.repository.FavouriteRepository
import com.siliconcircuits.tarangini.core.playback.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job

/** The heart button of the session, with its texts from [context]. */
internal fun favouriteButton(
    context: Context,
    scope: CoroutineScope,
    favourites: FavouriteRepository,
    songs: SongLookup,
) = FavouriteButton(scope, favourites, songs) { isFavourite ->
    context.getString(if (isFavourite) R.string.car_remove_favourite else R.string.car_add_favourite)
}

/**
 * Puts the heart, shuffle and repeat buttons next to the player buttons and keeps them in step with
 * the song that plays and with the player. The returned job ends the watching of the heart.
 */
// The buttons of a session are API of Media3 that may still change.
@OptIn(UnstableApi::class)
internal fun MediaSession.showButtons(
    context: Context,
    callback: PlaybackSessionCallback,
    button: FavouriteButton,
): Job {
    callback.favourite = button
    button.nowPlaying(player.currentMediaItem?.mediaId)
    player.addListener(
        object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) =
                button.nowPlaying(mediaItem?.mediaId)
        },
    )
    val buttons = SessionButtons(player, modeLabels(context), ::setMediaButtonPreferences)
    callback.buttons = buttons
    player.addListener(buttons)
    return button.start(buttons::heart)
}
