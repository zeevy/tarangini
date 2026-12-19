/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.storage

import com.siliconcircuits.tarangini.core.data.scan.AudioFile
import java.security.MessageDigest

/**
 * A short text that says what a source listed: how many files, the newest change time and a hash of
 * every id, size, change time, folder and file name. The same listing always gives the same text, in
 * any order, and a change of any of these gives another one. The folder is in it because a changed
 * connection folder moves files to other folders with the same ids.
 *
 * It is made from the listing and not from the stored rows, so a file whose tags could not be read
 * does not make it differ from one scan to the next.
 */
internal object ListingFingerprint {
    /** The fingerprint of [files]. */
    fun of(files: List<AudioFile>): String {
        val digest = MessageDigest.getInstance("SHA-256")
        // Each field goes straight into the digest, with the same bytes as the text "a\u0000b\u0000...\n"
        // had, so a print saved by an older version still matches. No list or string is made for a file.
        files.sortedBy { it.id }.forEach { file ->
            digest.putText(file.id)
            digest.putText(file.sizeBytes.toString())
            digest.putText(file.dateModified.toString())
            digest.putText(file.folderPath)
            digest.update(file.fileName.toByteArray())
            digest.update(LINE_END)
        }
        val newest = files.maxOfOrNull { it.dateModified } ?: 0L
        return "${files.size}:$newest:${digest.digest().joinToString("") { "%02x".format(it) }}"
    }

    private fun MessageDigest.putText(text: String) {
        update(text.toByteArray())
        update(SEPARATOR)
    }

    private val SEPARATOR = byteArrayOf(0)
    private val LINE_END = byteArrayOf('\n'.code.toByte())
}
