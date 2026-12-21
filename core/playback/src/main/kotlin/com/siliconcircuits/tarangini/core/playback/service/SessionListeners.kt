/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.service

import androidx.media3.common.Player
import com.siliconcircuits.tarangini.core.domain.playback.PlayCountTime
import com.siliconcircuits.tarangini.core.playback.diagnostics.usageListeners
import com.siliconcircuits.tarangini.core.playback.player.LastSound
import com.siliconcircuits.tarangini.core.playback.player.ListenedStores
import com.siliconcircuits.tarangini.core.playback.player.SkipSilentEnd
import com.siliconcircuits.tarangini.core.playback.player.keepHeardSongs
import com.siliconcircuits.tarangini.core.playback.player.listenedTime
import com.siliconcircuits.tarangini.core.playback.player.playCounter
import com.siliconcircuits.tarangini.core.playback.session.CarWithController
import com.siliconcircuits.tarangini.core.playback.stream.StreamFailover
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

/**
 * The listeners of the player that count a play, keep a heard song, follow a stream and a silent end,
 * and write the usage log and the time heard.
 */
internal fun PlaybackService.Dependencies.sessionListeners(
    player: Player,
    sound: LastSound,
    car: CarWithController,
): List<Player.Listener> = listOf(
    playCounter(player, playbackScope(), songLookup(), playHistory(), neededPlayTime()),
    keepHeardSongs(player, keptSongs(), playbackScope()),
    StreamFailover(player, stationStreams(), playbackScope()),
    SkipSilentEnd(player, sound, playbackScope()),
    listenedTime(player, playbackScope(), ListenedStores(songLookup(), playHistory(), ::dataCounter)) {
        car.projecting
    },
) + usageListeners()

/** The picked play count time, read from the settings as it changes. */
private fun PlaybackService.Dependencies.neededPlayTime(): () -> PlayCountTime {
    val time = playCountSettings().playCountTime()
        .stateIn(playbackScope(), SharingStarted.Eagerly, PlayCountTime.DEFAULT)
    return { time.value }
}
