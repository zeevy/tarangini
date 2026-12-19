/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.stats

/**
 * Everything the Your stats screen shows. The numbers stay on the phone.
 *
 * @property listening the time heard and the plays
 * @property data the bytes read from a cloud storage
 * @property storage the space the app uses for songs
 * @property library what the library holds
 * @property tops the songs, artists, albums and genres played most
 */
data class StatsReport(
    val listening: ListeningTotals,
    val data: DataTotals,
    val storage: StorageTotals,
    val library: LibraryTotals,
    val tops: Tops,
)

/**
 * The time heard. Time counts only while sound plays, and for one song at most its length.
 *
 * @property lifetimeMs all the time heard since the counters were last cleared
 * @property monthMs the time heard since the 1st of this month, in local time
 * @property songsPlayed the plays that were counted, all time
 * @property monthSongsPlayed the plays that were counted this month
 * @property averageDayMs the time heard in a day, from the first day with sound to today
 * @property longestStreakDays the most days in a row with sound
 * @property carMs the part of [lifetimeMs] heard while Android Auto was connected
 * @property phoneMs the rest of [lifetimeMs]
 */
data class ListeningTotals(
    val lifetimeMs: Long = 0,
    val monthMs: Long = 0,
    val songsPlayed: Int = 0,
    val monthSongsPlayed: Int = 0,
    val averageDayMs: Long = 0,
    val longestStreakDays: Int = 0,
    val carMs: Long = 0,
    val phoneMs: Long = 0,
)

/** The bytes read over the network, on Wi-Fi and on mobile data. */
data class DataUse(val wifiBytes: Long = 0, val mobileBytes: Long = 0) {
    /** Both together. */
    val totalBytes: Long get() = wifiBytes + mobileBytes
}

/**
 * The bytes read from a cloud storage to play songs ([streamed]) and to download them ([downloaded]),
 * since the counters were last cleared and since the 1st of this month.
 */
data class DataTotals(
    val streamedLifetime: DataUse = DataUse(),
    val streamedMonth: DataUse = DataUse(),
    val downloadedLifetime: DataUse = DataUse(),
    val downloadedMonth: DataUse = DataUse(),
)

/** The space used on the phone: the downloaded songs and the songs kept after they were heard. */
data class StorageTotals(val downloadBytes: Long = 0, val keptBytes: Long = 0)

/** What the library holds. Songs whose file is gone are not counted. */
data class LibraryTotals(
    val songs: Int = 0,
    val albums: Int = 0,
    val artists: Int = 0,
    val genres: Int = 0,
    val playlists: Int = 0,
    val favourites: Int = 0,
    val phoneSongs: Int = 0,
    val cloudSongs: Int = 0,
    val totalMs: Long = 0,
    val totalBytes: Long = 0,
    val neverPlayed: Int = 0,
)

/** One name in a top list, with its plays. */
data class TopItem(val name: String, val plays: Int)

/** The most played songs, artists, albums and genres, the most played first. */
data class Tops(
    val songs: List<TopItem> = emptyList(),
    val artists: List<TopItem> = emptyList(),
    val albums: List<TopItem> = emptyList(),
    val genres: List<TopItem> = emptyList(),
)
