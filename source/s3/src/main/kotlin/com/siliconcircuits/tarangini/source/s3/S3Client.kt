/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3

import android.util.Xml
import com.siliconcircuits.tarangini.core.domain.storage.ByteRange
import com.siliconcircuits.tarangini.core.domain.storage.StorageException
import com.siliconcircuits.tarangini.core.domain.storage.StorageFile
import com.siliconcircuits.tarangini.core.domain.storage.StorageProblem
import java.io.ByteArrayInputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.time.Instant
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.xmlpull.v1.XmlPullParser

/** One object or folder of a listing. [key] of a folder ends with `/`. */
internal data class S3Item(
    val key: String,
    val isFolder: Boolean,
    val sizeBytes: Long? = null,
    val modifiedMs: Long? = null,
)

/**
 * The two calls the app makes to S3: list one folder (ListObjectsV2 with `/` as the delimiter) and
 * read an object from an offset (GET with `Range`). Every request is signed by [SigV4Signer].
 *
 * AWS is reached as `https://<bucket>.s3.<region>.amazonaws.com`, or with the bucket in the path when
 * its name has a dot (a dot breaks the certificate of the bucket host) or when another service is set.
 *
 * @param base the place of the bucket; only tests give another one
 */
internal class S3Client(
    private val connection: S3Connection,
    private val http: OkHttpClient,
    private val base: BucketBase = BucketBase.of(connection),
    private val clock: () -> Instant = Instant::now,
) {
    private val signer = SigV4Signer(connection.accessKeyId, connection.secretAccessKey, connection.region)

    /** The folders and objects right under [prefix] (empty or ending with `/`), all pages up to [maxPages]. */
    fun list(prefix: String, maxPages: Int = MAX_PAGES): List<S3Item> {
        val items = ArrayList<S3Item>()
        var token: String? = null
        var pages = 0
        do {
            val query = buildMap {
                put("list-type", "2")
                put("delimiter", "/")
                put("prefix", prefix)
                token?.let { put("continuation-token", it) }
            }
            val page = call(key = null, query = query, extra = emptyMap()).use { response ->
                response.checkOk()
                parseListing(response.body.byteStream())
            }
            items += page.items
            token = page.nextToken
            pages++
        } while (token != null && pages < maxPages)
        return items
    }

    /**
     * Every object under [prefix] in one flat listing: no delimiter, so no request per folder. A page
     * has 1,000 keys. The read stops after [maxPages] pages; [FlatListing.cut] is true when it stopped
     * with pages left.
     */
    fun listAll(prefix: String, maxPages: Int = FLAT_MAX_PAGES): FlatListing {
        val items = ArrayList<S3Item>()
        var token: String? = null
        var pages = 0
        do {
            val query = buildMap {
                put("list-type", "2")
                put("prefix", prefix)
                token?.let { put("continuation-token", it) }
            }
            val page = call(key = null, query = query, extra = emptyMap()).use { response ->
                response.checkOk()
                parseListing(response.body.byteStream())
            }
            items += page.items
            token = page.nextToken
            pages++
        } while (token != null && pages < maxPages)
        return FlatListing(items, cut = token != null)
    }

    /** The object at [key] from [range] on. A place at or past the end gives an empty file. */
    fun open(key: String, range: ByteRange): StorageFile {
        val end = range.length?.let { range.offset + it - 1 }
        val header = "bytes=${range.offset}-${end ?: ""}"
        val response = call(key, emptyMap(), mapOf("Range" to header))
        return when (response.code) {
            HTTP_PARTIAL -> StorageFile(response.body.byteStream(), totalOf(response.header("Content-Range")))

            HTTP_OK -> {
                // The service sent the whole object: skip to the place asked for.
                val stream = response.body.byteStream()
                stream.skipFully(range.offset)
                StorageFile(stream, response.body.contentLength().takeIf { it >= 0 })
            }

            HTTP_RANGE_NOT_SATISFIABLE -> response.use {
                StorageFile(ByteArrayInputStream(ByteArray(0)), totalOf(it.header("Content-Range")))
            }

            else -> response.use {
                it.checkOk()
                error("not reached")
            }
        }
    }

    private fun call(key: String?, query: Map<String, String>, extra: Map<String, String>): Response {
        val path = base.path + "/" + (key ?: "")
        val signed = signer.sign("GET", path, query, extra + ("host" to base.hostHeader), clock())
        val url = HttpUrl.Builder()
            .scheme(base.scheme)
            .host(base.host)
            .apply { base.port?.let { port(it) } }
            .encodedPath(SigV4Signer.encodePath(path))
            .apply { if (query.isNotEmpty()) encodedQuery(SigV4Signer.canonicalQuery(query)) }
            .build()
        val request = Request.Builder().url(url).apply {
            // OkHttp sets the host header itself from the URL.
            signed.filterKeys { it != "host" }.forEach { (name, value) -> header(name, value) }
        }.build()
        return http.newCall(request).execute()
    }

    /** The place of the bucket: the scheme, host and port to call, and the path in front of every key. */
    data class BucketBase(val scheme: String, val host: String, val port: Int?, val path: String) {
        /** The value of the host header that is signed: the host, with the port when it is not the default. */
        val hostHeader: String get() = if (port == null) host else "$host:$port"

        companion object {
            fun of(connection: S3Connection): BucketBase {
                val endpoint = connection.endpoint
                return when {
                    endpoint != null -> {
                        val host = endpoint.substringBefore(':')
                        val port = endpoint.substringAfter(':', "").toIntOrNull()
                        BucketBase("https", host, port, "/${connection.bucket}")
                    }

                    '.' in connection.bucket ->
                        BucketBase("https", "s3.${connection.region}.amazonaws.com", null, "/${connection.bucket}")

                    else -> BucketBase("https", "${connection.bucket}.s3.${connection.region}.amazonaws.com", null, "")
                }
            }
        }
    }

    private companion object {
        const val MAX_PAGES = 50

        /**
         * Pages of a flat listing: 100 pages of 1,000 keys. A library at the 20,000 file limit with up
         * to four other keys for each song still fits; a bucket with more is walked folder by folder.
         */
        const val FLAT_MAX_PAGES = 100
        const val HTTP_OK = 200
        const val HTTP_PARTIAL = 206
        const val HTTP_NOT_FOUND = 404
        const val HTTP_RANGE_NOT_SATISFIABLE = 416

        fun Response.checkOk() {
            if (isSuccessful) return
            val errorCode = use { errorCodeOf(it) }
            // The text names only the code: an answer of S3 can echo parts of the request.
            if (code == HTTP_NOT_FOUND) throw FileNotFoundException("S3 has no such object or bucket")
            throw failureOf(code, errorCode)
        }

        /** The size of the whole object from a Content-Range such as `bytes 0-9/1234`, also past the end. */
        fun totalOf(contentRange: String?): Long? = contentRange?.substringAfterLast('/')?.toLongOrNull()

        fun InputStream.skipFully(count: Long) {
            var left = count
            while (left > 0) {
                val skipped = skip(left)
                if (skipped <= 0) {
                    if (read() == -1) return
                    left--
                } else {
                    left -= skipped
                }
            }
        }
    }
}

