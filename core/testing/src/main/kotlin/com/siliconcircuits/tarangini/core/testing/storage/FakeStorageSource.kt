/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.testing.storage

import com.siliconcircuits.tarangini.core.domain.storage.ByteRange
import com.siliconcircuits.tarangini.core.domain.storage.StorageEntry
import com.siliconcircuits.tarangini.core.domain.storage.StorageException
import com.siliconcircuits.tarangini.core.domain.storage.StorageFile
import com.siliconcircuits.tarangini.core.domain.storage.StorageProblem
import com.siliconcircuits.tarangini.core.domain.storage.StorageSource
import java.io.ByteArrayInputStream
import java.io.FileNotFoundException
import java.io.IOException

/**
 * A storage source in memory for tests. A file is a path with its bytes; its folders are the parts
 * of its path before the last slash. Set [failing] to make every list and open fail as a source
 * with no network does, or [problem] to make them fail as a source that refuses the key.
 */
class FakeStorageSource(override val id: String = "test", override val name: String = "Test storage") :
    StorageSource {
    private val files = linkedMapOf<String, FakeFile>()

    /** True makes every call fail with an [IOException]. */
    var failing = false

    /** When set, every call fails with a [StorageException] of this problem. */
    var problem: StorageProblem? = null

    /** True makes [listAll] give every file in one read. False (the default) gives null: no flat list. */
    var flat = false

    /** How many times [listAll] was called. */
    var listAllCalls = 0

    /** The folders listed so far, in order. */
    val listed = mutableListOf<String>()

    /** The ranges opened so far, by path. */
    val opened = mutableListOf<Pair<String, ByteRange>>()

    /** Adds or changes the file at [path]. */
    fun put(
        path: String,
        bytes: ByteArray = ByteArray(0),
        modifiedMs: Long = 0,
        sizeBytes: Long = bytes.size.toLong(),
    ) {
        files[path] = FakeFile(bytes, modifiedMs, sizeBytes)
    }

    /** Removes the file at [path]. */
    fun remove(path: String) {
        files.remove(path)
    }

    override suspend fun list(folder: String): List<StorageEntry> {
        checkReadable()
        listed += folder
        val prefix = if (folder.isEmpty()) "" else "$folder/"
        val inside = files.keys.filter { it.startsWith(prefix) }.map { it.removePrefix(prefix) }
        val folders = inside.filter { '/' in it }.map { it.substringBefore('/') }.distinct().sorted()
            .map { StorageEntry(path = prefix + it, name = it, isFolder = true) }
        val plain = inside.filterNot { '/' in it }.sorted().map { name ->
            val file = files.getValue(prefix + name)
            StorageEntry(
                prefix + name,
                name,
                isFolder = false,
                sizeBytes = file.sizeBytes,
                modifiedMs = file.modifiedMs,
            )
        }
        return folders + plain
    }

    override suspend fun listAll(): List<StorageEntry>? {
        listAllCalls++
        checkReadable()
        if (!flat) return null
        return files.map { (path, file) ->
            StorageEntry(path, path, false, file.sizeBytes, file.modifiedMs)
        }
    }

    override fun open(path: String, range: ByteRange): StorageFile {
        checkReadable()
        val file = files[path] ?: throw FileNotFoundException(path)
        opened += path to range
        val start = range.offset.coerceAtMost(file.bytes.size.toLong()).toInt()
        val end = range.length?.let { (start + it).coerceAtMost(file.bytes.size.toLong()).toInt() } ?: file.bytes.size
        return StorageFile(ByteArrayInputStream(file.bytes.copyOfRange(start, end)), file.bytes.size.toLong())
    }

    private fun checkReadable() {
        problem?.let { throw StorageException(it, "Refused: $it") }
        if (failing) throw IOException("No network")
    }

    private class FakeFile(val bytes: ByteArray, val modifiedMs: Long, val sizeBytes: Long)
}
