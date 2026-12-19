/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.debug

import android.content.Context
import com.siliconcircuits.tarangini.core.domain.storage.ByteRange
import com.siliconcircuits.tarangini.core.domain.storage.StorageEntry
import com.siliconcircuits.tarangini.core.domain.storage.StorageFile
import com.siliconcircuits.tarangini.core.domain.storage.StorageProvider
import com.siliconcircuits.tarangini.core.domain.storage.StorageSource
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject

/**
 * A storage source in the debug build only: the files in the app's own folder `debug-storage` on
 * the shared storage (`Android/data/<app id>/files/debug-storage`). It stands in for a cloud
 * storage, so the scan, the player and the downloads of cloud songs can be tried on a phone with no
 * account: copy files there with `adb push` and rescan.
 *
 * @param rootOf gives the folder, or null when the shared storage is not there
 */
class DebugFolderSource(rootOf: () -> File?) : StorageSource {
    constructor(root: File?) : this({ root })

    // The folder is looked up at the first list or open, which run off the main thread: the lookup reads the disk.
    @Inject
    constructor(@ApplicationContext context: Context) : this({ context.getExternalFilesDir(FOLDER) })

    private val root: File? by lazy(rootOf)

    override val id: String = "debug-folder"

    override val name: String = "Debug folder"

    override suspend fun list(folder: String): List<StorageEntry> {
        // A folder that is not there cannot be read, as a cloud with no network. An empty list would take its songs.
        if (root?.isDirectory != true) throw IOException("The debug folder is not there")
        val dir = inside(folder) ?: return emptyList()
        val children = dir.listFiles().orEmpty().sortedBy { it.name.lowercase() }
        return children.filter { it.isDirectory }.map { StorageEntry(pathOf(it), it.name, isFolder = true) } +
            children.filter { it.isFile }.map {
                StorageEntry(
                    pathOf(it),
                    it.name,
                    isFolder = false,
                    sizeBytes = it.length(),
                    modifiedMs = it.lastModified(),
                )
            }
    }

    override fun open(path: String, range: ByteRange): StorageFile {
        val file = inside(path)?.takeIf { it.isFile } ?: throw FileNotFoundException(path)
        val input = FileInputStream(file)
        input.channel.position(range.offset)
        val stream: InputStream = range.length?.let { LimitedInput(input, it) } ?: input
        return StorageFile(stream, file.length())
    }

    /** The file or folder at [path], or null when the path leads out of the folder or the folder is not there. */
    private fun inside(path: String): File? {
        val top = root?.canonicalFile ?: return null
        val found = File(top, path).canonicalFile
        return found.takeIf { it == top || it.path.startsWith(top.path + File.separator) }
    }

    private fun pathOf(file: File): String = file.canonicalFile.relativeTo(checkNotNull(root).canonicalFile).path

    /** Gives at most [left] bytes, then the end. */
    private class LimitedInput(input: InputStream, private var left: Long) : FilterInputStream(input) {
        override fun read(): Int = if (left <= 0) -1 else super.read().also { if (it >= 0) left-- }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (left <= 0) return -1
            return super.read(buffer, offset, minOf(length.toLong(), left).toInt()).also { if (it > 0) left -= it }
        }
    }

    private companion object {
        const val FOLDER = "debug-storage"
    }
}

/** Adds [DebugFolderSource] to the storage sources of the debug build. */
@Module
@InstallIn(SingletonComponent::class)
internal object DebugStorageModule {
    @Provides
    @IntoSet
    fun debugFolder(source: DebugFolderSource): StorageProvider = StorageProvider { listOf(source) }
}
