/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.source

import android.content.ContentResolver
import android.net.Uri
import android.provider.MediaStore
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress

private const val AUDIO_ITEM_SEGMENTS = 4

/** True for an address that [StorageAddress] can read. */
internal fun Uri.isStorageAddress(): Boolean = StorageAddress.parse(toString()) != null

/** True for `content://media/<volume>/audio/media/<number>` and nothing else. */
internal fun Uri.isMediaStoreAudioItem(): Boolean {
    val segments = pathSegments
    val number = segments.lastOrNull().orEmpty()
    return scheme == ContentResolver.SCHEME_CONTENT &&
        authority == MediaStore.AUTHORITY &&
        segments.size == AUDIO_ITEM_SEGMENTS &&
        segments.subList(1, AUDIO_ITEM_SEGMENTS - 1) == listOf("audio", "media") &&
        number.isNotEmpty() &&
        number.all { it in '0'..'9' }
}
