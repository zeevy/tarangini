/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3

import com.siliconcircuits.tarangini.source.s3.cloud.Sealer
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// Base64 of Android.
@RunWith(RobolectricTestRunner::class)
class S3ConnectionsTest {
    private val file = File(Files.createTempDirectory("s3").toFile(), "c.properties")

    @Test
    fun `a saved connection comes back after a restart, and the file holds no plain secret`() {
        S3Connections(file, PlainSealer()).save(testConnection.copy(endpoint = "r2.example.com", folder = "music"))

        val read = S3Connections(file, PlainSealer()).connection().value

        assertEquals(testConnection.copy(endpoint = "r2.example.com", folder = "music"), read)
        assertFalse(file.readText().contains(testConnection.secretAccessKey))
    }

    @Test
    fun `a secret that cannot be opened counts as no connection`() {
        S3Connections(file, PlainSealer()).save(testConnection)
        val lostKey = object : Sealer {
            override fun seal(plain: ByteArray) = plain

            override fun open(sealed: ByteArray): ByteArray? = null
        }

        assertNull(S3Connections(file, lostKey).connection().value)
    }

    @Test
    fun `a removed connection is gone, also after a restart`() {
        val connections = S3Connections(file, PlainSealer())
        connections.save(testConnection)
        connections.remove()

        assertNull(connections.connection().value)
        assertNull(S3Connections(file, PlainSealer()).connection().value)
    }

    @Test
    fun `the text of a connection never shows the secret`() {
        assertFalse(testConnection.toString().contains(testConnection.secretAccessKey))
    }

    @Test
    fun `each part of the form is checked`() {
        assertNull(testConnection.problem())
        assertEquals(S3Field.BUCKET, testConnection.copy(bucket = "Songs").problem())
        assertEquals(S3Field.BUCKET, testConnection.copy(bucket = "a/b").problem())
        assertEquals(S3Field.REGION, testConnection.copy(region = "ap south").problem())
        assertEquals(S3Field.ENDPOINT, testConnection.copy(endpoint = "https://r2.example.com").problem())
        assertEquals(S3Field.ENDPOINT, testConnection.copy(endpoint = "r2.example.com/x").problem())
        assertEquals(S3Field.FOLDER, testConnection.copy(folder = "/music").problem())
        assertEquals(S3Field.ACCESS_KEY, testConnection.copy(accessKeyId = "short").problem())
        assertEquals(S3Field.SECRET, testConnection.copy(secretAccessKey = "").problem())
        assertEquals(S3Field.SECRET, testConnection.copy(secretAccessKey = "a b").problem())
    }

    @Test
    fun `the Keystore alias never changes, or a saved connection could not be opened`() {
        assertEquals("tarangini_s3", S3Connections.KEY_ALIAS)
    }
}
