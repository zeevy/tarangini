/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.lyrics

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import java.io.ByteArrayInputStream
import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// The tag classes of Media3 are marked unstable; the test reads what the reader gives.
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class TagReaderTest {
    private fun bytesOf(file: String): ByteArray =
        requireNotNull(javaClass.classLoader?.getResourceAsStream(file)).use { it.readBytes() }

    private fun titleOf(bytes: ByteArray): String? {
        val metadata = TagReader { position -> ByteArrayInputStream(bytes).apply { skip(position) } }.metadata()
        return (0 until (metadata?.length() ?: 0)).firstNotNullOfOrNull {
            (metadata?.get(it) as? VorbisComment)?.takeIf { comment -> comment.key == "TITLE" }?.value
        }
    }

    @Test
    fun `a FLAC file with an ID3 tag in front is still read as FLAC`() {
        // An empty ID3 tag of version 2.3: the mark, the version, no flags and a size of zero.
        val id3 = byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 3, 0, 0, 0, 0, 0, 0)

        assertEquals("Test Tone", titleOf(id3 + bytesOf("flac/with-tags.flac")))
    }

    @Test
    fun `a FLAC file whose blocks never end is read only up to the budget`() {
        val start = bytesOf("flac/with-tags.flac").copyOf(STREAM_INFO_END)
        val endless = EndlessBlocks(start)

        assertNull(TagReader { endless }.metadata())
        assertTrue("read ${endless.bytesRead} bytes", endless.bytesRead <= TagReader.MAX_BYTES + SLACK)
    }

    /** The FLAC mark and stream info, then padding blocks of 16 MiB that are never marked as the last. */
    private class EndlessBlocks(private val start: ByteArray) : InputStream() {
        var bytesRead = 0L

        override fun read(): Int {
            val index = bytesRead++
            if (index < start.size) return start[index.toInt()].toInt() and BYTE
            val inBlock = (index - start.size) % (BLOCK_HEADER + BLOCK_LENGTH)
            return when (inBlock) {
                0L -> PADDING
                1L, 2L, 3L -> BYTE
                else -> 0
            }
        }
    }

    private companion object {
        /** "fLaC" and the stream info block: 4 + 4 + 34 bytes. */
        const val STREAM_INFO_END = 42
        const val BLOCK_HEADER = 4L
        const val BLOCK_LENGTH = 0xFFFFFFL
        const val PADDING = 1
        const val BYTE = 0xFF
        const val SLACK = 64L * 1024
    }
}
