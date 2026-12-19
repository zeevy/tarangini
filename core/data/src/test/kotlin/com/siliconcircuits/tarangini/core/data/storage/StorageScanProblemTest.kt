/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.storage

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.siliconcircuits.tarangini.core.data.local.testDatabase
import com.siliconcircuits.tarangini.core.data.scan.ScanStore
import com.siliconcircuits.tarangini.core.data.scan.SongWriter
import com.siliconcircuits.tarangini.core.domain.storage.StorageProblem
import com.siliconcircuits.tarangini.core.testing.library.FakeStorageTagReader
import com.siliconcircuits.tarangini.core.testing.storage.FakeStorageSource
import com.siliconcircuits.tarangini.core.testing.storage.storageSourcesOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** What a scan keeps of a source that refuses the key, for Settings. */
@RunWith(RobolectricTestRunner::class)
class StorageScanProblemTest {
    private val database = testDatabase()
    private val library = database.libraryDao()
    private val writer = SongWriter(ScanStore(library, database.genreDao(), database.songArtistDao()))
    private val cloud = FakeStorageSource(id = "s3", name = "My bucket")

    @get:Rule
    val folder = TemporaryFolder()
    private var state: CloudScanState? = null

    @After
    fun closeDatabase() = database.close()

    private fun TestScope.state() = state ?: CloudScanState(
        PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("cloud.preferences_pb") },
    ).also { state = it }

    private suspend fun TestScope.scan() {
        val photos =
            DefaultArtistPhotos(RuntimeEnvironment.getApplication(), this, StandardTestDispatcher(testScheduler))
        StorageScan(
            storageSourcesOf(cloud),
            FakeStorageTagReader(),
            writer,
            state(),
            photos,
            StandardTestDispatcher(testScheduler),
        ).scan(now = NOW, expiredBefore = 0L, force = true) { _, _ -> }
    }

    private suspend fun titles() = library.songsByTitle(limit = 100, offset = 0).map { it.song.title }

    @Test
    fun `a refused key keeps the songs and saves the problem of the source`() = runTest {
        cloud.put("a.mp3")
        scan()
        cloud.problem = StorageProblem.SIGN_IN_NEEDED

        scan()

        assertEquals(listOf("a"), titles())
        assertEquals(StorageProblem.SIGN_IN_NEEDED, state().problem("s3"))
    }

    @Test
    fun `the next good listing clears the problem`() = runTest {
        cloud.put("a.mp3")
        cloud.problem = StorageProblem.NOT_ALLOWED
        scan()
        assertEquals(StorageProblem.NOT_ALLOWED, state().problem("s3"))

        cloud.problem = null
        scan()

        assertNull(state().problem("s3"))
        assertEquals(listOf("a"), titles())
    }

    @Test
    fun `no network neither saves a problem nor clears the one saved`() = runTest {
        cloud.put("a.mp3")
        cloud.failing = true
        scan()
        assertNull(state().problem("s3"))

        cloud.failing = false
        cloud.problem = StorageProblem.SIGN_IN_NEEDED
        scan()
        cloud.problem = null
        cloud.failing = true
        scan()

        assertEquals(StorageProblem.SIGN_IN_NEEDED, state().problem("s3"))
    }

    private companion object {
        const val NOW = 50_000_000_000L
    }
}
