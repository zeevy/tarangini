/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.storage

import java.io.FilterInputStream
import java.io.InputStream

/**
 * A place where audio files live away from the phone's own media index, such as one account of a
 * cloud storage of the person. The app finds every source through [StorageSources].
 *
 * A path is the source's own text for a file or a folder. Only the source that gave it reads it.
 * The songs of a source are scanned into the library and played through a [StorageAddress].
 */
interface StorageSource {
    /**
     * A short name that tells the sources apart, such as `s3`. It never changes, because it is
     * part of the address of every song of the source. It is 1 to 32 of `a-z`, `0-9` and `-`.
     */
    val id: String

    /** The name the person sees for the source, as the top folder of its songs. */
    val name: String

    /**
     * The files and folders right inside [folder], folders first, then files, each by name. The
     * empty path is the top. A folder the source does not know has nothing in it. The read can
     * take long; it does not block the caller's thread.
     *
     * @throws StorageException when the source refuses the read for a known [StorageProblem], such as
     *   a wrong key. Settings then tells the person what to fix
     * @throws java.io.IOException when the source cannot be read now, such as with no network. The
     *   library then keeps the songs it has; an empty list would remove them
     */
    suspend fun list(folder: String = ""): List<StorageEntry>

    /**
     * Every file under the top, at any depth, in one read: the path, size and change time of each,
     * the same path [list] gives for it. The name of an entry here is the file's path from the top,
     * with `/` between the folder names, so the scan can place it in the Folders list. Folder entries
     * are not needed. Returns null when the
     * source cannot list flat, and then the scan walks folder by folder with [list]. A source that
     * cannot give the whole list, such as one cut by a page limit, returns null and not a part of
     * it. Same rule as [list] for [java.io.IOException].
     */
    suspend fun listAll(): List<StorageEntry>? = null

    /**
     * Opens the file at [path] from the first byte of [range], to read at most its length. The
     * caller closes the stream. This blocks: call it on a background thread, as a player does.
     *
     * @throws java.io.FileNotFoundException when the file is gone or cannot be opened
     * @throws StorageException when the source refuses the read for a known [StorageProblem]. The
     *   player does not try again after [StorageProblem.SIGN_IN_NEEDED] or [StorageProblem.NOT_ALLOWED]
     * @throws java.io.IOException when the source cannot be read now
     */
    fun open(path: String, range: ByteRange = ByteRange()): StorageFile

    /**
     * The folder that holds the file or folder at [path], as [list] takes it. The default is the part
     * before the last `/`, or the top when there is none. A source whose paths are not names with
     * slashes, such as ids, gives its own answer. Only the source knows the form of its paths.
     */
    fun parentOf(path: String): String = path.substringBeforeLast('/', missingDelimiterValue = "")
}

/**
 * A file or a folder of a [StorageSource].
 *
 * @property path what [StorageSource.open] or [StorageSource.list] takes for it
 * @property name the name to show
 * @property sizeBytes the size of a file, or null for a folder or when it is not known
 * @property modifiedMs when the file last changed, in milliseconds since 1970 UTC, or null when it
 *   is not known. A scan reads the tags of a file again when this or the size changes
 */
data class StorageEntry(
    val path: String,
    val name: String,
    val isFolder: Boolean,
    val sizeBytes: Long? = null,
    val modifiedMs: Long? = null,
)

/**
 * The part of a file to read: from [offset], [length] bytes, or to the end when [length] is null.
 */
data class ByteRange(val offset: Long = 0, val length: Long? = null) {
    init {
        require(offset >= 0) { "The offset of a range is 0 or more, not $offset" }
        require(length == null || length >= 0) { "The length of a range is 0 or more, not $length" }
    }
}

/**
 * An opened file of a [StorageSource]: the bytes of the range asked for, and the size of the whole
 * file. A player needs that size to jump to a place in an MP3 file.
 *
 * @property totalBytes the size of the whole file, not of the range, or null when it is not known
 */
class StorageFile(stream: InputStream, val totalBytes: Long?) : FilterInputStream(stream)
