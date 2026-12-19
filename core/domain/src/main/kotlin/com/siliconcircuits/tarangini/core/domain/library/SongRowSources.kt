/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.library

import com.siliconcircuits.tarangini.core.domain.download.SongDownloads
import com.siliconcircuits.tarangini.core.domain.network.NetworkState
import com.siliconcircuits.tarangini.core.domain.repository.PlayHistory

/**
 * What the rows and the menus of the songs read besides the lists. The builders of the row actions take
 * it as one, so their constructors stay short.
 */
class SongRowSources(val downloads: SongDownloads, val history: PlayHistory, val network: NetworkState)
