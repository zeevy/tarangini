/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.lyrics

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.Metadata
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.DefaultExtractorInput
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.flac.FlacExtractor
import androidx.media3.extractor.mp3.Mp3Extractor
import androidx.media3.extractor.mp4.Mp4Extractor
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import java.io.IOException
import java.io.InputStream

/**
 * Reads the tags of an MP3, M4A or FLAC file with the readers Media3 plays the file with, so a tag is
 * understood here the same way as in the player. Only the start of the file is read: the reading
 * ends when the reader has told the format of the track, which carries the tags.
 *
 * @param length the length of the file in bytes when it is known. With it a reader refuses a tag
 * that states to be longer than the file, before it makes room for it
 * @param open opens the file at the byte it is given, or gives null when it cannot be opened. An
 * M4A file can keep its tags at the end, so the file is opened again to jump there; a cloud file is
 * then read from that place, not downloaded up to it
 */
// The extractors of Media3 are marked unstable; there is no stable way to read the tags of a file.
@OptIn(UnstableApi::class)
internal class TagReader(
    private val length: Long = C.LENGTH_UNSET.toLong(),
    private val open: (position: Long) -> InputStream?,
) {
    /** The tags of the file, or null when it has none or is no MP3, M4A or FLAC file. */
    fun metadata(): Metadata? = read()?.metadata

    /** The tags and the length of the file, or null when it is no MP3, M4A or FLAC file. */
    // The M4A and FLAC readers are first: they know after a few bytes that a file is not their kind.
    // The MP3 reader is last, because it searches far into a file for a frame it knows.
    fun read(): TagsAndLength? = readers().firstNotNullOfOrNull(::read)

    // The FLAC reader runs only on a file that starts as FLAC: its sniff would read the whole ID3 tag
    // of every MP3 first, and a cloud file would then come over the network twice.
    private fun readers(): Sequence<Extractor> = sequence {
        yield(Mp4Extractor(DefaultSubtitleParserFactory()))
        if (startsAsFlac()) yield(FlacExtractor())
        yield(Mp3Extractor())
    }

    /** True when the file starts with the FLAC mark, also after an ID3 tag some programs put in front. */
    private fun startsAsFlac(): Boolean {
        val head = bytesAt(0, ID3_HEADER_BYTES)
        val afterTag = head?.takeIf { it.size == ID3_HEADER_BYTES && it.startsWith(ID3_MARK) }?.let(::endOfId3)
        return head?.startsWith(FLAC_MARK) == true ||
            afterTag?.let { bytesAt(it, FLAC_MARK.size) }?.startsWith(FLAC_MARK) == true
    }

    /**
     * Where the ID3 tag with this [header] ends: its size is four bytes of seven bits each, and a
     * footer of ten bytes may follow.
     */
    private fun endOfId3(header: ByteArray): Long {
        val size = (ID3_SIZE_START until ID3_HEADER_BYTES).fold(0L) { total, index ->
            (total shl SEVEN_BITS) or (header[index].toLong() and SEVEN_BIT_MASK)
        }
        val footer = if (header[ID3_FLAGS].toInt() and ID3_FOOTER_FLAG != 0) ID3_HEADER_BYTES else 0
        return ID3_HEADER_BYTES + size + footer
    }

    /** Up to [count] bytes from [position], or null when the file cannot be opened there. */
    private fun bytesAt(position: Long, count: Int): ByteArray? = try {
        open(position)?.use { it.readUpTo(count) }
    } catch (_: IOException) {
        // A file that cannot be read here is not taken as FLAC; the other readers still try it.
        null
    }

    private fun InputStream.readUpTo(count: Int): ByteArray {
        val bytes = ByteArray(count)
        var filled = 0
        var read = 0
        while (filled < count && read >= 0) {
            read = read(bytes, filled, count - filled)
            if (read > 0) filled += read
        }
        return bytes.copyOf(filled)
    }

    private fun ByteArray.startsWith(mark: ByteArray) = size >= mark.size && mark.indices.all { this[it] == mark[it] }

    private fun read(extractor: Extractor): TagsAndLength? {
        val file = OpenedFile()
        return try {
            val output = FirstFormat()
            val seekTo = PositionHolder()
            var input = file.at(0)
            // A file of another kind ends the try here: its first bytes are not what the reader knows.
            var result = if (extractor.sniff(input)) Extractor.RESULT_CONTINUE else Extractor.RESULT_END_OF_INPUT
            input.resetPeekPosition()
            extractor.init(output)
            var steps = 0
            while (result != Extractor.RESULT_END_OF_INPUT && !output.isComplete && steps++ < MAX_STEPS) {
                result = extractor.read(input, seekTo)
                if (result == Extractor.RESULT_SEEK) input = file.at(seekTo.position)
            }
            output.format?.let { TagsAndLength(it.metadata, output.durationUs) }
        } catch (_: IOException) {
            // A reader ends this way on a file of another kind, on a short file and on a faulty one.
            // A file that cannot be opened ends here too.
            null
        } finally {
            file.close()
            extractor.release()
        }
    }

    /**
     * The file as the readers want it: opened again for every jump. All opens of one try share a
     * budget of [MAX_BYTES]: a FLAC reader reads all metadata blocks in one step, so the step limit
     * alone cannot stop a file whose blocks never end.
     */
    private inner class OpenedFile {
        private var stream: InputStream? = null
        private var bytesLeft = MAX_BYTES

        fun at(position: Long): DefaultExtractorInput {
            close()
            val opened = open(position) ?: throw IOException("The file cannot be opened.")
            stream = opened
            val reader = DataReader { target, offset, length ->
                val count = if (bytesLeft <=
                    0
                ) {
                    -1
                } else {
                    opened.read(target, offset, minOf(length.toLong(), bytesLeft).toInt())
                }
                if (count < 0) {
                    C.RESULT_END_OF_INPUT
                } else {
                    bytesLeft -= count
                    count
                }
            }
            return DefaultExtractorInput(reader, position, length)
        }

        fun close() {
            stream?.close()
            stream = null
        }
    }

    /** Keeps the first format and the length a reader tells and throws the sound away. */
    private class FirstFormat :
        ExtractorOutput,
        TrackOutput {
        var format: Format? = null
        var durationUs: Long = C.TIME_UNSET
        private var hasSeekMap = false

        /** True once the reader told both the format with the tags and the length of the file. */
        val isComplete: Boolean get() = format != null && hasSeekMap

        override fun track(id: Int, type: Int): TrackOutput = this

        override fun endTracks() = Unit

        override fun seekMap(seekMap: SeekMap) {
            hasSeekMap = true
            durationUs = seekMap.durationUs
        }

        override fun format(format: Format) {
            if (this.format == null) this.format = format
        }

        override fun sampleData(input: DataReader, length: Int, allowEndOfInput: Boolean, sampleDataPart: Int): Int {
            val skipped = input.read(ByteArray(length), 0, length)
            return if (skipped == C.RESULT_END_OF_INPUT) C.RESULT_END_OF_INPUT else skipped
        }

        override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) = data.skipBytes(length)

        override fun sampleMetadata(
            timeUs: Long,
            flags: Int,
            size: Int,
            offset: Int,
            cryptoData: TrackOutput.CryptoData?,
        ) = Unit
    }

    internal companion object {
        /** A reader tells the format after a few steps. The limit ends the reading of a faulty file. */
        private const val MAX_STEPS = 1_000

        /** The most bytes one reader may read of a file. Tags with a large cover picture fit well within it. */
        const val MAX_BYTES = 16L * 1024 * 1024

        private val FLAC_MARK = "fLaC".toByteArray(Charsets.US_ASCII)
        private val ID3_MARK = "ID3".toByteArray(Charsets.US_ASCII)
        private const val ID3_HEADER_BYTES = 10
        private const val ID3_FLAGS = 5
        private const val ID3_SIZE_START = 6
        private const val ID3_FOOTER_FLAG = 0x10
        private const val SEVEN_BITS = 7
        private const val SEVEN_BIT_MASK = 0x7FL
    }
}

/**
 * What [TagReader.read] found in a file.
 *
 * @property metadata the tags, or null when the file has none
 * @property durationUs the length in microseconds, or [C.TIME_UNSET] when the file does not tell it
 */
// The tags come as the metadata class of Media3, which is marked unstable.
@OptIn(UnstableApi::class)
internal class TagsAndLength(val metadata: Metadata?, val durationUs: Long)