/** S3 answered with an error [code]. The text has only the code: an answer of S3 can echo the request. */
internal class S3HttpException(val code: Int) : IOException("S3 answered $code")

/**
 * The failure for an error answer of S3 with the HTTP [status] and the `Code` of its body. Only the
 * code decides: a wrong or expired key needs a new sign-in, a refusal of a key that works is "not
 * allowed", and SlowDown is a limit. Every other answer is a plain failure that a later try may get
 * past, also a 401 or 403 with no S3 code, which a proxy or the login page of a Wi-Fi can send. The
 * text has only the status, never the body: S3 can echo the key id or the signed request in it.
 */
internal fun failureOf(status: Int, errorCode: String?): IOException {
    val text = "S3 answered $status"
    return when (errorCode) {
        in SIGN_IN_CODES -> StorageException(StorageProblem.SIGN_IN_NEEDED, text)
        in NOT_ALLOWED_CODES -> StorageException(StorageProblem.NOT_ALLOWED, text)
        SLOW_DOWN -> StorageException(StorageProblem.LIMIT, text)
        else -> S3HttpException(status)
    }
}

/** The `Code` of an S3 error answer, read from its first bytes only, or null when it has none. */
private fun errorCodeOf(response: Response): String? = runCatching {
    val parser = Xml.newPullParser().apply {
        setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        setInput(response.peekBody(MAX_ERROR_BYTES).byteStream(), null)
    }
    var code: String? = null
    while (code == null && parser.next() != XmlPullParser.END_DOCUMENT) {
        if (parser.eventType == XmlPullParser.START_TAG && parser.name == "Code" && parser.depth == 2) {
            code = parser.nextText()
        }
    }
    code?.trim()?.takeIf { it.matches(CODE_FORM) }
}.getOrNull()

