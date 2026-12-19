/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3

import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Signs a request to S3 with AWS Signature Version 4, as the AWS documentation "Authenticating
 * requests: using the Authorization header" describes it. Written here and not taken from the AWS
 * SDK, which is large for the two calls the app makes.
 *
 * The path is given as it is, not encoded; [encodePath] makes the form that is sent and signed, so
 * the two can never differ.
 */
internal class SigV4Signer(
    private val accessKeyId: String,
    private val secretAccessKey: String,
    private val region: String,
) {
    /**
     * The headers to send: [headers] (with `host`), plus `x-amz-date`, `x-amz-content-sha256` and
     * `Authorization`. Every header given is signed. The body of a GET is empty.
     */
    fun sign(
        method: String,
        path: String,
        query: Map<String, String>,
        headers: Map<String, String>,
        now: Instant,
    ): Map<String, String> {
        val amzDate = AMZ_DATE.format(now)
        val day = amzDate.take(DAY_LENGTH)
        val all = headers.mapKeys { it.key.lowercase() }.mapValues { it.value.trim() } +
            mapOf("x-amz-date" to amzDate, "x-amz-content-sha256" to EMPTY_HASH)
        val sorted = all.toSortedMap()
        val signedHeaders = sorted.keys.joinToString(";")
        val canonical = listOf(
            method,
            encodePath(path),
            canonicalQuery(query),
            sorted.entries.joinToString("") { "${it.key}:${it.value}\n" },
            signedHeaders,
            EMPTY_HASH,
        ).joinToString("\n")
        val scope = "$day/$region/$SERVICE/aws4_request"
        val toSign = listOf(ALGORITHM, amzDate, scope, hex(sha256(canonical.toByteArray()))).joinToString("\n")
        val key = listOf(day, region, SERVICE, "aws4_request")
            .fold("AWS4$secretAccessKey".toByteArray()) { last, part -> hmac(last, part) }
        val signature = hex(hmac(key, toSign))
        val credential = "Credential=$accessKeyId/$scope"
        val authorization = "$ALGORITHM $credential, SignedHeaders=$signedHeaders, Signature=$signature"
        return all + ("Authorization" to authorization)
    }

    companion object {
        private const val ALGORITHM = "AWS4-HMAC-SHA256"
        private const val SERVICE = "s3"
        private const val DAY_LENGTH = 8

        /** The SHA-256 of an empty body. */
        const val EMPTY_HASH = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"

        private val AMZ_DATE = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)

        /** The path as S3 wants it: each byte but a letter, a digit, `-`, `_`, `.`, `~` and `/` percent encoded. */
        fun encodePath(path: String): String = encode(path, keepSlash = true)

        /** The query sorted by name, names and values encoded, `/` too. */
        fun canonicalQuery(query: Map<String, String>): String = query.entries
            .map { encode(it.key, keepSlash = false) to encode(it.value, keepSlash = false) }
            .sortedWith(compareBy({ it.first }, { it.second }))
            .joinToString("&") { "${it.first}=${it.second}" }

        private fun encode(text: String, keepSlash: Boolean): String = buildString {
            text.toByteArray(Charsets.UTF_8).forEach { byte ->
                val char = (byte.toInt() and BYTE_MASK).toChar()
                if (char.isUnreserved() ||
                    (keepSlash && char == '/')
                ) {
                    append(char)
                } else {
                    append("%%%02X".format(byte.toInt() and BYTE_MASK))
                }
            }
        }

        private fun Char.isUnreserved() = this in 'A'..'Z' || this in 'a'..'z' || this in '0'..'9' || this in "-_.~"

        private fun sha256(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)

        private fun hmac(key: ByteArray, text: String): ByteArray =
            Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }.doFinal(text.toByteArray())

        private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it.toInt() and BYTE_MASK) }

        private const val BYTE_MASK = 0xFF
    }
}
