/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.artwork

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

/**
 * Small audio files with a picture inside, made from the sound files in the test resources. The
 * "picture" is any bytes: the readers hand it on and only the scaler looks at it.
 */
internal object PictureFiles {
    /** The bytes of a test resource. */
    fun resource(path: String): ByteArray =
        requireNotNull(javaClass.classLoader?.getResourceAsStream(path)) { "No test file $path" }.use { it.readBytes() }

    /**
     * An MP3 file with an ID3v2.3 tag that holds one `APIC` frame for each of [pictures] (type 3 is the
     * front cover), in front of the sound of a test file.
     */
    fun mp3(vararg pictures: Pair<Int, ByteArray>): ByteArray {
        val frames = ByteArrayOutputStream()
        for ((type, data) in pictures) {
            val body = ByteArrayOutputStream().apply {
                write(0)
                write("image/jpeg".toByteArray())
                write(0)
                write(type)
                write(0)
                write(data)
            }.toByteArray()
            frames.write("APIC".toByteArray())
            frames.write(ByteBuffer.allocate(4).putInt(body.size).array())
            frames.write(byteArrayOf(0, 0))
            frames.write(body)
        }
        val size = frames.size()
        val syncsafe = byteArrayOf(
            (size shr 21 and 0x7f).toByte(),
            (size shr 14 and 0x7f).toByte(),
            (size shr 7 and 0x7f).toByte(),
            (size and 0x7f).toByte(),
        )
        // The sound file starts with an empty ID3 tag of 10 bytes and 8 bytes of padding.
        val sound = resource("gapless/no-delay-header-1.mp3").let { it.copyOfRange(ID3_EMPTY, it.size) }
        return byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 3, 0, 0) + syncsafe +
            frames.toByteArray() + sound
    }

    /** A FLAC file with a `PICTURE` block of the front cover after its stream info block. */
    fun flac(picture: ByteArray): ByteArray {
        val file = resource("flac/with-tags.flac")
        val streamInfoLength = (5..7).fold(0) { total, index -> (total shl 8) or (file[index].toInt() and 0xff) }
        val streamInfoEnd = MARK + HEADER + streamInfoLength
        val body = ByteBuffer.allocate(PICTURE_FIXED + "image/jpeg".length + picture.size)
            .putInt(3).putInt("image/jpeg".length).put("image/jpeg".toByteArray())
            .putInt(0).putInt(1).putInt(1).putInt(24).putInt(0).putInt(picture.size).put(picture).array()
        val length = byteArrayOf((body.size shr 16).toByte(), (body.size shr 8).toByte(), body.size.toByte())
        val header = byteArrayOf(6) + length
        return file.copyOfRange(0, streamInfoEnd) + header + body + file.copyOfRange(streamInfoEnd, file.size)
    }

    /**
     * An M4A file with a `covr` atom in the `udta` box at the end of its `moov` box. The `moov` box is
     * at the end of the file, so a reader has to jump there.
     */
    fun m4a(picture: ByteArray): ByteArray {
        val file = resource("gapless/no-edit-list-skip-1.m4a")
        val moovAt = topLevelBoxes(file).first { it.second == "moov" }.first
        val data = box("data", byteArrayOf(0, 0, 0, 13, 0, 0, 0, 0) + picture)
        val ilst = box("ilst", box("covr", data))
        val hdlr = box("hdlr", ByteArray(HDLR_FIXED) + "mdir".toByteArray() + ByteArray(HDLR_TAIL))
        val meta = box("meta", ByteArray(4) + hdlr + ilst)
        val udta = box("udta", meta)
        val oldSize = ByteBuffer.wrap(file, moovAt, 4).int
        // The test file ends its moov box with an empty udta box of the movie. It is replaced.
        val moov = file.copyOfRange(moovAt, moovAt + oldSize - EMPTY_UDTA) + udta
        ByteBuffer.wrap(moov).putInt(0, moov.size)
        return file.copyOfRange(0, moovAt) + moov + file.copyOfRange(moovAt + oldSize, file.size)
    }

    private fun box(type: String, body: ByteArray): ByteArray =
        ByteBuffer.allocate(BOX_HEADER).putInt(BOX_HEADER + body.size).put(type.toByteArray()).array() + body

    private fun topLevelBoxes(file: ByteArray): List<Pair<Int, String>> {
        val found = mutableListOf<Pair<Int, String>>()
        var at = 0
        while (at < file.size) {
            val size = ByteBuffer.wrap(file, at, 4).int
            found += at to String(file, at + 4, 4)
            at += size
        }
        return found
    }

    private const val ID3_EMPTY = 18
    private const val EMPTY_UDTA = 61
    private const val MARK = 4
    private const val HEADER = 4
    private const val PICTURE_FIXED = 32
    private const val BOX_HEADER = 8
    private const val HDLR_FIXED = 8
    private const val HDLR_TAIL = 13
}
