/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.backup

import com.siliconcircuits.tarangini.core.domain.backup.BackupRestore
import com.siliconcircuits.tarangini.core.domain.library.ScanFailure
import com.siliconcircuits.tarangini.core.domain.library.ScanOutcome
import com.siliconcircuits.tarangini.core.domain.library.ScanState
import com.siliconcircuits.tarangini.core.domain.library.ScanSummary
import com.siliconcircuits.tarangini.core.testing.library.FakeLibraryScanner
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class DefaultPhoneBackupTest {
    private val context = RuntimeEnvironment.getApplication()
    private val copies = FakeCopy()
    private val scanner = FakeLibraryScanner()
    private val copy = File(context.filesDir, "phone-backup/backup.json")

    private fun backup() =
        DefaultPhoneBackup(context, copies, scanner, CoroutineScope(Dispatchers.Unconfined), Dispatchers.Unconfined)

    @After
    fun forget() {
        copy.parentFile?.deleteRecursively()
        File(context.noBackupFilesDir, "phone-backup-is-ours").delete()
        File(context.noBackupFilesDir, "phone-backup-waiting.json").delete()
    }

    private fun scanEnds(outcome: ScanOutcome = ScanOutcome.Success(ScanSummary(0, 0, 0, 0))) {
        scanner.state.value = ScanState.Idle
        scanner.state.value = ScanState.Finished(outcome)
    }

    private fun putBackByAndroid(text: String) {
        requireNotNull(copy.parentFile).mkdirs()
        copy.writeText(text)
    }

    @Test
    fun `a scan writes the copy Android keeps`() {
        backup().start()

        scanEnds()

        assertEquals("backup", copy.readText())
    }

    @Test
    fun `a scan that failed writes nothing`() {
        backup().start()

        scanEnds(ScanOutcome.Failure(ScanFailure.NO_PERMISSION))

        assertFalse(copy.exists())
    }

    @Test
    fun `the copy Android put back is restored before anything is written over it`() {
        putBackByAndroid("from Google")
        backup().start()

        scanEnds()

        assertEquals(listOf("restore from Google"), copies.calls)
        assertEquals(1, scanner.scanCount)
        scanEnds()
        assertEquals("backup", copy.readText())
    }

    @Test
    fun `a copy that cannot be restored yet stays as it is`() {
        putBackByAndroid("from Google")
        copies.restored = RestoredCopy(BackupRestore.NoLibrary)
        val backup = backup()
        backup.start()

        scanEnds()
        backup.saveSoon()

        assertEquals("from Google", copy.readText())
    }

    @Test
    fun `a damaged copy is written over`() {
        putBackByAndroid("broken")
        copies.restored = RestoredCopy(BackupRestore.NotABackup)
        backup().start()

        scanEnds()

        assertEquals("backup", copy.readText())
    }

    @Test
    fun `leaving the app writes the copy only after a first scan`() {
        val backup = backup()

        backup.saveSoon()
        assertFalse(copy.exists())
        backup.start()
        scanEnds()
        copies.here = "newer"
        backup.saveSoon()

        assertEquals("newer", copy.readText())
    }

    @Test
    fun `a backup that could not be made keeps the old copy`() {
        val backup = backup()
        backup.start()
        scanEnds()
        copies.problem = IllegalStateException("database gone")

        backup.saveSoon()

        assertEquals("backup", copy.readText())
    }

    @Test
    fun `what was not found stays in the copy until it is added`() {
        putBackByAndroid("from Google")
        copies.restored = RestoredCopy(BackupRestore.Done(0, 0, songsNotFound = 1), waiting = "late song")
        val backup = backup()
        backup.start()

        scanEnds()
        scanEnds()

        assertEquals("backup with late song", copy.readText())
        copies.stillWaiting = null
        scanEnds()
        assertEquals("backup", copy.readText())
    }

    @Test
    fun `a copy that keeps failing to restore is set aside, and new copies are written`() {
        putBackByAndroid("from Google")
        copies.restored = RestoredCopy(BackupRestore.Failed)
        backup().start()

        repeat(5) { scanEnds() }

        assertEquals("backup", copy.readText())
        assertEquals("from Google", File(copy.parentFile, "backup.old.json").readText())
    }

    private class FakeCopy : BackupCopy {
        val calls = mutableListOf<String>()
        var here = "backup"
        var problem: IllegalStateException? = null
        var restored = RestoredCopy(BackupRestore.Done(0, 0, 0))
        var stillWaiting: String? = "late song"

        override suspend fun text(waiting: String?): String {
            problem?.let { throw it }
            return if (waiting == null) here else "$here with $waiting"
        }

        override suspend fun restore(text: String): RestoredCopy {
            calls += "restore $text"
            return restored
        }

        override suspend fun addWaiting(waiting: String) = stillWaiting
    }
}
