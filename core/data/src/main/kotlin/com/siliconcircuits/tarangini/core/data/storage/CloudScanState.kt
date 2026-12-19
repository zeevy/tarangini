/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.storage

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.siliconcircuits.tarangini.core.data.settings.SettingsKeys
import com.siliconcircuits.tarangini.core.domain.storage.StorageProblem
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * What the app remembers about the last scan of each storage source: when it ran, the
 * [ListingFingerprint] of the files it listed, and the [StorageProblem] that stopped its listing.
 * It lives in the settings store, with a few plain keys for each source id. Plain keys are simpler
 * than one JSON value, and a change of one source never rewrites the values of the others.
 */
internal class CloudScanState @Inject constructor(private val settings: DataStore<Preferences>) {
    /** The fingerprint saved for [sourceId], or null for none. */
    suspend fun print(sourceId: String): String? = settings.data.first()[SettingsKeys.cloudScanPrint(sourceId)]

    /** The time of the last scan that read [sourceId], or null. It stays while a new scan runs. */
    suspend fun lastScan(sourceId: String): Long? = settings.data.first()[SettingsKeys.lastScan(sourceId)]

    /** Saves [now] as the time of a scan that read [sourceId]. */
    suspend fun markScanned(sourceId: String, now: Long) {
        settings.edit { it[SettingsKeys.lastScan(sourceId)] = now }
    }

    /** True when [sourceId] was scanned less than [DUE_AFTER_MS] before [now]. */
    suspend fun isFresh(sourceId: String, now: Long): Boolean {
        val last = settings.data.first()[SettingsKeys.cloudScanTime(sourceId)] ?: return false
        return now - last in 0 until DUE_AFTER_MS
    }

    /** Saves the time of a good scan of [sourceId] and the [print] of its listing. */
    suspend fun save(sourceId: String, now: Long, print: String) {
        settings.edit {
            it[SettingsKeys.cloudScanTime(sourceId)] = now
            it[SettingsKeys.cloudScanPrint(sourceId)] = print
        }
    }

    /**
     * Removes the time and the fingerprint of [sourceId], before a scan that may stop half way or
     * that did not bring in everything, so the next scan looks again.
     */
    suspend fun forget(sourceId: String) {
        settings.edit {
            it.remove(SettingsKeys.cloudScanTime(sourceId))
            it.remove(SettingsKeys.cloudScanPrint(sourceId))
        }
    }

    /** Why the last listing of [sourceId] was refused, or null when it was not or only the network failed. */
    suspend fun problem(sourceId: String): StorageProblem? =
        settings.data.first()[SettingsKeys.cloudScanProblem(sourceId)]
            ?.let { name -> StorageProblem.entries.firstOrNull { it.name == name } }

    /** Saves [problem] as the reason the listing of [sourceId] was refused, or clears it for null. */
    suspend fun saveProblem(sourceId: String, problem: StorageProblem?) {
        settings.edit {
            if (problem == null) {
                it.remove(SettingsKeys.cloudScanProblem(sourceId))
            } else {
                it[SettingsKeys.cloudScanProblem(sourceId)] = problem.name
            }
        }
    }

    companion object {
        /** A source scanned less than 6 hours ago is not listed again unless the scan is forced. */
        const val DUE_AFTER_MS = 6L * 60 * 60 * 1000
    }
}
