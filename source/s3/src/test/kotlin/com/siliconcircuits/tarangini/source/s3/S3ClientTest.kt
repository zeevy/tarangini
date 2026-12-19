/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3

import com.siliconcircuits.tarangini.core.domain.storage.ByteRange
import com.siliconcircuits.tarangini.core.domain.storage.StorageException
import com.siliconcircuits.tarangini.core.domain.storage.StorageProblem
import java.io.FileNotFoundException
import java.io.IOException
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// The listing is read with the XML parser of Android.
@RunWith(RobolectricTestRunner::class)
class S3ClientTest {
    private val server = MockWebServer().apply { start() }

    @After
    fun stop() = server.close()

    private fun answer(code: Int = 200, body: String = "", vararg headers: Pair<String, String>) = server.enqueue(
        MockResponse.Builder().code(code).body(body).apply {
            headers.forEach { addHeader(it.first, it.second) }
        }.build(),
    )

    @Test
    fun `a listing gives folders and files with size and change time, and asks with a signed request`() {
        answer(body = listing(listOf("Rock/"), mapOf("a b.mp3" to 1_234)))

        val items = server.client().list("")

        assertEquals(
            listOf(
                S3Item("a b.mp3", isFolder = false, sizeBytes = 1_234, modifiedMs = 1_793_521_800_000),
                S3Item("Rock/", isFolder = true),
            ),
            items,
        )
        val request = server.takeRequest()
        assertEquals("/songs/", request.url.encodedPath)
        assertEquals("delimiter=%2F&list-type=2&prefix=", request.url.encodedQuery)
        val authorization = request.headers["Authorization"].orEmpty()
        assertTrue(
            authorization.startsWith(
                "AWS4-HMAC-SHA256 Credential=AKIAIOSFODNN7EXAMPLE/20261204/ap-south-1/s3/aws4_request",
            ),
        )
        assertTrue("host;x-amz-content-sha256;x-amz-date" in authorization)
        assertFalse(
            "the secret never goes over the wire",
            request.headers.toString().contains(testConnection.secretAccessKey),
        )
    }

