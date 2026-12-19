/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.session

import android.net.Uri
import androidx.media3.common.MediaItem
import com.siliconcircuits.tarangini.core.playback.mapper.playableItem
import com.siliconcircuits.tarangini.core.playback.source.isMediaStoreAudioItem
import com.siliconcircuits.tarangini.core.playback.source.isStorageAddress
import com.siliconcircuits.tarangini.core.playback.source.isStreamAddress

/**
 * Turns an item a caller asked to play into an item the player can open.
 * Three kinds are accepted: an audio item of MediaStore, a file of a storage
 * source (a `StorageAddress`), and a stream with a complete `http` or `https`
 * address. A file path, a picture or video, the
 * content of another app and every other kind of address is refused.
 *
 * The result is a new item with only the id, the checked address and the
 * cover picture address this app makes from it. Nothing else the caller
 * sent reaches the player: no subtitle, artwork, advert or licence address.
 *
 * @throws IllegalArgumentException when the item names nothing this app may play
 */
internal fun MediaItem.toPlayable(): MediaItem {
    val uri = requireNotNull(localConfiguration?.uri ?: requestMetadata.mediaUri) { "The item names no file" }
    require(uri.isMediaStoreAudioItem() || uri.isStorageAddress() || uri.isStreamAddress()) {
        "Only audio files from MediaStore or a storage source and http or https streams can be played"
    }
    return playableItem(mediaId, uri)
}
