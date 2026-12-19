/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import com.siliconcircuits.tarangini.core.domain.model.Song
import com.siliconcircuits.tarangini.core.domain.model.SongPlays
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * What a row of a song can do, and which songs are favourites.
 *
 * @property onPlay plays the song with its list as the queue
 * @property onPlayNext puts the song right after the one that plays now
 * @property onAddToQueue puts the song at the end of the queue
 * @property favourites the ids of the favourite songs; a row marks itself when its song is among them
 * @property onSetFavourite marks the song as a favourite (true) or takes the mark away
 * @property playlists what "Add to playlist" needs; without it the menu has no such entry
 * @property playing the queue id of the song that plays now, so its row is lit; null when none plays
 * @property downloads what the download entries need; without it no row shows them
 * @property plays reads how often a song was heard, for "Song details"; without it the menu has no such entry
 * @property offline true while the phone has no network; a cloud song that is not downloaded is then dimmed
 */
class SongRowActions(
    val onPlay: (Song) -> Unit,
    val onPlayNext: (Song) -> Unit,
    val onAddToQueue: (Song) -> Unit,
    val favourites: StateFlow<Set<Long>> = MutableStateFlow(emptySet()),
    val onSetFavourite: (Song, Boolean) -> Unit = { _, _ -> },
    val playlists: PlaylistPick? = null,
    val playing: StateFlow<String?> = MutableStateFlow(null),
    val downloads: DownloadPick? = null,
    val plays: (suspend (Song) -> SongPlays)? = null,
    val offline: StateFlow<Boolean> = MutableStateFlow(false),
) {
    /** The same actions, but a tap on a row calls [onPlay]. A playlist uses it to play by place. */
    fun playingWith(onPlay: (Song) -> Unit) = SongRowActions(
        onPlay = onPlay,
        onPlayNext = onPlayNext,
        onAddToQueue = onAddToQueue,
        favourites = favourites,
        onSetFavourite = onSetFavourite,
        playlists = playlists,
        playing = playing,
        downloads = downloads,
        plays = plays,
        offline = offline,
    )
}
