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
import androidx.media3.database.DatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.ContentMetadataMutations
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.siliconcircuits.tarangini.core.playback.download.DownloadCache
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** The key of one version of a cloud file: a file that changed in the cloud gets another key. */
internal fun keptKey(mediaUri: String, version: String) = "$mediaUri#$version"

/** The media address a [key] was made of. A version has no `#`, so the last one ends the address. */
internal fun addressOf(key: String) = key.substringBeforeLast('#')

/** The size of the file in the library when [key] was made, or 0 when the source told none. */
internal fun sizeIn(key: String) = key.substringAfterLast('#').substringBefore('-').toLongOrNull() ?: 0L

/**
 * The copies of played cloud songs, apart from the downloads. Media3 allows one cache per folder
 * in a process, so everything that touches the copies uses this one.
 *
 * A song is written here while it streams. It stays only when [keepIfWhole] marked it: an entry
 * with no mark is a copy in progress, or what a skip or a crash left, and the owner removes it.
 * Nothing is removed by the cache itself.
 */
// The cache classes of Media3 are API that may still change.
@OptIn(UnstableApi::class)
@Singleton
internal class KeptCache internal constructor(
    private val folder: () -> File,
    private val databaseOf: () -> DatabaseProvider,
) {
    @Inject
    constructor(@ApplicationContext context: Context, downloads: DownloadCache) : this(
        { File(context.noBackupFilesDir, FOLDER) },
        { downloads.database },
    )

    private val opened = lazy { SimpleCache(folder(), NoOpCacheEvictor(), databaseOf()) }
    private val cache: Cache by opened

    /** The copies the player has open now. */
    val open = OpenCopies()

    /** The keys whose file in the storage is another one now. They stay so until the next scan. */
    val changed: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /**
     * Reads a cloud file through this cache. [keyFor] is asked at each open, on the thread that
     * loads; with a null key the file is read from [storage] alone and nothing is written.
     */
    fun readingThrough(storage: DataSource.Factory, keyFor: (Uri) -> String?): DataSource.Factory {
        // Made at the first read that needs it, so a player of phone files never opens the cache.
        val copying by lazy {
            CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory { SameFileSource(storage.createDataSource(), this) }
                .setCacheWriteDataSinkFactory {
                    val sink = CacheDataSink(cache, CacheDataSink.DEFAULT_FRAGMENT_SIZE)
                    SparingDataSink(sink) { it.key in changed }
                }
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        }
        val unchanged = { uri: Uri -> keyFor(uri)?.takeUnless { it in changed } }
        return DataSource.Factory {
            KeptDataSource(this, storage.createDataSource(), { copying.createDataSource() }, unchanged)
        }
    }

    /** True when the folder holds a part of a song. Read from the folder, so the cache is not opened for it. */
    fun hasFiles(): Boolean = folder().walkTopDown().any { it.isFile && it.name.endsWith(SONG_PART) }

    /** Every song with a copy or a part of one. */
    fun keys(): Set<String> = cache.keys.toSet()

    /** True when the copy of [key] stays. */
    fun isKept(key: String): Boolean = cache.getContentMetadata(key).get(KEPT, 0L) == 1L

    /**
     * Marks [key] to stay when the whole file is here. A file whose size is not the one in its
     * version, or one the storage told as replaced, is not kept. True when it is marked.
     */
    fun keepIfWhole(key: String): Boolean {
        val length = ContentMetadata.getContentLength(cache.getContentMetadata(key))
        val expected = sizeIn(key)
        val sameSize = key !in changed && (expected <= 0 || expected == length)
        val whole = length > 0 && sameSize && cache.isCached(key, 0, length)
        if (whole) cache.applyContentMetadataMutations(key, ContentMetadataMutations().set(KEPT, 1L))
        return whole
    }

    /** How many bytes of [key] are here. */
    fun sizeOf(key: String): Long = cache.getCachedSpans(key).sumOf { it.length }

    /** Removes the copy of [key]. */
    fun remove(key: String) = cache.removeResource(key)

    /** Closes the cache, so a test can open the folder again the way a new process does. */
    fun release() {
        if (opened.isInitialized()) cache.release()
    }

    private companion object {
        const val FOLDER = "played"

        /** The mark of a copy that stays. Media3 asks for this start of a name of our own. */
        const val KEPT = ContentMetadata.KEY_CUSTOM_PREFIX + "kept"

        /** The end of the name of each file that holds a part of a song. */
        const val SONG_PART = ".exo"
    }
}
