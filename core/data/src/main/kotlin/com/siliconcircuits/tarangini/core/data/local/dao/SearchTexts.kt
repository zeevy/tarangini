/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local.dao

/** The three texts of a song that the search table holds: its title, its artist and its album. */
internal data class SearchTexts(val title: String, val artist: String, val album: String)
