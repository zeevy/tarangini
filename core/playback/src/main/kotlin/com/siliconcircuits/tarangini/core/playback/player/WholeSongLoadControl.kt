/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.upstream.Allocator
import com.siliconcircuits.tarangini.core.playback.source.isStorageAddress

/**
 * Decides how far ahead the player reads. It keeps the default rule of Media3 (about 50 seconds
 * ahead) and adds one: once a cloud song has played [WHOLE_AFTER_US], the rest of it is read in one
 * stream. Each new read of a cloud file is a request that costs a fee, and a seek inside the read
 * part then needs no request at all. A song skipped in its first seconds is read no further than
 * before, and phone files keep the default rule.
 *
 * The played sound of the last [BACK_BUFFER_MS] stays in memory for every song, so a seek back
 * reads nothing again. Media3 sets it once per player, not per song. Time goes before size in the
 * default rule, so that kept sound never stops the reading ahead.
 *
 * @param inner the default rule
 * @param readsWhole true for an item whose rest is read in one go once it played long enough
 * @param maxBytes the memory all read sound may take before the default rule decides alone
 */
// The load control is API that Media3 may still change.
@OptIn(UnstableApi::class)
internal class WholeSongLoadControl(
    private val inner: LoadControl = defaultRule(),
    private val readsWhole: (MediaItem) -> Boolean = { it.localConfiguration?.uri?.isStorageAddress() == true },
    private val maxBytes: Long = MAX_BYTES,
) : LoadControl {
    private val items = PeriodItems()

    /**
     * The position is that of the song being read. It is past [WHOLE_AFTER_US] only while that song
     * is the one that plays, so the next song in the queue is never read whole before it is heard.
     */
    override fun shouldContinueLoading(parameters: LoadControl.Parameters): Boolean =
        inner.shouldContinueLoading(parameters) || (
            parameters.playbackPositionUs >= WHOLE_AFTER_US &&
                inner.getAllocator(parameters.playerId).totalBytesAllocated < maxBytes &&
                items.itemOf(parameters.timeline, parameters.mediaPeriodId.periodUid)?.let(readsWhole) == true
            )

    // Kotlin does not hand on the default methods of a Java interface, and those of Media3 throw.
    override fun getAllocator(playerId: PlayerId): Allocator = inner.getAllocator(playerId)

    override fun onPrepared(playerId: PlayerId) = inner.onPrepared(playerId)

    override fun onTracksSelected(
        parameters: LoadControl.Parameters,
        trackGroups: TrackGroupArray,
        trackSelections: Array<out ExoTrackSelection?>,
    ) = inner.onTracksSelected(parameters, trackGroups, trackSelections)

    override fun onStopped(playerId: PlayerId) = inner.onStopped(playerId)

    override fun onReleased(playerId: PlayerId) = inner.onReleased(playerId)

    override fun getBackBufferDurationUs(playerId: PlayerId): Long = inner.getBackBufferDurationUs(playerId)

    override fun retainBackBufferFromKeyframe(playerId: PlayerId): Boolean =
        inner.retainBackBufferFromKeyframe(playerId)

    override fun shouldStartPlayback(parameters: LoadControl.Parameters): Boolean =
        inner.shouldStartPlayback(parameters)

    override fun shouldContinuePreloading(
        playerId: PlayerId,
        timeline: Timeline,
        mediaPeriodId: MediaSource.MediaPeriodId,
        bufferedDurationUs: Long,
    ): Boolean = inner.shouldContinuePreloading(playerId, timeline, mediaPeriodId, bufferedDurationUs)

    companion object {
        /** How long a song plays before its rest is read in one go: 30 seconds. */
        const val WHOLE_AFTER_US = 30_000_000L

        /** How much played sound stays in memory: 2 minutes, about 5 MB of a 320 kbps song. */
        const val BACK_BUFFER_MS = 120_000

        /** 48 MB holds a 10 minute song at 320 kbps with its kept part, and most FLAC songs. */
        const val MAX_BYTES = 48L * 1024 * 1024

        /** The default rule of Media3 with the back buffer and time before size. */
        fun defaultRule(): LoadControl = DefaultLoadControl.Builder()
            .setBackBuffer(BACK_BUFFER_MS, false)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
    }
}

/**
 * Finds the item of a period. The player asks many times a second on its own thread, so the
 * period and window objects are used again on each call.
 */
private class PeriodItems {
    private val period = Timeline.Period()
    private val window = Timeline.Window()

    /** The item of the period with [periodUid], or null when the timeline has no such period. */
    fun itemOf(timeline: Timeline, periodUid: Any): MediaItem? {
        val periodIndex = timeline.getIndexOfPeriod(periodUid)
        if (periodIndex == C.INDEX_UNSET) return null
        return timeline.getWindow(timeline.getPeriod(periodIndex, period).windowIndex, window).mediaItem
    }
}
