/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.storage

import android.content.Context
import com.siliconcircuits.tarangini.core.data.di.ApplicationScope
import com.siliconcircuits.tarangini.core.data.di.IoDispatcher
import com.siliconcircuits.tarangini.core.domain.library.ArtistPhotos
import com.siliconcircuits.tarangini.core.domain.model.ArtistPhoto
import com.siliconcircuits.tarangini.core.domain.storage.StorageEntry
import com.siliconcircuits.tarangini.core.domain.storage.StorageSource
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The copies of the artist photos of the cloud storages, in the private files of the app, each
 * storage in an [ArtistPhotoFolder] of its own.
 *
 * Copying is a job of its own, apart from the scan of the songs, so a slow copy holds up no scan.
 * A scan marks a storage it listed as due. The mark goes when every file was copied, so a copy that
 * failed or was stopped is tried again after the next scan, also one that lists no songs.
 *
 * Everything a storage gives comes from outside, so its sizes, counts and texts have limits.
 */
@Singleton
internal class DefaultArtistPhotos @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ArtistPhotos {
    private val changes = MutableStateFlow(0)
    private val oneCopy = Mutex()

    private val root by lazy { File(context.filesDir, FOLDER_ON_PHONE) }

    override val photos: Flow<Map<String, ArtistPhoto>> = changes.map { read() }.distinctUntilChanged().flowOn(io)

    /** Marks the copies of [source] as due. It never fails: a photo is not worth a failed scan. */
    suspend fun markDue(source: StorageSource) = withContext(io) {
        try {
            folderOf(source).markDue()
        } catch (@Suppress("SwallowedException") full: IOException) {
            // With no room for the mark there is no room for photos. The next scan marks it again.
        }
    }

    /** Copies the photos of the [sources] that are due, after the copy that runs now, if any. */
    fun copyDue(sources: List<StorageSource>): Job = scope.launch {
        oneCopy.withLock {
            sources.forEach { source ->
                val mark = withContext(io) { folderOf(source).dueMark() }
                if (mark != null && copy(source)) withContext(io) { folderOf(source).done(mark) }
            }
        }
    }

    /**
     * Brings the copies in step with the folder `Artists` at the top of [source]. A storage that
     * cannot be listed keeps its copies. So does one with a completely empty top: a storage that is
     * locked lists nothing. It never fails.
     *
     * @return false when something could not be read, so it is worth another try
     */
    suspend fun copy(source: StorageSource): Boolean = withContext(io) {
        try {
            val entries = listed(source)
            entries == null || ArtistPhotoPass(source, folderOf(source)) { changes.update { it + 1 } }.run(entries)
        } catch (stopped: CancellationException) {
            throw stopped
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") failure: Exception) {
            // A storage source module can fail in any way. The copies stay.
            false
        }
    }

    /** The files of the folder `Artists`, or null when the whole storage lists nothing. */
    private suspend fun listed(source: StorageSource): List<StorageEntry>? {
        val top = source.list()
        if (top.isEmpty()) return null
        val photos = top.firstOrNull { it.isFolder && it.name == FOLDER_IN_STORAGE }
        return photos?.let { source.list(it.path) }.orEmpty().filterNot { it.isFolder }
    }

    private fun folderOf(source: StorageSource) = ArtistPhotoFolder(File(root, source.id))

    private fun read(): Map<String, ArtistPhoto> {
        val found = LinkedHashMap<String, ArtistPhoto>()
        root.listFiles().orEmpty().sortedBy { it.name }.forEach { folder ->
            ArtistPhotoFolder(folder).photos().forEach { (artist, photo) -> found.putIfAbsent(artist, photo) }
        }
        return found
    }

    /** The limits of what a storage can put on the phone. */
    companion object {
        /** A larger photo is left out. */
        const val MAX_PHOTO_BYTES = 1024 * 1024

        /** How many bytes of photos and credits one storage can have on the phone. */
        const val MAX_TOTAL_BYTES = 50L * 1024 * 1024

        /** How many photos of one storage are copied. */
        const val MAX_PHOTOS = 2_000

        /** After this many photos the index is saved. */
        const val SAVE_EVERY = 20

        private const val FOLDER_IN_STORAGE = "Artists"
        private const val FOLDER_ON_PHONE = "artist-photos"
    }
}
