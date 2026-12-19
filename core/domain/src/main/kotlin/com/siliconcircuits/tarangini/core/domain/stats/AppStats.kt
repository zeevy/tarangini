/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.stats

import kotlinx.coroutines.flow.Flow

/** The numbers of the Your stats screen. */
interface AppStats {
    /** The numbers now, and again after every change of the library, the history, the counters and the sizes. */
    fun stats(): Flow<StatsReport>

    /** Forgets the bytes counted for the network, lifetime and month. The listening time stays. */
    suspend fun resetDataCounters()
}

/** What a read from the network was for. */
enum class DataKind { STREAM, DOWNLOAD }

/** Counts the bytes the app reads from a cloud storage. */
interface DataCounter {
    /**
     * Adds [bytes] read for [kind] on the network that is in use now. It returns at once: the sum is
     * written in batches, not once for each read.
     */
    fun add(kind: DataKind, bytes: Long)

    /** Writes the bytes that wait, for example when playback stops. */
    suspend fun flush()
}
