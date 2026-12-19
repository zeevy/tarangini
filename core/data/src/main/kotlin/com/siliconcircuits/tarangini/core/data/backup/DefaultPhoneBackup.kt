/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.backup

import android.content.Context
import com.siliconcircuits.tarangini.core.data.di.ApplicationScope
import com.siliconcircuits.tarangini.core.data.di.IoDispatcher
import com.siliconcircuits.tarangini.core.domain.backup.BackupRestore
import com.siliconcircuits.tarangini.core.domain.backup.PhoneBackup
import com.siliconcircuits.tarangini.core.domain.library.LibraryScanner
import com.siliconcircuits.tarangini.core.domain.library.ScanOutcome
import com.siliconcircuits.tarangini.core.domain.library.ScanState
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The one file that the data extraction rules of the app let Android copy.
 *
 * A second file, which Android never copies, says that the copy was written by this install. A copy
 * without it was put back by Android: nothing is written over it before it is restored, or a new
 * install with an empty library would replace the good backup with nothing.
 */
@Singleton
internal class DefaultPhoneBackup @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val copies: BackupCopy,
    private val scanner: LibraryScanner,
    @param:ApplicationScope private val scope: CoroutineScope,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) : PhoneBackup {
    private val lock = Mutex()
    private val copy get() = File(context.filesDir, "phone-backup/backup.json")
    private val ours get() = File(context.noBackupFilesDir, "phone-backup-is-ours")
    private val waiting get() = File(context.noBackupFilesDir, "phone-backup-waiting.json")
    private var failures = 0

    override fun start() {
        scope.launch {
            scanner.state.collect { state ->
                if (state is ScanState.Finished && state.outcome is ScanOutcome.Success) afterScan()
            }
        }
    }

    override fun saveSoon() {
        scope.launch { quietly { lock.withLock { if (ours.exists()) write() } } }
    }

    private suspend fun afterScan() {
        var restored = false
        quietly {
            lock.withLock {
                if (copy.exists() && !ours.exists()) {
                    restored = restore()
                } else {
                    if (waiting.exists()) keepWaiting(copies.addWaiting(waiting.readText()))
                    write()
                    ours.createNewFile()
                }
            }
        }
        // The settings of the copy can hide or show songs.
        if (restored) quietly { scanner.scan() }
    }

    /** True when the copy Android put back was restored. */
    private suspend fun restore(): Boolean {
        val restored = if (copy.length() > BackupFormat.MAX_BYTES) {
            RestoredCopy(BackupRestore.TooLarge)
        } else {
            runCatching { copies.restore(withContext(io) { copy.readText() }) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrDefault(RestoredCopy(BackupRestore.Failed))
        }
        when (restored.result) {
            is BackupRestore.Done -> {
                // Saved first: without it the next copy would not name what was not found.
                keepWaiting(restored.waiting)
                ours.createNewFile()
            }

            // A file that will never be read is replaced by a good one.
            BackupRestore.NotABackup, BackupRestore.TooLarge -> startOver()

            // One that keeps failing must not stop every later copy. It is kept beside the new one.
            BackupRestore.Failed -> if (++failures >= TRIES) {
                copy.copyTo(File(copy.parentFile, "backup.old.json"), overwrite = true)
                startOver()
            }

            // Tried again after the next scan. A newer app can read a newer copy.
            BackupRestore.NoLibrary, BackupRestore.NewerVersion -> Unit
        }
        return restored.result is BackupRestore.Done
    }

    private suspend fun startOver() {
        ours.createNewFile()
        write()
    }

    private fun keepWaiting(text: String?) {
        if (text == null) waiting.delete() else replace(waiting, text)
    }

    private suspend fun write() {
        val text = copies.text(waiting.takeIf { it.exists() }?.readText())
        if (text.encodeToByteArray().size > BackupFormat.MAX_BYTES) return
        withContext(io) { replace(copy, text) }
    }

    /** Through a second file, so a file is never left half written and Android never takes such a one. */
    private fun replace(file: File, text: String) {
        val next = File(file.parentFile, "${file.name}.next")
        next.parentFile?.mkdirs()
        next.writeText(text)
        next.renameTo(file)
    }

    /** A backup that could not be copied must never end the app. */
    private suspend fun quietly(work: suspend () -> Unit) {
        runCatching { work() }.onFailure { if (it is CancellationException) throw it }
    }

    private companion object {
        const val TRIES = 5
    }
}