private const val SLOW_DOWN = "SlowDown"
private const val MAX_ERROR_BYTES = 8_192L
private val CODE_FORM = Regex("[A-Za-z]{1,64}")

/** The codes of a key that is wrong or ran out: the person has to enter it again. */
private val SIGN_IN_CODES = setOf(
    "InvalidAccessKeyId",
    "SignatureDoesNotMatch",
    "ExpiredToken",
    "InvalidToken",
    "TokenRefreshRequired",
)

/** The codes of a key that works but may not read: the person has to change its rights. */
private val NOT_ALLOWED_CODES = setOf("AccessDenied", "AllAccessDisabled", "AccountProblem")

/** What a flat listing found; [cut] is true when keys were left unread. */
internal class FlatListing(val items: List<S3Item>, val cut: Boolean)

/** One page of a listing. */
internal class ListingPage(val items: List<S3Item>, val nextToken: String?)

/** Reads a ListObjectsV2 answer: `Contents` (key, size, change time), `CommonPrefixes` and the next token. */
internal fun parseListing(xml: InputStream): ListingPage {
    val parser = Xml.newPullParser().apply {
        setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        setInput(xml, null)
    }
    val page = PageReader()
    while (parser.next() != XmlPullParser.END_DOCUMENT) {
        when (parser.eventType) {
            XmlPullParser.START_TAG -> page.path += parser.name
            XmlPullParser.TEXT -> page.text(parser.text)
            XmlPullParser.END_TAG -> page.end()
        }
    }
    return page.result()
}

/** Collects one listing page while the parser walks it: the tag path, the texts of an entry and what they make. */
private class PageReader {
    val path = ArrayList<String>()
    private val items = ArrayList<S3Item>()
    private val fields = HashMap<String, String>()
    private var token: String? = null
    private var truncated = false

    fun text(text: String) {
        path.lastOrNull()?.let { fields[it] = fields[it].orEmpty() + text }
    }

    fun end() {
        when (path.joinToString("/")) {
            "ListBucketResult/Contents" -> fields.toFile()?.let(items::add)
            "ListBucketResult/CommonPrefixes" -> fields["Prefix"]?.let { items += S3Item(it, isFolder = true) }
            "ListBucketResult/NextContinuationToken" -> token = fields["NextContinuationToken"]?.trim()
            "ListBucketResult/IsTruncated" -> truncated = fields["IsTruncated"]?.trim() == "true"
        }
        if (path.size <= 2) fields.clear()
        path.removeAt(path.lastIndex)
    }

    fun result() = ListingPage(items, token?.takeIf { truncated && it.isNotEmpty() })
}

/** The file of one `Contents` entry, or null when it names no key. */
private fun Map<String, String>.toFile(): S3Item? = get("Key")?.let { key ->
    S3Item(
        key = key,
        isFolder = false,
        sizeBytes = get("Size")?.trim()?.toLongOrNull(),
        modifiedMs = get("LastModified")?.trim()?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() },
    )
}
