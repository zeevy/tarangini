/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.storage

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * A file of a storage source as one address, such as `tarangini-storage://s3/music%2FRock%2Fa.mp3`.
 * It is the media address of a song from a cloud storage, so the queue, the library and the
 * player name the file the same way. This is the only place that makes or reads such an address.
 *
 * The whole path is one encoded part, so a path with a slash, a question mark or a hash in it
 * comes back as it went in.
 *
 * @property sourceId the id of the storage source: 1 to 32 of `a-z`, `0-9` and `-`
 * @property path the source's own text for the file, 1 to [MAX_PATH] characters
 */
data class StorageAddress(val sourceId: String, val path: String) {
    init {
        require(isSourceId(sourceId)) { "A storage source id is 1 to 32 of a-z, 0-9 and -" }
        require(path.isNotEmpty() && path.length <= MAX_PATH) { "A storage path is 1 to $MAX_PATH characters" }
    }

    /** The address as text. */
    val uri: String
        get() = "$SCHEME://$sourceId/$encodedPath"

    /** The path as one part of an address: the encoding [uri] and the cover address of a song share. */
    internal val encodedPath: String
        get() = URLEncoder.encode(path, UTF_8).replace("+", "%20")

    /** Makes and reads storage addresses. */
    companion object {
        /** The scheme of every storage address. */
        const val SCHEME = "tarangini-storage"

        /** The longest path a storage address holds. */
        const val MAX_PATH = 1_024

        // The charset by name: the overloads that take a Charset need Android 13.
        private const val UTF_8 = "UTF-8"

        private val sourceIdForm = Regex("[a-z0-9-]{1,32}")

        // Only the characters an encoded path has: letters, digits, the four URLEncoder leaves and escapes.
        private val encodedForm = Regex("[A-Za-z0-9._*%-]+")

        /** True when [id] can be the id of a storage source. */
        fun isSourceId(id: String): Boolean = sourceIdForm.matches(id)

        /**
         * The address in [text], or null when it is not a storage address, its source id is not of
         * the right form or its path is empty, too long or not encoded as [uri] encodes it.
         */
        fun parse(text: String): StorageAddress? {
            val rest = text.removePrefix("$SCHEME://").takeIf { it.length < text.length }.orEmpty()
            val sourceId = rest.substringBefore('/', missingDelimiterValue = "")
            val encoded = rest.substringAfter('/', missingDelimiterValue = "")
            val path = encoded
                .takeIf { isSourceId(sourceId) && encodedForm.matches(it) }
                ?.let { runCatching { URLDecoder.decode(it, UTF_8) }.getOrNull() }
            val fits = path != null && path.isNotEmpty() && path.length <= MAX_PATH && path.none(Char::isISOControl)
            // Only the one spelling this class writes is taken, so one file never has two addresses.
            return if (fits) StorageAddress(sourceId, requireNotNull(path)).takeIf { it.uri == text } else null
        }
    }
}
