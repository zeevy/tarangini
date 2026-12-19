/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

/** The examples of the AWS documentation "Examples: signature calculations in AWS Signature Version 4" for S3. */
class SigV4SignerTest {
    private val signer = SigV4Signer("AKIAIOSFODNN7EXAMPLE", "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY", "us-east-1")
    private val time = Instant.parse("2013-05-24T00:00:00Z")

    private fun signatureOf(headers: Map<String, String>) =
        headers.getValue("Authorization").substringAfter("Signature=")

    @Test
    fun `the GET object example gives the signature of the documentation`() {
        val headers = signer.sign(
            "GET",
            "/test.txt",
            emptyMap(),
            mapOf("Host" to "examplebucket.s3.amazonaws.com", "Range" to "bytes=0-9"),
            time,
        )

        assertEquals("f0e8bdb87c964420e857bd35b5d6ed310bd44f0170aba48dd91039c6036bdb41", signatureOf(headers))
        assertEquals(
            "AWS4-HMAC-SHA256 Credential=AKIAIOSFODNN7EXAMPLE/20130524/us-east-1/s3/aws4_request, " +
                "SignedHeaders=host;range;x-amz-content-sha256;x-amz-date, " +
                "Signature=f0e8bdb87c964420e857bd35b5d6ed310bd44f0170aba48dd91039c6036bdb41",
            headers["Authorization"],
        )
    }

    @Test
    fun `the list objects example gives the signature of the documentation`() {
        val headers = signer.sign(
            "GET",
            "/",
            mapOf("max-keys" to "2", "prefix" to "J"),
            mapOf("Host" to "examplebucket.s3.amazonaws.com"),
            time,
        )

        assertEquals("34b48302e7b5fa45bde8084f4b7868a86f0a534bc59db6670ed5711ef69dc6f7", signatureOf(headers))
    }

    @Test
    fun `a path keeps its slashes and encodes every other mark, also in other scripts`() {
        assertEquals("/music/Rock%20and%20Roll/a%2Bb%3F.mp3", SigV4Signer.encodePath("/music/Rock and Roll/a+b?.mp3"))
        assertEquals("/%E0%B0%AA%E0%B0%BE%E0%B0%9F.mp3", SigV4Signer.encodePath("/పాట.mp3"))
    }

    @Test
    fun `a query is sorted and its slashes are encoded`() {
        assertEquals(
            "delimiter=%2F&list-type=2&prefix=a%20b%2F",
            SigV4Signer.canonicalQuery(mapOf("prefix" to "a b/", "list-type" to "2", "delimiter" to "/")),
        )
    }
}
