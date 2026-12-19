/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local.dao

import androidx.room3.ColumnInfo

/** A song a search found, before its row is read: its id and the id of its file at the source. */
internal data class SearchHit(val id: Long, @ColumnInfo(name = "source_id") val sourceId: String)
