/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.model

/**
 * How often one song was heard. The history can be cleared, and the count then starts again.
 *
 * @property count the plays counted, 0 for a song never played
 * @property lastPlayedAt when the last play was counted, in milliseconds since 1970 UTC; null when never
 */
data class SongPlays(val count: Int = 0, val lastPlayedAt: Long? = null)
