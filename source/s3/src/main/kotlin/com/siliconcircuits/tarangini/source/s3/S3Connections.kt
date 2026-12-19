/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3

import android.content.Context
import android.util.Base64
import com.siliconcircuits.tarangini.source.s3.cloud.Sealer
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.Properties
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Keeps the one S3 connection in a file of the no backup folder. The secret key is sealed by
 * [Sealer]; the other parts are no secret. A file that cannot be read, or a secret that cannot be
 * opened, counts as no connection: the person sets it up again.
 */
@Singleton
internal class S3Connections internal constructor(private val file: File, private val sealer: Sealer) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        sealer: Sealer,
    ) : this(File(context.noBackupFilesDir, FILE), sealer)

    private val current = MutableStateFlow<S3Connection?>(null)
    private var loaded = false

    /** The connection, or null when none is set up. */
    fun connection(): StateFlow<S3Connection?> {
        load()
        return current.asStateFlow()
    }

    /** Saves [connection] in place of the one before. */
    @Synchronized
    fun save(connection: S3Connection) {
        val sealed = Base64.encodeToString(sealer.seal(connection.secretAccessKey.toByteArray()), Base64.NO_WRAP)
        val properties = Properties().apply {
            setProperty(BUCKET, connection.bucket)
            setProperty(REGION, connection.region)
            connection.endpoint?.let { setProperty(ENDPOINT, it) }
            setProperty(FOLDER, connection.folder)
            setProperty(ACCESS_KEY, connection.accessKeyId)
            setProperty(SECRET, sealed)
        }
        // Written to a new file first, so a failure halfway leaves the old connection whole.
        val next = File(file.parentFile, "${file.name}.new")
        next.outputStream().use { properties.store(it, null) }
        check(next.renameTo(file)) { "The S3 connection could not be saved" }
        loaded = true
        current.value = connection
    }

    /** Removes the connection. */
    @Synchronized
    fun remove() {
        file.delete()
        loaded = true
        current.value = null
    }

    @Synchronized
    private fun load() {
        if (loaded) return
        loaded = true
        current.value = runCatching { read() }.getOrNull()
    }

    private fun read(): S3Connection? {
        val properties = Properties().apply { if (file.exists()) file.inputStream().use { load(it) } }
        val secret =
            properties.getProperty(SECRET)?.let { sealer.open(Base64.decode(it, Base64.NO_WRAP)) } ?: return null
        return S3Connection(
            bucket = properties.getProperty(BUCKET).orEmpty(),
            region = properties.getProperty(REGION).orEmpty(),
            endpoint = properties.getProperty(ENDPOINT),
            folder = properties.getProperty(FOLDER).orEmpty(),
            accessKeyId = properties.getProperty(ACCESS_KEY).orEmpty(),
            secretAccessKey = String(secret),
        ).takeIf { it.problem() == null }
    }

    /** The name of the file and of the Keystore key. Neither may change. */
    companion object {
        /** The Keystore alias that seals the secret key. */
        const val KEY_ALIAS = "tarangini_s3"

        private const val FILE = "s3_connection.properties"
        private const val BUCKET = "bucket"
        private const val REGION = "region"
        private const val ENDPOINT = "endpoint"
        private const val FOLDER = "folder"
        private const val ACCESS_KEY = "access_key_id"
        private const val SECRET = "secret_access_key_sealed"
    }
}
