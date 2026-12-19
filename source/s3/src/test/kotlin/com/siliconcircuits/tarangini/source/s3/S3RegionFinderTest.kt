/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3

import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The one HEAD request that finds the region of a bucket. */
class S3RegionFinderTest {
    private val server = MockWebServer().apply { start() }
    private val finder = S3RegionFinder(OkHttpClient()) { server.url("/") }

    @After
    fun stop() = server.close()

    @Test
    fun `every answer that carries the header gives the region`() {
        listOf(200, 301, 307, 403).forEach { code ->
            server.enqueue(MockResponse.Builder().code(code).addHeader("x-amz-bucket-region", "eu-west-1").build())

            assertEquals("code $code", "eu-west-1", finder.find("songs"))
        }
    }

    @Test
    fun `the request is a HEAD with no key`() {
        server.enqueue(MockResponse.Builder().addHeader("x-amz-bucket-region", "ap-south-1").build())

        finder.find("songs")

        val request = server.takeRequest()
        assertEquals("HEAD", request.method)
        assertNull(request.headers["Authorization"])
        assertNull(request.headers["x-amz-date"])
    }

    @Test
    fun `a bucket that does not exist gives no region`() {
        server.enqueue(MockResponse.Builder().code(404).build())

        assertNull(finder.find("songs"))
    }

    @Test
    fun `a header that is not a region is ignored`() {
        server.enqueue(MockResponse.Builder().addHeader("x-amz-bucket-region", "<script>").build())

        assertNull(finder.find("songs"))
    }

    @Test
    fun `no answer gives no region`() {
        server.close()

        assertNull(finder.find("songs"))
    }
}
