/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3

import com.siliconcircuits.tarangini.core.domain.storage.ByteRange
import com.siliconcircuits.tarangini.core.domain.storage.StorageEntry
import com.siliconcircuits.tarangini.core.domain.storage.StorageFile
import com.siliconcircuits.tarangini.core.domain.storage.StorageSource
import java.io.FileNotFoundException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

/**
 * The songs of the person's S3 bucket. A path is the whole key of an object, so a key read once
 * plays again even after the folder of the connection changed. With no connection the source lists
 * nothing: its songs then leave the library the way removed files do.
 *
 * It uses the one OkHttp client of the app.
 */
@Singleton
internal class S3StorageSource internal constructor(
    private val connections: S3Connections,
    private val clientOf: (S3Connection) -> S3Client,
    private val io: CoroutineDispatcher,
) : StorageSource {
    @Inject
    constructor(connections: S3Connections, http: OkHttpClient, @S3Io io: CoroutineDispatcher) :
        this(connections, { S3Client(it, http) }, io)

    override val id: String = ID

    override val name: String get() = connections.connection().value?.bucket ?: DEFAULT_NAME

    override suspend fun list(folder: String): List<StorageEntry> {
        val connection = connections.connection().value ?: return emptyList()
        val prefix = when {
            folder.isNotEmpty() -> "$folder/"
            connection.folder.isNotEmpty() -> connection.folder.trimEnd('/') + "/"
            else -> ""
        }
        val items = withContext(io) { clientOf(connection).list(prefix) }
        return items.mapNotNull { item ->
            val path = item.key.trimEnd('/')
            val name = path.substringAfterLast('/')
            // The empty object some tools make for a folder is the folder itself, not a file in it.
            if (name.isEmpty() || item.key == prefix) return@mapNotNull null
            StorageEntry(path, name, item.isFolder, item.sizeBytes, item.modifiedMs)
        }.sortedWith(FOLDERS_FIRST)
    }

    override suspend fun listAll(): List<StorageEntry>? {
        val connection = connections.connection().value ?: return emptyList()
        val top = if (connection.folder.isNotEmpty()) connection.folder.trimEnd('/') + "/" else ""
        val listing = withContext(io) { clientOf(connection).listAll(top) }
        // A list cut by the page cap is partial and would make songs look gone, so the walk goes folder by folder.
        return if (listing.cut) null else listing.items.mapNotNull { it.toFlatEntry(top) }
    }

    /** The file entry of a key under [top], named by its path from it. A folder marker gives null. */
    private fun S3Item.toFlatEntry(top: String): StorageEntry? =
        if (key.endsWith("/")) null else StorageEntry(key, key.removePrefix(top), false, sizeBytes, modifiedMs)

    override fun open(path: String, range: ByteRange): StorageFile {
        val connection = connections.connection().value ?: throw FileNotFoundException("No S3 connection")
        if (path.isEmpty()) throw IOException("No object key")
        return clientOf(connection).open(path, range)
    }

    /** The id and the name with no connection. */
    companion object {
        const val ID = "s3"
        const val DEFAULT_NAME = "Amazon S3"

        // S3 gives the files of a page before its folders, and each page in byte order of the keys.
        private val FOLDERS_FIRST = compareBy<StorageEntry>({ !it.isFolder }, { it.name.lowercase() }, { it.name })
    }
}
