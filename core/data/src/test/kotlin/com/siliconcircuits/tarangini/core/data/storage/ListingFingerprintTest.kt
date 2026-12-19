/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.storage

import com.siliconcircuits.tarangini.core.data.scan.AudioFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ListingFingerprintTest {
    private fun file(id: String, size: Long = 10, time: Long = 5) = AudioFile(
        id = id,
        fileName = id,
        folderPath = "storage.s3",
        mimeType = "audio/mpeg",
        title = null,
        artist = null,
        albumArtist = null,
        album = null,
        durationMs = null,
        sizeBytes = size,
        trackNumber = null,
        discNumber = null,
        year = null,
        dateAdded = time,
        dateModified = time,
    )

    private val listing = listOf(file("a"), file("b", time = 9), file("c"))

    @Test
    fun `the same listing gives the same fingerprint, in any order`() {
        assertEquals(ListingFingerprint.of(listing), ListingFingerprint.of(listing.reversed()))
    }

    @Test
    fun `the fingerprint of a fixed listing is the value the first version made`() {
        // Computed with the version that joined each file into one text. Saved prints must keep matching.
        assertEquals(
            "3:9:50bbfa7de81b2222cdad10bb72937d108db5cf4f68f66d01bac53ffbc2835c1c",
            ListingFingerprint.of(listing),
        )
    }

    @Test
    fun `the fingerprint tells the count and the newest change time`() {
        assertEquals("3:9", ListingFingerprint.of(listing).substringBeforeLast(':'))
    }

    @Test
    fun `a changed id, size, time, folder or name gives another fingerprint`() {
        val same = ListingFingerprint.of(listing)
        assertNotEquals(same, ListingFingerprint.of(listing.drop(1) + file("d")))
        assertNotEquals(same, ListingFingerprint.of(listing.drop(1) + file("c", size = 11)))
        assertNotEquals(same, ListingFingerprint.of(listing.drop(1) + file("c", time = 6)))
        val first = listing.first()
        assertNotEquals(same, ListingFingerprint.of(listing.drop(1) + first.copy(folderPath = "storage.s3/Rock")))
        assertNotEquals(same, ListingFingerprint.of(listing.drop(1) + first.copy(fileName = "other.mp3")))
    }

    @Test
    fun `a missing or an extra file gives another fingerprint`() {
        val same = ListingFingerprint.of(listing)
        assertNotEquals(same, ListingFingerprint.of(listing.drop(1)))
        assertNotEquals(same, ListingFingerprint.of(listing + file("d")))
    }
}
