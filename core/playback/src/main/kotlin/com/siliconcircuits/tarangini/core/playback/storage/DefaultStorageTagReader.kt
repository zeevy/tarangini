/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.storage

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Metadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import com.siliconcircuits.tarangini.core.domain.storage.ByteRange
import com.siliconcircuits.tarangini.core.domain.storage.FileTags
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.domain.storage.StorageFile
import com.siliconcircuits.tarangini.core.domain.storage.StorageSource
import com.siliconcircuits.tarangini.core.domain.storage.StorageSources
import com.siliconcircuits.tarangini.core.domain.storage.StorageTagReader
import com.siliconcircuits.tarangini.core.domain.text.isDirectionMark
import com.siliconcircuits.tarangini.core.playback.di.StreamIoDispatcher
import com.siliconcircuits.tarangini.core.playback.lyrics.TagReader
import com.siliconcircuits.tarangini.core.playback.lyrics.TagsAndLength
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Reads the tags of a cloud file with the same readers the player uses, through the source's own
 * `open`, so only the start of the file (and the end of an M4A file that keeps its tags there) goes
 * over the network. The first open also tells the size of the file, which the MP3 reader needs to
 * work out the length of a file with no length header.
 */
internal class DefaultStorageTagReader @Inject constructor(
    private val sources: StorageSources,
    @param:StreamIoDispatcher private val io: CoroutineDispatcher,
) : StorageTagReader {
    override suspend fun read(address: StorageAddress): FileTags? = withContext(io) {
        val source = sources.byId(address.sourceId) ?: return@withContext null
        try {
            readFrom(source, address.path)
        } catch (failure: CancellationException) {
            throw failure
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") failure: Exception) {
            // A storage source module can fail in any way; the scan then keeps the file name.
            null
        }
    }

    private fun readFrom(source: StorageSource, path: String): FileTags? {
        val found = source.readTags(path) ?: return null
        return tagsOf(found.metadata).copy(
            durationMs = found.durationUs.takeIf {
                it > 0 && it != C.TIME_UNSET
            }?.div(US_PER_MS),
        )
    }

    private companion object {
        const val US_PER_MS = 1_000L
    }
}

/**
 * The tags and the length of the file at [path], read from its start (and from where the format sends
 * the reader, such as the end of an M4A file). The first open also tells the size of the file, which
 * the MP3 reader needs. Null when the file is no MP3, M4A or FLAC file. A failed read throws.
 */
internal fun StorageSource.readTags(path: String): TagsAndLength? {
    var first: StorageFile? = open(path, ByteRange())
    return try {
        val length = first?.totalBytes ?: C.LENGTH_UNSET.toLong()
        TagReader(length) { position ->
            // The first open at the start is used once; every other place is a new open.
            first?.takeIf { position == 0L }?.also { first = null } ?: open(path, ByteRange(position))
        }.read()
    } finally {
        first?.close()
    }
}

/** The longest tag text that is kept. A tag comes from outside and can be very long. */
private const val MAX_TEXT = 200

private val leadingNumber = Regex("""^\s*(\d{1,4})""")

/**
 * What the tags in [metadata] say. MP3 and M4A tags come as text frames from Media3, FLAC tags as
 * Vorbis comments, which are read under the name of the matching frame.
 */
// The frame classes of Media3 are marked unstable; they are the only way to read a tag.
@OptIn(UnstableApi::class)
internal fun tagsOf(metadata: Metadata?): FileTags {
    val texts = HashMap<String, String>()
    val entries = metadata?.let { found -> List(found.length()) { found[it] } }.orEmpty()
    for ((id, text) in entries.mapNotNull(::frameIdAndText)) {
        val cleaned = text.filterNot(::isHiddenMark).trim().take(MAX_TEXT)
        if (cleaned.isNotEmpty()) texts.putIfAbsent(id, cleaned)
    }
    return FileTags(
        title = texts["TIT2"],
        artist = texts["TPE1"],
        albumArtist = texts["TPE2"],
        album = texts["TALB"],
        trackNumber = texts["TRCK"]?.leadingNumber(),
        discNumber = texts["TPOS"]?.leadingNumber(),
        year = (texts["TDRC"] ?: texts["TYER"])?.leadingNumber(),
        genre = texts["TCON"],
    )
}

/** The frame id and the first text of a tag entry, or null for an entry that is no text tag. */
@OptIn(UnstableApi::class)
private fun frameIdAndText(entry: Metadata.Entry): Pair<String, String>? = when (entry) {
    is TextInformationFrame -> entry.values.firstOrNull()?.let { entry.id to it }
    is VorbisComment -> VORBIS_FRAMES[entry.key.uppercase()]?.let { it to entry.value }
    else -> null
}

/** The Vorbis comment names of a FLAC file and the ID3 frame with the same meaning. */
private val VORBIS_FRAMES = mapOf(
    "TITLE" to "TIT2",
    "ARTIST" to "TPE1",
    "ALBUMARTIST" to "TPE2",
    "ALBUM" to "TALB",
    "TRACKNUMBER" to "TRCK",
    "DISCNUMBER" to "TPOS",
    "DATE" to "TDRC",
    "GENRE" to "TCON",
)

/**
 * True for a control character or a mark that turns the writing direction. A tag comes from outside,
 * and such a mark could make a title show as other text in the car, the notification or the widget.
 */
private fun isHiddenMark(char: Char) = char.isISOControl() || char.isDirectionMark()

/** The number at the start, as in "3/12" or "2021-05-01", or null when there is none. */
private fun String.leadingNumber(): Int? = leadingNumber.find(this)?.groupValues?.get(1)?.toInt()
