/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.scan

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.siliconcircuits.tarangini.core.data.common.TimeSource
import com.siliconcircuits.tarangini.core.data.di.IoDispatcher
import com.siliconcircuits.tarangini.core.data.local.entity.SongSource
import com.siliconcircuits.tarangini.core.data.settings.SettingsKeys
import com.siliconcircuits.tarangini.core.data.storage.StorageScan
import com.siliconcircuits.tarangini.core.domain.hook.CrashReporter
import com.siliconcircuits.tarangini.core.domain.hook.ReportedProblem
import com.siliconcircuits.tarangini.core.domain.library.LibraryScanner
import com.siliconcircuits.tarangini.core.domain.library.LibraryStats
import com.siliconcircuits.tarangini.core.domain.library.ScanFailure
import com.siliconcircuits.tarangini.core.domain.library.ScanOutcome
import com.siliconcircuits.tarangini.core.domain.library.ScanReason
import com.siliconcircuits.tarangini.core.domain.library.ScanState
import com.siliconcircuits.tarangini.core.domain.library.ScanSummary
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Brings the library in step with the audio files of the phone.
 *
 * A scan reads the whole file list once, compares it with the stored songs
 * and writes only the difference. A scan with nothing new writes nothing.
 *
 * A song whose file is gone is not removed at once. It is marked and leaves
 * the lists, and its favourite and playlist places stay for [KEEP_MISSING_MS],
 * so a memory card that is put back loses nothing. After that time the song
 * is removed for good.
 */
