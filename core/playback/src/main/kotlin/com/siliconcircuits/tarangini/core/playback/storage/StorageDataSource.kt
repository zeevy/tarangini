/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.storage

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import com.siliconcircuits.tarangini.core.domain.stats.DataCounter
import com.siliconcircuits.tarangini.core.domain.stats.DataKind
import com.siliconcircuits.tarangini.core.domain.storage.ByteRange
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.domain.storage.StorageException
import com.siliconcircuits.tarangini.core.domain.storage.StorageFile
import com.siliconcircuits.tarangini.core.domain.storage.StorageProblem
import com.siliconcircuits.tarangini.core.domain.storage.StorageSource
import com.siliconcircuits.tarangini.core.domain.storage.StorageSources
import com.siliconcircuits.tarangini.core.domain.storage.storageProblem
import com.siliconcircuits.tarangini.core.playback.source.RefusedAddressException
import com.siliconcircuits.tarangini.core.playback.source.isStorageAddress
import java.io.FileNotFoundException
import java.io.IOException

/** Makes a [StorageDataSource] for each load. [sources] is asked at each open, so a source added later is found. */
// The data source classes of Media3 are API that may still change.
@OptIn(UnstableApi::class)
internal fun storageDataSourceFactory(
    counter: DataCounter? = null,
    kind: DataKind = DataKind.STREAM,
    sources: () -> StorageSources,
): DataSource.Factory = DataSource.Factory { StorageDataSource(sources, counter = counter, kind = kind) }

/**
 * Reads a file of a storage source for the player, through the source's `open` with the range the
 * player asks for. The player needs the size of the file to jump in an MP3, so the length of the
 * load is worked out from the size the source tells.
 *
 * A load with a known length (a range, or the size the source tells) stops at that length. When no
 * length is known, a load stops with a [SizeLimitException] after [maxUnknownBytes], so a source
 * that never ends cannot fill the phone.
 *
 * Failures come as the error codes the player knows: a file that is gone as "file not found", so
 * the player goes on with the next song, a refused key or read as [ERROR_CODE_SIGN_IN_NEEDED] or
 * [ERROR_CODE_NOT_ALLOWED], and any other failure of a source as a network failure.
 */
// The data source classes of Media3 are API that may still change.
@OptIn(UnstableApi::class)
internal class StorageDataSource(
    private val sources: () -> StorageSources,
    private val maxUnknownBytes: Long = MAX_UNKNOWN_BYTES,
    private val counter: DataCounter? = null,
    private val kind: DataKind = DataKind.STREAM,
) : BaseDataSource(true) {
    private var readTotal = 0L
    private var file: StorageFile? = null

    /** The size of the whole open file as the source tells it, or null when it tells none. */
    val totalBytes: Long? get() = file?.totalBytes
    private var uri: Uri? = null
    private var bytesLeft = C.LENGTH_UNSET.toLong()
    private var opened = false

    override fun open(dataSpec: DataSpec): Long {
        val address = StorageAddress.parse(dataSpec.uri.toString()) ?: throw RefusedAddressException()
        val source = sources().byId(address.sourceId)
            ?: throw DataSourceException(PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND)
        uri = dataSpec.uri
        transferInitializing(dataSpec)
        val length = dataSpec.length.takeIf { it != C.LENGTH_UNSET.toLong() }
        val stream = openFrom(source, address.path, ByteRange(dataSpec.position, length))
        file = stream
        readTotal = 0
        bytesLeft = length ?: stream.totalBytes?.let { it - dataSpec.position } ?: C.LENGTH_UNSET.toLong()
        if (bytesLeft < 0 && bytesLeft != C.LENGTH_UNSET.toLong()) {
            throw DataSourceException(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE)
        }
        opened = true
        transferStarted(dataSpec)
        return bytesLeft
    }

    private fun openFrom(source: StorageSource, path: String, range: ByteRange): StorageFile = try {
        source.open(path, range)
    } catch (gone: FileNotFoundException) {
        throw DataSourceException(withoutText(gone), PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND)
    } catch (@Suppress("TooGenericExceptionCaught") failure: Exception) {
        throw DataSourceException(withoutText(failure), errorCodeOf(failure))
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int = when {
        length == 0 -> 0
        bytesLeft == 0L -> C.RESULT_END_OF_INPUT
        else -> readSome(buffer, offset, length)
    }

    private fun readSome(buffer: ByteArray, offset: Int, length: Int): Int {
        val unbounded = bytesLeft == C.LENGTH_UNSET.toLong()
        // At the limit one byte is read to tell the end of the file from more data.
        val wanted = if (unbounded) {
            minOf(length.toLong(), maxOf(maxUnknownBytes - readTotal, 1L)).toInt()
        } else {
            minOf(length.toLong(), bytesLeft).toInt()
        }
        val read = try {
            checkNotNull(file) { "Read before open" }.read(buffer, offset, wanted)
        } catch (@Suppress("TooGenericExceptionCaught") failure: Exception) {
            throw DataSourceException(withoutText(failure), errorCodeOf(failure))
        }
        if (read >= 0) {
            if (unbounded) {
                readTotal += read
                if (readTotal > maxUnknownBytes) throw SizeLimitException()
            } else {
                bytesLeft -= read
            }
            bytesTransferred(read)
            // Only bytes that come from the storage reach this class: the caches in front of it answer a hit.
            counter?.add(kind, read.toLong())
        }
        return if (read < 0) C.RESULT_END_OF_INPUT else read
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        uri = null
        try {
            file?.close()
        } catch (@Suppress("TooGenericExceptionCaught") failure: Exception) {
            throw DataSourceException(withoutText(failure), PlaybackException.ERROR_CODE_IO_UNSPECIFIED)
        } finally {
            file = null
            if (opened) {
                opened = false
                transferEnded()
            }
        }
    }
}

/**
 * A copy of a failure of a source that keeps only its class name and its [StorageProblem]. A source
 * may put a key or a signed address in the text of its exception, and the text of a cause reaches the log.
 */
// A storage source module can fail with any exception; none of its text may reach the log.
private fun withoutText(failure: Exception): IOException {
    val text = "Storage source failed: ${failure.javaClass.name}"
    return failure.storageProblem()?.let { StorageException(it, text) } ?: IOException(text)
}

/** The player error code of a failure that is not "file not found". */
private fun errorCodeOf(failure: Exception): Int = when (failure.storageProblem()) {
    StorageProblem.SIGN_IN_NEEDED -> ERROR_CODE_SIGN_IN_NEEDED

    StorageProblem.NOT_ALLOWED -> ERROR_CODE_NOT_ALLOWED

    // A limit passes with time, as a drop of the network does.
    StorageProblem.LIMIT, null -> PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
}

/** The player error when a storage refused the key: the person has to enter it again. Not tried again. */
internal const val ERROR_CODE_SIGN_IN_NEEDED = PlaybackException.CUSTOM_ERROR_CODE_BASE + 1

/** The player error when a storage refused to give a file to a key that works. Not tried again. */
internal const val ERROR_CODE_NOT_ALLOWED = PlaybackException.CUSTOM_ERROR_CODE_BASE + 2

/** A load with no known size went past the limit. It has no text from the source. */
internal class SizeLimitException : IOException("The file is larger than the limit")

/** The most a load of unknown size reads: 2 GiB, far above any song, so only a stream that never ends reaches it. */
internal const val MAX_UNKNOWN_BYTES = 2L * 1024 * 1024 * 1024