    @Test
    fun `a long listing is read page by page with the token, and stops at the page limit`() {
        answer(body = listing(emptyList(), mapOf("1.mp3" to 1), nextToken = "next/1"))
        answer(body = listing(emptyList(), mapOf("2.mp3" to 1), nextToken = "next/2"))

        val items = server.client().list("x/", maxPages = 2)

        assertEquals(listOf("1.mp3", "2.mp3"), items.map { it.key })
        server.takeRequest()
        assertTrue(server.takeRequest().url.encodedQuery.orEmpty().contains("continuation-token=next%2F1"))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `a flat listing has no delimiter and reads page by page with the token`() {
        answer(body = listing(emptyList(), mapOf("a/1.mp3" to 1), nextToken = "next/1"))
        answer(body = listing(emptyList(), mapOf("b/c/2.mp3" to 2)))

        val flat = server.client().listAll("x/")

        assertEquals(listOf("a/1.mp3", "b/c/2.mp3"), flat.items.map { it.key })
        assertEquals(false, flat.cut)
        assertEquals("list-type=2&prefix=x%2F", server.takeRequest().url.encodedQuery)
        assertEquals("continuation-token=next%2F1&list-type=2&prefix=x%2F", server.takeRequest().url.encodedQuery)
    }

    @Test
    fun `a flat listing stops at the page limit and says it was cut`() {
        answer(body = listing(emptyList(), mapOf("1.mp3" to 1), nextToken = "t1"))
        answer(body = listing(emptyList(), mapOf("2.mp3" to 1), nextToken = "t2"))

        val flat = server.client().listAll("", maxPages = 2)

        assertEquals(2, flat.items.size)
        assertEquals(true, flat.cut)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `a file opens from an offset with a range and tells the size of the whole object`() {
        answer(206, "3456", "Content-Range" to "bytes 2-5/10")

        val file = server.client().open("Rock/a b.mp3", ByteRange(2, 4))

        assertArrayEquals("3456".toByteArray(), file.readBytes())
        assertEquals(10L, file.totalBytes)
        val request = server.takeRequest()
        assertEquals("/songs/Rock/a%20b.mp3", request.url.encodedPath)
        assertEquals("bytes=2-5", request.headers["Range"])
        assertTrue("host;range;x-amz-content-sha256;x-amz-date" in request.headers["Authorization"].orEmpty())
    }

    @Test
    fun `a service that sends the whole object is read from the place asked for`() {
        answer(200, "0123456789")

        val file = server.client().open("a.mp3", ByteRange(6))

        assertArrayEquals("6789".toByteArray(), file.readBytes())
    }

    @Test
    fun `a place at the end gives an empty file with the size`() {
        answer(416, "", "Content-Range" to "bytes */10")

        val file = server.client().open("a.mp3", ByteRange(10))

        assertEquals(-1, file.read())
        assertEquals(10L, file.totalBytes)
    }

    @Test(expected = FileNotFoundException::class)
    fun `a missing object is a missing file`() {
        answer(404, "<Error><Code>NoSuchKey</Code></Error>")

        server.client().open("gone.mp3", ByteRange())
    }

    @Test
    fun `a refusal is a failure whose text has no part of the answer`() {
        answer(403, "<Error><Code>SignatureDoesNotMatch</Code><StringToSign>secret parts</StringToSign></Error>")

        val failure = runCatching { server.client().list("") }.exceptionOrNull()

        assertTrue(failure is IOException)
        assertEquals("S3 answered 403", failure?.message)
    }

    @Test
    fun `a wrong or expired key asks for a new sign-in`() {
        listOf("InvalidAccessKeyId", "SignatureDoesNotMatch", "ExpiredToken").forEach { code ->
            answer(403, "<?xml version=\"1.0\"?><Error><Code>$code</Code><Message>x</Message></Error>")

            assertEquals(StorageProblem.SIGN_IN_NEEDED, problemOf { server.client().list("") })
        }
    }

    @Test
    fun `a key with no right to read is not allowed`() {
        listOf("AccessDenied", "AllAccessDisabled", "AccountProblem").forEach { code ->
            answer(403, "<Error><Code>$code</Code><Message>x</Message></Error>")

            assertEquals(StorageProblem.NOT_ALLOWED, problemOf { server.client().list("") })
        }
    }

    @Test
    fun `a refusal with no S3 code, such as the page of a captive portal, is a plain failure`() {
        listOf(401, 403).forEach { status ->
            answer(status, "<html><body>Log in to the Wi-Fi</body></html>")

            val failure = runCatching { server.client().open("a.mp3", ByteRange()) }.exceptionOrNull()

            assertTrue("$status", failure is S3HttpException && failure.code == status)
        }
        answer(403)
        assertTrue(runCatching { server.client().list("") }.exceptionOrNull() is S3HttpException)
    }

    @Test
    fun `slow down is a limit, and a server fault is a plain failure`() {
        answer(503, "<Error><Code>SlowDown</Code></Error>")
        assertEquals(StorageProblem.LIMIT, problemOf { server.client().list("") })

        answer(500, "<Error><Code>InternalError</Code></Error>")
        val failure = runCatching { server.client().list("") }.exceptionOrNull()
        assertTrue(failure is IOException && failure !is StorageException)
    }

    @Test
    fun `the text of a refusal never holds the key, the signature or the address`() {
        answer(
            403,
            "<Error><Code>InvalidAccessKeyId</Code>" +
                "<AWSAccessKeyId>${testConnection.accessKeyId}</AWSAccessKeyId></Error>",
        )

        val failure = runCatching { server.client().open("Rock/a.mp3", ByteRange()) }.exceptionOrNull()
        val text = generateSequence(failure) { it.cause }.joinToString { it.message.orEmpty() }

        listOf(testConnection.accessKeyId, testConnection.secretAccessKey, "Rock", "Signature", server.hostName)
            .forEach { assertFalse("The text holds $it", text.contains(it)) }
    }

    private fun problemOf(call: () -> Unit): StorageProblem? =
        (runCatching(call).exceptionOrNull() as? StorageException)?.problem

    @Test
    fun `AWS is reached on the bucket host, a bucket with a dot and another service with the bucket in the path`() {
        assertEquals(
            S3Client.BucketBase("https", "songs.s3.ap-south-1.amazonaws.com", null, ""),
            S3Client.BucketBase.of(testConnection),
        )
        assertEquals(
            S3Client.BucketBase("https", "s3.ap-south-1.amazonaws.com", null, "/my.songs"),
            S3Client.BucketBase.of(testConnection.copy(bucket = "my.songs")),
        )
        assertEquals(
            S3Client.BucketBase("https", "r2.example.com", 8443, "/songs"),
            S3Client.BucketBase.of(testConnection.copy(endpoint = "r2.example.com:8443")),
        )
    }
}
