/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.kept

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceUtil
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import com.siliconcircuits.tarangini.core.domain.download.DownloadSettings
import com.siliconcircuits.tarangini.core.domain.hook.ReportedProblem
import com.siliconcircuits.tarangini.core.domain.library.SongLookup
import com.siliconcircuits.tarangini.core.domain.model.SongPlays
import com.siliconcircuits.tarangini.core.domain.repository.PlayHistory
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.playback.download.DownloadCache
import com.siliconcircuits.tarangini.core.playback.storage.storageDataSourceFactory
import com.siliconcircuits.tarangini.core.testing.hook.FakeCrashReporter
import com.siliconcircuits.tarangini.core.testing.library.FakePlayHistory
import com.siliconcircuits.tarangini.core.testing.library.FakeSongLookup
import com.siliconcircuits.tarangini.core.testing.library.testSong
import com.siliconcircuits.tarangini.core.testing.settings.FakeDownloadSettings
import com.siliconcircuits.tarangini.core.testing.storage.FakeStorageSource
import com.siliconcircuits.tarangini.core.testing.storage.storageSourcesOf
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

// The data source classes of Media3 are API that may still change.
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class KeptSongsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = RuntimeEnvironment.getApplication()
    private val database = StandaloneDatabaseProvider(context)
    private val kept by lazy { KeptCache({ folder.root.resolve("played") }, { database }) }
    private val downloads by lazy { DownloadCache({ folder.root.resolve("downloads") }, { database }) }
    private val cloud = FakeStorageSource(id = "s3")
    private val other = FakeStorageSource(id = "drive")
    private val songs = FakeSongLookup()
    private val settings = FakeDownloadSettings()

    /** The plays and the time of the last one, for each song id. */
    private val plays = mutableMapOf<Long, SongPlays>()
    private val history = object : PlayHistory by FakePlayHistory() {
        override suspend fun playsOf(songId: Long) = plays[songId] ?: SongPlays()
    }

    private val one = address("one")
    private val two = address("two")
    private val three = address("three")

    private fun address(name: String, source: String = "s3") = StorageAddress(source, "$name.mp3").uri

    private fun bytesOf(uri: String) = ByteArray(SIZE) { (it + uri.length).toByte() }

    /** Puts a song into its cloud storage and into the library, with the plays it has. */
    private fun song(uri: String, id: Long, count: Int = 1, lastPlayed: Long = id, version: String = "$SIZE-1") {
        val file = requireNotNull(StorageAddress.parse(uri))
        (if (file.sourceId == other.id) other else cloud).put(file.path, bytesOf(uri))
        songs.songs = songs.songs.filter { it.mediaUri != uri } + testSong(id).copy(mediaUri = uri)
        songs.versions[uri] = version
        plays[id] = SongPlays(count, lastPlayed)
    }

    private val crashes = FakeCrashReporter()

    private fun TestScope.library(limit: Long = Long.MAX_VALUE, lookup: SongLookup = songs) = DefaultKeptSongs(
        kept,
        KeptLibrary(lookup, history, downloads),
        settings,
        UnconfinedTestDispatcher(testScheduler),
        crashes,
        backgroundScope,
        limit,
    )

    private fun TestScope.player(): DataSource.Factory {
        val io = UnconfinedTestDispatcher(testScheduler)
        val reading = KeptReading(kept, downloads, songs, settings, backgroundScope, io)
        testScheduler.runCurrent()
        return reading.readingThrough(storageDataSourceFactory { storageSourcesOf(cloud, other) })
    }

    private fun DataSource.Factory.read(uri: String, count: Int = SIZE): ByteArray {
        val source = createDataSource()
        try {
            source.open(DataSpec(Uri.parse(uri)))
            val into = ByteArrayOutputStream()
            val buffer = ByteArray(BUFFER)
            while (into.size() < count) {
                val read = source.read(buffer, 0, minOf(BUFFER, count - into.size()))
                if (read < 0) break
                into.write(buffer, 0, read)
            }
            return into.toByteArray()
        } finally {
            source.close()
        }
    }

    private fun held() = kept.keys().map(::addressOf).toSet()

    @Test
    fun `a song heard to its end stays and plays with no network`() = runTest(UnconfinedTestDispatcher()) {
        song(one, 1)
        val library = library()
        val player = player()

        player.read(one)
        library.playEnded(one, heard = true, upNext = emptySet())
        cloud.failing = true

        assertArrayEquals(bytesOf(one), player.read(one))
        assertEquals(SIZE.toLong(), library.usedBytes().first())
    }

    @Test
    fun `a skipped song and a song heard with a part missing do not stay`() = runTest(UnconfinedTestDispatcher()) {
        song(one, 1)
        song(two, 2)
        val library = library()
        val player = player()

        player.read(one)
        library.playEnded(one, heard = false, upNext = emptySet())
        player.read(two, count = BUFFER)
        library.playEnded(two, heard = true, upNext = emptySet())

        assertEquals(emptySet<String>(), held())
        assertEquals(0L, library.usedBytes().first())
    }

    @Test
    fun `the part of the next song read early stays until that song has ended`() = runTest(UnconfinedTestDispatcher()) {
        song(one, 1)
        song(two, 2)
        val library = library()
        val player = player()

        player.read(one)
        player.read(two, count = BUFFER)
        library.playEnded(one, heard = true, upNext = setOf(two))
        val early = held()
        library.playEnded(two, heard = false, upNext = emptySet())

        assertEquals(setOf(one, two), early)
        assertEquals(setOf(one), held())
    }

    @Test
    fun `a kept song stays when it is skipped later`() = runTest(UnconfinedTestDispatcher()) {
        song(one, 1)
        val library = library()
        val player = player()
        player.read(one)
        library.playEnded(one, heard = true, upNext = emptySet())

        library.playEnded(one, heard = false, upNext = emptySet())
        library.tidy()

        assertEquals(setOf(one), held())
    }

    @Test
    fun `a file that changed in the cloud is read from the cloud, and the old copy goes`() =
        runTest(UnconfinedTestDispatcher()) {
            song(one, 1)
            val library = library()
            val player = player()
            player.read(one)
            library.playEnded(one, heard = true, upNext = emptySet())

            song(one, 1, version = "$SIZE-2")
            cloud.failing = true

            assertThrows(IOException::class.java) { player.read(one) }
            library.tidy()
            assertEquals(emptySet<String>(), held())
        }

    @Test
    fun `a song gone from the library is removed`() = runTest(UnconfinedTestDispatcher()) {
        song(one, 1)
        val library = library()
        player().read(one)
        library.playEnded(one, heard = true, upNext = emptySet())

        songs.versions.clear()
        library.tidy()

        assertEquals(emptySet<String>(), held())
    }

    @Test
    fun `over the limit the fewest plays go first, and among equals the one played longest ago`() =
        runTest(UnconfinedTestDispatcher()) {
            song(one, 1, count = 1, lastPlayed = 30)
            song(two, 2, count = 5, lastPlayed = 10)
            song(three, 3, count = 1, lastPlayed = 20)
            val library = library(limit = 2L * SIZE)
            val player = player()

            listOf(one, two, three).forEach {
                player.read(it)
                library.playEnded(it, heard = true, upNext = emptySet())
            }
            val afterThree = held()
            val narrow = library(limit = SIZE.toLong())
            narrow.playEnded(one, heard = false, upNext = emptySet())

            assertEquals(setOf(one, two), afterThree)
            assertEquals(setOf(two), held())
        }

    @Test
    fun `a downloaded song is not copied, and a download drops the kept copy`() = runTest(UnconfinedTestDispatcher()) {
        song(one, 1)
        song(two, 2)
        val library = library()
        val player = player()
        player.read(one)
        library.playEnded(one, heard = true, upNext = emptySet())

        listOf(one, two).forEach(::download)
        player.read(two)
        library.downloaded(one)

        assertEquals(emptySet<String>(), held())
    }

    @Test
    fun `with the switch off nothing is copied, and the copies go`() = runTest(UnconfinedTestDispatcher()) {
        song(one, 1)
        song(two, 2)
        val library = library()
        val player = player()
        player.read(one)
        library.playEnded(one, heard = true, upNext = emptySet())

        settings.setKeepPlayed(false)
        player.read(two)
        library.tidy()

        assertEquals(emptySet<String>(), held())
    }

    @Test
    fun `remove all and the removal of a source take their copies`() = runTest(UnconfinedTestDispatcher()) {
        val far = address("far", source = "drive")
        song(one, 1)
        song(far, 2)
        val library = library()
        val player = player()
        listOf(one, far).forEach {
            player.read(it)
            library.playEnded(it, heard = true, upNext = emptySet())
        }

        library.removeSource("s3")
        val withoutS3 = held()
        library.removeAll()

        assertEquals(setOf(far), withoutS3)
        assertEquals(emptySet<String>(), held())
        assertEquals(0L, library.usedBytes().first())
    }

    @Test
    fun `the limit does not take the copy of the next song or of one a load has open`() =
        runTest(UnconfinedTestDispatcher()) {
            song(one, 1, count = 1)
            song(two, 2, count = 2)
            song(three, 3, count = 9)
            val library = library()
            val player = player()
            listOf(one, two, three).forEach {
                player.read(it)
                library.playEnded(it, heard = true, upNext = emptySet())
            }
            val playing = player.createDataSource()
            playing.open(DataSpec(Uri.parse(one)))

            library(limit = SIZE.toLong()).playEnded(three, heard = false, upNext = setOf(two))
            playing.close()

            assertEquals(setOf(one, two), held())
        }

    @Test
    fun `a library that cannot be read is reported and does not end the app`() = runTest(UnconfinedTestDispatcher()) {
        song(one, 1)
        player().read(one)
        val broken = object : SongLookup by songs {
            override fun fileVersion(mediaUri: String): String? = error("The database is closed")
        }
        val library = library(lookup = broken)

        library.playEnded(one, heard = true, upNext = emptySet())
        library.tidy()

        val report = ReportedProblem.KEEPING_SONG_FAILED to "IllegalStateException"
        assertEquals(listOf(report, report), crashes.reports)
    }

    @Test
    fun `a file replaced in the cloud while partly copied is not mixed into the copy`() =
        runTest(UnconfinedTestDispatcher()) {
            song(one, 1)
            val library = library()
            val player = player()
            player.read(one, count = BUFFER)
            val replaced = ByteArray(SIZE + 5) { 9 }
            cloud.put("one.mp3", replaced)

            player.read(one)
            val dropped = kept.keys().sumOf(kept::sizeOf)
            library.playEnded(one, heard = true, upNext = emptySet())

            assertEquals(0L, dropped)
            assertEquals(emptySet<String>(), held())
            assertArrayEquals(replaced, player.read(one, count = replaced.size))
            assertEquals(emptySet<String>(), held())
        }

    @Test
    fun `a switch turned off by anything, such as a restored backup, removes the copies`() =
        runTest(UnconfinedTestDispatcher()) {
            song(one, 1)
            val library = library()
            player().read(one)
            library.playEnded(one, heard = true, upNext = emptySet())

            settings.setKeepPlayed(false)
            testScheduler.runCurrent()

            assertEquals(emptySet<String>(), held())
        }

    @Test
    fun `the first cloud song after a start is copied, though the setting is not read yet`() {
        song(one, 1)
        val slow = object : DownloadSettings by settings {
            override fun keepPlayed() = flow {
                delay(SLOW_MS)
                emit(true)
            }
        }
        val scope = CoroutineScope(Job())
        val reading = KeptReading(kept, downloads, songs, slow, scope, Dispatchers.IO)

        reading.readingThrough(storageDataSourceFactory { storageSourcesOf(cloud) }).read(one)
        scope.cancel()

        assertEquals(setOf(one), held())
    }

    /** Puts the whole song into the download cache, as the download manager does. */
    private fun download(uri: String) {
        val source = CacheDataSource.Factory()
            .setCache(downloads.cache)
            .setUpstreamDataSourceFactory(storageDataSourceFactory { storageSourcesOf(cloud) })
            .createDataSource()
        source.open(DataSpec(Uri.parse(uri)))
        DataSourceUtil.readToEnd(source)
        source.close()
    }

    private companion object {
        const val SIZE = 400_000
        const val BUFFER = 10_000
        const val SLOW_MS = 200L
    }
}
