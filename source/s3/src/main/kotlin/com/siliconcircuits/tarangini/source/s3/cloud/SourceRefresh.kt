/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3.cloud

import com.siliconcircuits.tarangini.core.domain.download.KeptSongs
import com.siliconcircuits.tarangini.core.domain.library.LibraryScanner
import com.siliconcircuits.tarangini.core.domain.library.ScanReason
import com.siliconcircuits.tarangini.source.s3.S3Io
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Brings the library in step after a cloud connection is added or removed. It outlives the screen
 * that made the change, so closing the screen does not stop it.
 */
@Singleton
internal class SourceRefresh internal constructor(
    private val scanner: LibraryScanner,
    private val kept: KeptSongs,
    private val scope: CoroutineScope,
) {
    @Inject
    constructor(scanner: LibraryScanner, kept: KeptSongs, @S3Io io: CoroutineDispatcher) :
        this(scanner, kept, CoroutineScope(SupervisorJob() + io))

    /** Scans everything after a connection is saved, so its songs show up. */
    fun added(): Job = scope.launch { runCatching { scanner.scan(ScanReason.EVERYTHING) } }

    /**
     * Removes the downloaded songs of the source [sourceId], whose connection is gone, then scans, so
     * its songs leave the library.
     */
    fun removed(sourceId: String): Job = scope.launch {
        runCatching { kept.removeSource(sourceId) }
        runCatching { scanner.scan(ScanReason.EVERYTHING) }
    }
}
