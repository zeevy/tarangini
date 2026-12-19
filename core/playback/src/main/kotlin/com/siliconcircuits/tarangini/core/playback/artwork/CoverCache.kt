/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.artwork

import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * The covers of cloud songs, kept as small JPEG files in one folder of the cache of the app, so
 * Android may clear them when it needs room. A file is named by a hash of its key, so no path of
 * the cloud storage is ever a file name on the phone.
 *
 * A key is a source id plus a folder (the cover of an album folder) or a song (a picture inside
 * one file). A key with no picture gets a small marker file, so the storage is not asked again at
 * every scroll; the marker is trusted for [missingMs] only, because a cover may be added later.
 * The folder never holds more than [maxBytes] after a save: the files not used for the longest
 * time are removed first.
 *
 * @param now the time in milliseconds; a test sets its own
 */
internal class CoverCache(
    private val folder: File,
    private val maxBytes: Long,
    private val missingMs: Long,
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** The saved picture for [key], or null. A hit counts as a use, so the oldest unused file goes first. */
    fun get(key: String): File? = fileOf(key, JPEG).takeIf { it.isFile }?.also { it.setLastModified(now()) }

    /** True when an earlier look for a picture of [key] found none and that is not older than the limit. */
    fun isMissing(key: String): Boolean {
        val marker = fileOf(key, NONE)
        return marker.isFile && now() - marker.lastModified() < missingMs
    }

    /** Saves [jpeg] for [key] and returns the file, or null when the folder cannot be written. */
    fun put(key: String, jpeg: ByteArray): File? = write(fileOf(key, JPEG), jpeg)?.also { trim() }

    /** Remembers that [key] has no picture. */
    fun putMissing(key: String) {
        write(fileOf(key, NONE), ByteArray(0))
    }

    private fun write(target: File, bytes: ByteArray): File? = try {
        folder.mkdirs()
        // The file is complete before it gets its name, so a reader never sees half a picture.
        val part = File(folder, "${target.name}.part")
        part.writeBytes(bytes)
        if (!part.renameTo(target)) throw IOException("Cannot name the file")
        target.setLastModified(now())
        target
    } catch (_: IOException) {
        // A full or locked cache folder only means this cover is read again next time.
        null
    }

    private fun trim() {
        val files = folder.listFiles().orEmpty().filter { it.isFile }
        var total = files.sumOf { it.length() }
        for (file in files.sortedBy { it.lastModified() }) {
            if (total <= maxBytes) break
            total -= file.length()
            file.delete()
        }
    }

    private fun fileOf(key: String, extension: String) = File(folder, "${hashOf(key)}.$extension")

    private fun hashOf(key: String): String =
        MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }

    private companion object {
        const val JPEG = "jpg"
        const val NONE = "none"
    }
}
