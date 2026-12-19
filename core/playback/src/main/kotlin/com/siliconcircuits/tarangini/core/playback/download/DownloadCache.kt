/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.download

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.DatabaseProvider
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The one place on the phone where downloaded songs are kept. Media3 allows one cache per folder
 * in a process, so the player and the downloads share this one.
 *
 * It is in the no backup folder, which the system never clears to make room and which is not
 * copied to a backup, and nothing is removed from it by itself: a download stays until the person
 * removes it. It is opened when it is first needed, because opening it reads its index.
 */
// The cache classes of Media3 are API that may still change.
@OptIn(UnstableApi::class)
@Singleton
class DownloadCache internal constructor(
    private val folder: () -> File,
    private val databaseOf: () -> DatabaseProvider,
) {
    @Inject
    internal constructor(@ApplicationContext context: Context) : this(
        { File(context.noBackupFilesDir, FOLDER) },
        { StandaloneDatabaseProvider(context) },
    )

    /** The database of the cache index and of the download list. */
    internal val database: DatabaseProvider by lazy { databaseOf() }

    /** The cache itself. */
    internal val cache: Cache by lazy { SimpleCache(folder(), NoOpCacheEvictor(), database) }

    /**
     * Reads a cloud file from the phone when it is downloaded, and through [storage] when it is
     * not. Playing a song that is not downloaded writes nothing here: only a download fills it, so
     * the space it takes is what the person chose.
     */
    internal fun readingThrough(storage: DataSource.Factory): DataSource.Factory {
        // Made at the first read of a cloud song, so a player that plays only phone files never opens the cache.
        val reading by lazy {
            CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(storage)
                .setCacheWriteDataSinkFactory(null)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        }
        return DataSource.Factory { reading.createDataSource() }
    }

    /** True when the whole song at [mediaUri] is downloaded. The key of a download is its media address. */
    internal fun isDownloaded(mediaUri: String): Boolean {
        val length = ContentMetadata.getContentLength(cache.getContentMetadata(mediaUri))
        return length > 0 && cache.isCached(mediaUri, 0, length)
    }

    /** True when a downloaded song is kept here. Read from the folder, so the cache is not opened for it. */
    internal fun hasFiles(): Boolean = folder().walkTopDown().any { it.isFile && it.name.endsWith(SONG_PART) }

    private companion object {
        const val FOLDER = "downloads"

        /** The end of the name of each file that holds a part of a song. */
        const val SONG_PART = ".exo"
    }
}
