/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.storage

import com.siliconcircuits.tarangini.core.domain.storage.FileTags
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.testing.storage.FakeStorageSource
import com.siliconcircuits.tarangini.core.testing.storage.storageSourcesOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DefaultStorageTagReaderTest {
    private val cloud = FakeStorageSource(id = "s3")
    private val reader = DefaultStorageTagReader(storageSourcesOf(cloud), Dispatchers.Unconfined)

    private fun resource(path: String): ByteArray =
        requireNotNull(javaClass.classLoader?.getResourceAsStream(path)) { "No test file $path" }.use { it.readBytes() }

    @Test
    fun `the tags and the length of an MP3 file are read through the source`() = runTest {
        cloud.put("tagged.mp3", resource("tags/tagged.mp3"))

        val tags = reader.read(StorageAddress("s3", "tagged.mp3"))

        assertEquals(
            FileTags(
                title = "Tagged song",
                artist = "Tag artist",
                albumArtist = "Album artist",
                album = "Tag album",
                trackNumber = 3,
                discNumber = 2,
                year = 2021,
                genre = "Carnatic",
                durationMs = tags?.durationMs,
            ),
            tags,
        )
        assertTrue("length ${tags?.durationMs}", (tags?.durationMs ?: 0) > 0)
    }

    @Test
    fun `the tags and the length of a FLAC file are read from its Vorbis comments`() = runTest {
        cloud.put("song.flac", resource("flac/with-tags.flac"))

        val tags = reader.read(StorageAddress("s3", "song.flac"))

        assertEquals(
            FileTags(
                title = "Test Tone",
                artist = "Tarangini",
                albumArtist = "Album Artist",
                album = "Test Album",
                trackNumber = 4,
                discNumber = 1,
                year = 2019,
                genre = "Hindustani",
                durationMs = 1_000,
            ),
            tags,
        )
    }

    @Test
    fun `an M4A file with no tags still tells its length`() = runTest {
        cloud.put("a.m4a", resource("gapless/no-edit-list-skip-1.m4a"))

        val tags = reader.read(StorageAddress("s3", "a.m4a"))

        assertNull(tags?.title)
        assertTrue("length ${tags?.durationMs}", (tags?.durationMs ?: 0) > 0)
    }

    @Test
    fun `a file that is no audio, a gone file, a failing and an unknown source give nothing`() = runTest {
        cloud.put("notes.mp3", "just text".toByteArray())

        assertNull(reader.read(StorageAddress("s3", "notes.mp3")))
        assertNull(reader.read(StorageAddress("s3", "gone.mp3")))
        assertNull(reader.read(StorageAddress("webdav", "a.mp3")))
        cloud.failing = true
        assertNull(reader.read(StorageAddress("s3", "notes.mp3")))
    }

    // The frame classes of Media3 are marked unstable; the test builds the frames the reader gives.
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    @Test
    fun `control characters and direction marks are taken out of a tag`() {
        val frame = androidx.media3.extractor.metadata.id3.TextInformationFrame(
            "TIT2",
            null,
            listOf("Song\u202E3pm.exe\u0007\n"),
        )

        assertEquals("Song3pm.exe", tagsOf(androidx.media3.common.Metadata(frame)).title)
    }

    // The comment class of Media3 is marked unstable; the test builds the comments the reader gives.
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    @Test
    fun `every direction mark is taken out of a Vorbis comment, and a long one is cut`() {
        val metadata = androidx.media3.common.Metadata(
            androidx.media3.extractor.metadata.vorbis.VorbisComment("title", "Song\u200F\u061C\uFEFF\u200E name"),
            androidx.media3.extractor.metadata.vorbis.VorbisComment("ARTIST", "a".repeat(500)),
        )

        val tags = tagsOf(metadata)

        assertEquals("Song name", tags.title)
        assertEquals(200, tags.artist?.length)
    }
}
