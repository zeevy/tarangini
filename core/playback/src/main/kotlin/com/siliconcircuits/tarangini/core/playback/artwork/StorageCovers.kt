/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.artwork

import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.domain.storage.StorageEntry
import com.siliconcircuits.tarangini.core.domain.storage.StorageSource
import com.siliconcircuits.tarangini.core.domain.storage.StorageSources
import com.siliconcircuits.tarangini.core.playback.di.StreamIoDispatcher
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Finds the cover of a song of a cloud storage source, for [ArtworkProvider]. The order is:
 *
 * 1. a picture file in the folder of the song (`cover.jpg`, `folder.jpg`, `front.jpg`, any case),
 *    which one read per album folder serves for every song in it;
 * 2. else the picture inside the song file, read with a few ranges of the file;
 * 3. else nothing, and the screen shows the letter tile.
 *
 * A found picture is scaled and saved in [CoverCache], so a second ask for the same folder or song
 * never reads the storage. A look that found nothing is saved too, for a day. A read that failed is
 * not saved: it only stops all reads for [PAUSE_MS], so a storage that is down is not hit once per
 * row. With no network nothing is read at all.
 *
 * At most [PARALLEL] reads run at once, and two asks for the same folder wait for one read. Nothing
 * is read in advance: a cover is looked for when a screen, the notification or the car asks for it.
 * A path or an address of the storage is never logged.
 */
@Singleton
internal class StorageCovers @Inject constructor(
    private val sources: StorageSources,
    private val cache: CoverCache,
    private val online: Online,
    private val scaler: PictureScaler,
    @param:StreamIoDispatcher private val io: CoroutineDispatcher,
) {
    private val scope = CoroutineScope(SupervisorJob() + io)
    private val reads = Semaphore(PARALLEL)
    private val locks = Array(LOCKS) { Mutex() }

    @Volatile
    private var pausedUntilMs = 0L

    /**
     * The cover of the song at [address] as a file, or null when it has none now. This waits for the
     * storage, so it is for a thread of a content provider, not for the main thread.
     */
    fun coverBlocking(address: StorageAddress): File? {
        val answer = CompletableFuture<File?>()
        scope.launch {
            try {
                answer.complete(coverOf(address))
            } catch (failure: CancellationException) {
                answer.cancel(false)
                throw failure
            } catch (@Suppress("TooGenericExceptionCaught") failure: Exception) {
                // A storage source module can fail in any way; the screen then shows the tile.
                answer.completeExceptionally(failure)
            }
        }
        return try {
            answer.get(WAIT_SECONDS, TimeUnit.SECONDS)
        } catch (_: ExecutionException) {
            null
        } catch (_: TimeoutException) {
            answer.cancel(true)
            null
        }
    }

    /** The cover of the song at [address] as a file, or null when it has none now. */
    suspend fun coverOf(address: StorageAddress): File? {
        val source = sources.byId(address.sourceId)
        // Only the source knows the form of its paths. With no source only the saved cover of the song is left.
        val folder = source?.parentOf(address.path) ?: address.path
        val folderKey = "folder|${address.sourceId}|$folder"
        val songKey = "song|${address.sourceId}|${address.path}"
        val saved = cache.get(folderKey) ?: cache.get(songKey)
        val settled = saved != null || (cache.isMissing(folderKey) && cache.isMissing(songKey))
        return when {
            saved != null -> saved
            settled || source == null || !online.isOnline() || paused() -> null
            else -> lookUp(source, address, CoverKeys(folder, folderKey, songKey))
        }
    }

    private suspend fun lookUp(source: StorageSource, address: StorageAddress, keys: CoverKeys): File? {
        val (folder, folderKey, songKey) = keys
        // One folder at a time: the next ask for it finds the saved picture or the saved "none".
        return locks[Math.floorMod(folderKey.hashCode(), LOCKS)].withLock {
            // Another ask may have finished while this one waited.
            cache.get(folderKey) ?: cache.get(songKey) ?: reads.withPermit {
                try {
                    withContext(io) {
                        folderCover(source, folder, folderKey) ?: embedded(source, address.path, songKey)
                    }
                } catch (failure: CancellationException) {
                    throw failure
                } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") failure: Exception) {
                    // The storage did not answer. Reading stops for a short time, and nothing is saved.
                    pausedUntilMs = System.currentTimeMillis() + PAUSE_MS
                    null
                }
            }
        }
    }

    private fun paused() = System.currentTimeMillis() < pausedUntilMs

    /** The folder of a song as its source names it, and the cache keys of the folder and of the song. */
    private data class CoverKeys(val folder: String, val folderKey: String, val songKey: String)

    private suspend fun folderCover(source: StorageSource, folder: String, key: String): File? {
        if (cache.isMissing(key)) return null
        val entry = source.list(folder).firstOrNull { !it.isFolder && it.name.lowercase() in COVER_NAMES }
        val picture = entry?.let { readPicture(source, it) }?.let(scaler::scale)
        return picture?.let { cache.put(key, it) } ?: run {
            cache.putMissing(key)
            null
        }
    }

    private fun embedded(source: StorageSource, path: String, key: String): File? {
        if (cache.isMissing(key)) return null
        val picture = source.embeddedPicture(path)?.let(scaler::scale)
        return picture?.let { cache.put(key, it) } ?: run {
            cache.putMissing(key)
            null
        }
    }

    /** The bytes of a picture file, or null when it is gone or larger than [MAX_PICTURE_BYTES]. */
    private fun readPicture(source: StorageSource, entry: StorageEntry): ByteArray? {
        if ((entry.sizeBytes ?: 0L) > MAX_PICTURE_BYTES) return null
        return try {
            source.open(entry.path).use { file ->
                file.readAtMost(MAX_PICTURE_BYTES + 1).takeIf { it.size <= MAX_PICTURE_BYTES }
            }
        } catch (_: FileNotFoundException) {
            null
        }
    }

    // InputStream.readNBytes needs Android 13.
    private fun InputStream.readAtMost(count: Int): ByteArray {
        val bytes = ByteArray(count)
        var filled = 0
        while (filled < count) {
            val read = read(bytes, filled, count - filled)
            if (read < 0) break
            filled += read
        }
        return bytes.copyOf(filled)
    }

    private companion object {
        /** The picture file names of an album folder, lower case. */
        val COVER_NAMES = setOf("cover.jpg", "folder.jpg", "front.jpg")
        const val PARALLEL = 3
        const val LOCKS = 16
        const val PAUSE_MS = 30_000L
        const val WAIT_SECONDS = 20L
    }
}
