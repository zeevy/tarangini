/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.artwork

import android.content.ContentValues
import android.net.Uri
import android.os.Process
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import java.io.File
import java.io.FileNotFoundException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowBinder

@RunWith(RobolectricTestRunner::class)
class StorageArtworkProviderTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val asked = mutableListOf<StorageAddress>()
    private var found: File? = null
    private val provider = Robolectric.buildContentProvider(ArtworkProvider::class.java)
        .create(ArtworkAddress.AUTHORITY)
        .get()
        .apply {
            callers = { packageName, uid -> packageName == CAR && uid == CAR_UID }
            storageCover = { address ->
                asked += address
                found
            }
        }

    private val song = StorageAddress("s3", "Music/Rock & Roll/a b.mp3")

    private fun address(path: String) = Uri.parse("content://${ArtworkAddress.AUTHORITY}$path")

    private fun refused(uri: Uri, mode: String = "r") {
        assertThrows(FileNotFoundException::class.java) { provider.openFile(uri, mode) }
    }

    @After
    fun forgetTheCaller() = ShadowBinder.reset()

    @Test
    fun `the address of a cloud song is the address the provider reads`() {
        val uri = requireNotNull(ArtworkAddress.ofSong(song.uri))

        assertEquals("content", uri.scheme)
        assertEquals(ArtworkAddress.AUTHORITY, uri.authority)
        assertEquals(listOf("storage", "s3", "Music/Rock & Roll/a b.mp3"), uri.pathSegments)
    }

    @Test
    fun `the cover of a cloud song is read from the file the storage cover finder gives`() {
        found = temp.newFile("cover.jpg").apply { writeText("JPEG") }

        val file = provider.openFile(requireNotNull(ArtworkAddress.ofSong(song.uri)), "r")

        assertEquals(
            "JPEG",
            java.io.FileInputStream(file.fileDescriptor).use {
                it.readBytes().toString(Charsets.UTF_8)
            },
        )
        assertEquals(listOf(song), asked)
        assertEquals("image/jpeg", provider.getType(requireNotNull(ArtworkAddress.ofSong(song.uri))))
    }

    @Test
    fun `a cloud song with no cover gives no file`() {
        found = null

        refused(requireNotNull(ArtworkAddress.ofSong(song.uri)))
    }

    @Test
    fun `a failing cover finder gives no file`() {
        provider.storageCover = { throw IllegalStateException("The storage failed") }

        refused(requireNotNull(ArtworkAddress.ofSong(song.uri)))
    }

    @Test
    fun `an app that is not this app or the car gets no cloud cover and no read is made`() {
        found = temp.newFile("cover.jpg")
        ShadowBinder.setCallingUid(Process.myUid() + 1)

        refused(requireNotNull(ArtworkAddress.ofSong(song.uri)))
        assertEquals(emptyList<StorageAddress>(), asked)
    }

    @Test
    fun `nothing of a cloud cover can be written`() {
        val uri = requireNotNull(ArtworkAddress.ofSong(song.uri))

        listOf("w", "rw", "rwt", "wa").forEach { mode -> refused(uri, mode) }

        assertNull(provider.insert(uri, ContentValues()))
        assertEquals(emptyList<StorageAddress>(), asked)
    }

    @Test
    fun `a cloud address of the wrong form is refused`() {
        listOf(
            "/storage",
            "/storage/s3",
            "/storage/s3/",
            "/storage/S3/a.mp3",
            "/storage/s3 x/a.mp3",
            "/storage/s3/a/b.mp3",
            "/storage/s3/a%00b.mp3",
            "/storage/s3/${"a".repeat(StorageAddress.MAX_PATH + 1)}",
            "/files/s3/a.mp3",
        ).forEach { path ->
            found = temp.newFile()
            refused(address(path))
            assertNull(path, provider.getType(address(path)))
        }
        assertEquals(emptyList<StorageAddress>(), asked)
    }

    private companion object {
        const val CAR = "com.google.android.projection.gearhead"
        const val CAR_UID = 12_345
    }
}
