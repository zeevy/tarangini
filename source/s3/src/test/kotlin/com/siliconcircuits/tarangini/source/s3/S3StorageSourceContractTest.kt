/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3

import com.siliconcircuits.tarangini.core.domain.storage.StorageSource
import com.siliconcircuits.tarangini.core.testing.storage.StorageSourceContract
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The S3 source keeps the rules of every source, against a small bucket with a folder of the connection. */
// The listing is read with the XML parser of Android.
@RunWith(RobolectricTestRunner::class)
class S3StorageSourceContractTest : StorageSourceContract() {
    private val bucket = FakeBucket()
    private val server = MockWebServer().apply {
        dispatcher = bucket
        start()
    }
    private val connections =
        S3Connections(File(Files.createTempDirectory("s3").toFile(), "c.properties"), PlainSealer())

    @After
    fun stop() = server.close()

    // The test dispatcher runs the calls at once, on the thread of the test.
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun sourceWith(files: Map<String, ByteArray>): StorageSource {
        // A folder of the connection makes the paths differ from the names of the contract.
        connections.save(testConnection.copy(folder = FOLDER))
        files.forEach { (name, bytes) -> bucket.objects["$FOLDER/$name"] = bytes }
        return S3StorageSource(connections, { server.client(it) }, UnconfinedTestDispatcher())
    }

    override fun removeFile(name: String) {
        bucket.objects.remove("$FOLDER/$name")
    }

    override fun makeUnreadable() {
        bucket.failing = true
    }

    private companion object {
        const val FOLDER = "music"
    }
}
