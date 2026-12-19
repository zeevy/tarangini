/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.local.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/**
 * The sound heard in one day. [day] is the local date as days since 1970 (`LocalDate.toEpochDay`),
 * so a month and a streak are sums and runs over these rows.
 */
@Entity(tableName = "listening_days")
internal data class ListeningDayEntity(
    @PrimaryKey val day: Long,
    @ColumnInfo(name = "listened_ms") val listenedMs: Long,
    @ColumnInfo(name = "car_ms") val carMs: Long,
    @ColumnInfo(name = "songs_played") val songsPlayed: Int,
)

/** The bytes read from the network in one day, for one [kind] (`stream` or `download`) and [network]. */
@Entity(tableName = "data_days", primaryKeys = ["day", "kind", "network"])
internal data class DataDayEntity(val day: Long, val kind: String, val network: String, val bytes: Long)
