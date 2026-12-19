/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.scan

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.siliconcircuits.tarangini.core.data.local.testDatabase
import com.siliconcircuits.tarangini.core.data.storage.CloudScanState
import com.siliconcircuits.tarangini.core.data.storage.DefaultArtistPhotos
import com.siliconcircuits.tarangini.core.data.storage.StorageScan
import com.siliconcircuits.tarangini.core.domain.library.ScanOutcome
import com.siliconcircuits.tarangini.core.domain.storage.StorageEntry
import com.siliconcircuits.tarangini.core.domain.storage.StorageSource
import com.siliconcircuits.tarangini.core.testing.hook.FakeCrashReporter
import com.siliconcircuits.tarangini.core.testing.library.FakeStorageTagReader
import com.siliconcircuits.tarangini.core.testing.storage.FakeStorageSource
import com.siliconcircuits.tarangini.core.testing.storage.storageSourcesOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ArtistPhotoScanTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val database = testDatabase()

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `a slow copy of artist photos holds up no scan`() = runTest {
        // A flat listing, so the walk of the songs does not list the folder Artists itself.
        val cloud = FakeStorageSource(id = "s3").apply { flat = true }
        cloud.put("a.mp3")
        cloud.put("Artists/Ravi.jpg", byteArrayOf(1))
        val release = CompletableDeferred<Unit>()
        val slow = object : StorageSource by cloud {
            override suspend fun list(folder: String): List<StorageEntry> {
                if (folder == "Artists") release.await()
                return cloud.list(folder)
            }
        }
        val dispatcher = StandardTestDispatcher(testScheduler)
        val photos = DefaultArtistPhotos(RuntimeEnvironment.getApplication(), this, dispatcher)
        val store = ScanStore(database.libraryDao(), database.genreDao(), database.songArtistDao())
        val state = CloudScanState(
            PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("cloud.preferences_pb") },
        )
        val storage =
            StorageScan(storageSourcesOf(slow), FakeStorageTagReader(), SongWriter(store), state, photos, dispatcher)
        val settings =
            PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("settings.preferences_pb") }
        val scanner = DefaultLibraryScanner(
            FakeAudioFileSource(),
            storage,
            settings,
            { 1_000_000L },
            dispatcher,
            FakeCrashReporter(),
        )

        // The copy waits for the release, so a scan that waited for the copy would never end.
        val first = scanner.scan()
        val second = scanner.scan()
        release.complete(Unit)

        assertTrue(first is ScanOutcome.Success && second is ScanOutcome.Success)
        assertEquals(setOf("Ravi"), photos.photos.first { it.isNotEmpty() }.keys)
    }
}