@Singleton
internal class DefaultLibraryScanner @Inject constructor(
    private val source: AudioFileSource,
    private val storage: StorageScan,
    private val settings: DataStore<Preferences>,
    private val time: TimeSource,
    @IoDispatcher private val io: CoroutineDispatcher,
    private val crashes: CrashReporter,
) : LibraryScanner {
    // One writer for the phone's songs and the storage songs, so both follow the same rules.
    private val writer = storage.writer
    private val library = writer.library

    private val scanState = MutableStateFlow<ScanState>(ScanState.Idle)
    override val state: StateFlow<ScanState> = scanState.asStateFlow()

    /** Two scans at once would both add the same new file. */
    private val oneScan = Mutex()

    // Only read and written inside a scan, so the lock of the scan guards it.
    private var failureReported = false

    override suspend fun scan(reason: ScanReason): ScanOutcome {
        val finished = oneScan.withLock {
            scanState.value = ScanState.Running(done = 0, total = 0)
            var outcome: ScanOutcome? = null
            try {
                outcome = runScan(reason)
                if (outcome is ScanOutcome.Success) {
                    settings.edit { it[SettingsKeys.lastScan(LibraryStats.PHONE)] = time.nowMs() }
                }
                outcome
            } finally {
                // A scan that was cancelled or failed with an error must not leave "running" behind.
                scanState.value = outcome?.let { ScanState.Finished(it) } ?: ScanState.Idle
            }
        }
        // Outside the lock and in a job of their own, so a slow copy holds up no scan.
        if (reason != ScanReason.PHONE_ONLY) storage.copyArtistPhotos()
        return finished
    }

    private suspend fun runScan(reason: ScanReason): ScanOutcome {
        if (!source.hasPermission()) return ScanOutcome.Failure(ScanFailure.NO_PERMISSION)
        val local = runLocalScan(force = reason == ScanReason.EVERYTHING)
        // The songs of the other storage sources come after the phone's, which are the quicker part.
        val now = time.nowMs()
        val fromStorage = if (reason == ScanReason.PHONE_ONLY) {
            null
        } else {
            storage.scan(
                now,
                expiredBefore = now - KEEP_MISSING_MS,
                force = reason == ScanReason.EVERYTHING,
                progress = ::showProgress,
            )
        }
        return if (local is ScanOutcome.Success && fromStorage != null) {
            ScanOutcome.Success(local.summary + fromStorage)
        } else {
            local
        }
    }

    private fun showProgress(done: Int, total: Int) {
        scanState.value = ScanState.Running(done = done, total = total)
    }

    private suspend fun runLocalScan(force: Boolean): ScanOutcome {
        val filter = filterFromSettings()
        // Read before the file list: a change during the read then makes the next scan read again.
        val generation = withContext(io) { source.generation() }
        val stamp = generation?.let { "$SCAN_FORMAT|$it|${filter.stamp()}" }
        if (!force && stamp != null && stamp == settings.data.first()[SettingsKeys.PHONE_SCAN_STAMP]) {
            // Nothing changed on the phone and the settings are the same: the stored songs are right.
            // Nothing was compared, so the summary counts no file.
            failureReported = false
            return ScanOutcome.Success(ScanSummary(added = 0, updated = 0, removed = 0, unchanged = 0))
        }
        val files = withContext(io) { source.files() }
        // No answer is never read as "all files are gone".
        return if (files == null) {
            // A missing permission is the choice of the person. This one is a fault of the phone.
            // It is reported once, not at every rescan while the storage is away.
            if (!failureReported) crashes.report(ReportedProblem.SCAN_FAILED, ScanFailure.STORAGE_UNAVAILABLE.name)
            failureReported = true
            ScanOutcome.Failure(ScanFailure.STORAGE_UNAVAILABLE)
        } else {
            failureReported = false
            val summary = bringInStep(files, filter)
            // Saved only after the write is done, so a scan that stops half way is repeated.
            settings.edit {
                if (stamp ==
                    null
                ) {
                    it.remove(SettingsKeys.PHONE_SCAN_STAMP)
                } else {
                    it[SettingsKeys.PHONE_SCAN_STAMP] = stamp
                }
            }
            ScanOutcome.Success(summary)
        }
    }

    /** The settings that decide which files are in the library, as one text. */
    private fun ScanFilter.stamp(): String = "$minTrackMs|${includedFolders.sorted()}|${excludedFolders.sorted()}"

    /** Writes the difference between the stored songs and [files], and says what changed. */
    private suspend fun bringInStep(files: List<AudioFile>, filter: ScanFilter): ScanSummary {
        val now = time.nowMs()
        val plan = planScan(
            stored = library.songKeys(SongSource.LOCAL),
            found = files.filter(filter::accepts),
            hiddenFiles = files.filter(filter::hides),
            expiredBefore = now - KEEP_MISSING_MS,
        )
        if (!plan.isEmpty) writer.write(plan, now, SongSource.LOCAL, ::showProgress)
        return ScanSummary(
            added = plan.added.size,
            updated = plan.updated.size + plan.refiled.size,
            removed = plan.gone.size + plan.hidden.size,
            unchanged = plan.unchanged,
        )
    }

    private suspend fun filterFromSettings(): ScanFilter {
        val saved = settings.data.first()
        return ScanFilter(
            minTrackMs = (saved[SettingsKeys.MIN_TRACK_SECONDS] ?: 0) * MS_PER_SECOND,
            includedFolders = saved[SettingsKeys.INCLUDED_FOLDERS].orEmpty(),
            excludedFolders = saved[SettingsKeys.EXCLUDED_FOLDERS].orEmpty(),
        )
    }

    private operator fun ScanSummary.plus(other: ScanSummary) = ScanSummary(
        added = added + other.added,
        updated = updated + other.updated,
        removed = removed + other.removed,
        unchanged = unchanged + other.unchanged,
    )

    private companion object {
        const val MS_PER_SECOND = 1000L

        /**
         * Part of the saved stamp. Raise it when a new version of the app has to read every file again,
         * for example when the scan starts to save a new field for songs that are already stored.
         */
        const val SCAN_FORMAT = 1

        /** How long a song whose file is gone keeps its row: 30 days. */
        const val KEEP_MISSING_MS = 30L * 24 * 60 * 60 * 1000
    }
}
