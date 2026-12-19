/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3.setup

import com.siliconcircuits.tarangini.core.testing.MainDispatcherRule
import com.siliconcircuits.tarangini.source.s3.PlainSealer
import com.siliconcircuits.tarangini.source.s3.S3Connections
import com.siliconcircuits.tarangini.source.s3.client
import com.siliconcircuits.tarangini.source.s3.listing
import com.siliconcircuits.tarangini.source.s3.testConnection
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class S3SettingsViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val server = MockWebServer().apply { start() }
    private val connections =
        S3Connections(File(Files.createTempDirectory("s3").toFile(), "c.properties"), PlainSealer())
    private var refreshes = 0
    private val asked = ArrayList<String>()
    private var regionAnswer: String? = "eu-west-1"

    @After
    fun stop() = server.close()

    private fun viewModel(client: MockWebServer = server) = S3SettingsViewModel(
        connections,
        { refreshes++ },
        { client.client(it) },
        { bucket ->
            asked += bucket
            regionAnswer
        },
        mainDispatcher.dispatcher,
    )

    private fun S3SettingsViewModel.fillBucket() {
        setBucket(testConnection.bucket)
        form.region = testConnection.region
    }

    private fun S3SettingsViewModel.fillKey() {
        form.accessKeyId = testConnection.accessKeyId
        form.secret = testConnection.secretAccessKey
    }

    /** Walks the three steps with a bucket that answers as [answer]. */
    private fun S3SettingsViewModel.walk() {
        fillBucket()
        fillKey()
        next()
        next()
    }

    private fun answer(code: Int) = server.enqueue(MockResponse.Builder().code(code).build())

    @Test
    fun `the region of a bucket is found and shown`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        viewModel.begin(other = false)

        viewModel.setBucket("songs")
        viewModel.findRegion()?.join()

        assertEquals(S3Region.Found("eu-west-1"), viewModel.state.value.region)
        assertEquals("eu-west-1", viewModel.form.region)
        assertEquals(listOf("songs"), asked)
    }

    @Test
    fun `a region that is not found leaves the picker and the next tap goes on with the picked region`() =
        runTest(mainDispatcher.dispatcher) {
            regionAnswer = null
            val viewModel = viewModel()
            viewModel.begin(other = false)
            viewModel.setBucket("songs")

            viewModel.next()
            assertEquals(S3Region.NotFound, viewModel.state.value.region)
            assertEquals(S3Step.BUCKET, viewModel.state.value.step)

            viewModel.form.region = "ap-south-1"
            viewModel.next()
            assertEquals(S3Step.KEY, viewModel.state.value.step)
            assertEquals(1, asked.size)
        }

    @Test
    fun `a bucket name of the wrong form is not asked and the step stays`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        viewModel.begin(other = false)
        viewModel.setBucket("Bad Bucket")

        assertNull(viewModel.findRegion())
        viewModel.next()

        assertTrue(asked.isEmpty())
        assertEquals(S3Step.BUCKET, viewModel.state.value.step)
        assertTrue(viewModel.state.value.showWrong)
    }

    @Test
    fun `another S3 service never detects the region`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        viewModel.begin(other = true)
        viewModel.fillBucket()
        viewModel.form.endpoint = "r2.example.com"

        assertNull(viewModel.findRegion())
        viewModel.next()

        assertTrue(asked.isEmpty())
        assertEquals(S3Step.KEY, viewModel.state.value.step)
    }

    @Test
    fun `a new bucket name forgets the region of the old one`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        viewModel.begin(other = false)
        viewModel.setBucket("songs")
        viewModel.findRegion()?.join()

        viewModel.setBucket("music")

        assertEquals(S3Region.Idle, viewModel.state.value.region)
    }

    @Test
    fun `a key of the wrong form keeps the key step`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        viewModel.begin(other = false)
        viewModel.fillBucket()
        viewModel.next()
        viewModel.form.accessKeyId = "short"

        viewModel.next()

        assertEquals(S3Step.KEY, viewModel.state.value.step)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `a missing bucket fails with its cause and saves nothing`() = runTest(mainDispatcher.dispatcher) {
        answer(404)
        val viewModel = viewModel().apply { begin(false) }

        viewModel.walk()
        advanceUntilIdle()

        assertEquals(S3Test.Failed(S3Cause.NO_BUCKET, bucketReached = false), viewModel.state.value.test)
        assertEquals(S3Step.BUCKET, S3Cause.NO_BUCKET.fault)
        assertNull(connections.connection().value)
        assertEquals(0, refreshes)
    }

    @Test
    fun `a bare 401 with no S3 code still counts as a refused key`() = runTest(mainDispatcher.dispatcher) {
        answer(401)
        val viewModel = viewModel().apply { begin(false) }

        viewModel.walk()
        advanceUntilIdle()

        assertEquals(S3Test.Failed(S3Cause.KEY_REFUSED, bucketReached = true), viewModel.state.value.test)
        assertNull(connections.connection().value)
    }

    @Test
    fun `a refused key fails with its cause and saves nothing`() = runTest(mainDispatcher.dispatcher) {
        answer(403)
        val viewModel = viewModel().apply { begin(false) }

        viewModel.walk()
        advanceUntilIdle()

        assertEquals(S3Test.Failed(S3Cause.KEY_REFUSED, bucketReached = true), viewModel.state.value.test)
        assertEquals(S3Step.KEY, S3Cause.KEY_REFUSED.fault)
        assertNull(connections.connection().value)
        assertEquals(0, refreshes)
    }

    @Test
    fun `no answer fails with its cause and saves nothing`() = runTest(mainDispatcher.dispatcher) {
        val dead = MockWebServer().apply {
            start()
            close()
        }
        val viewModel = viewModel(dead).apply { begin(false) }

        viewModel.walk()
        advanceUntilIdle()

        assertEquals(S3Test.Failed(S3Cause.NO_ANSWER, bucketReached = false), viewModel.state.value.test)
        assertNull(connections.connection().value)
        assertEquals(0, refreshes)
    }

    @Test
    fun `a server error counts as no answer`() = runTest(mainDispatcher.dispatcher) {
        answer(500)
        val viewModel = viewModel().apply { begin(false) }

        viewModel.walk()
        advanceUntilIdle()

        assertEquals(S3Test.Failed(S3Cause.NO_ANSWER, bucketReached = false), viewModel.state.value.test)
    }

    @Test
    fun `a bucket that answers is saved and the library is filled`() = runTest(mainDispatcher.dispatcher) {
        server.enqueue(MockResponse.Builder().body(listing(emptyList(), emptyMap())).build())
        val viewModel = viewModel().apply { begin(false) }

        viewModel.walk()
        advanceUntilIdle()

        assertEquals(S3Test.Passed, viewModel.state.value.test)
        // The region is the one that was found.
        assertEquals(testConnection.copy(region = "eu-west-1"), connections.connection().value)
        assertEquals(1, refreshes)
        assertEquals("", viewModel.form.secret)
    }

    @Test
    fun `an edit with an empty secret keeps the saved secret`() = runTest(mainDispatcher.dispatcher) {
        connections.save(testConnection)
        server.enqueue(MockResponse.Builder().body(listing(emptyList(), emptyMap())).build())
        val viewModel = viewModel()
        assertTrue(viewModel.state.value.editing)
        assertEquals(S3Region.Found(testConnection.region), viewModel.state.value.region)
        assertEquals("", viewModel.form.secret)

        viewModel.form.folder = "music/"
        viewModel.next()
        viewModel.next()
        advanceUntilIdle()

        assertEquals(S3Test.Passed, viewModel.state.value.test)
        assertEquals(testConnection.copy(folder = "music"), connections.connection().value)
        assertTrue(asked.isEmpty())
    }

    @Test
    fun `back goes one step back, and false at the first step`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel().apply { begin(false) }
        viewModel.fillBucket()
        viewModel.next()
        assertEquals(S3Step.KEY, viewModel.state.value.step)

        assertTrue(viewModel.back())
        assertEquals(S3Step.BUCKET, viewModel.state.value.step)
        assertEquals(false, viewModel.back())
    }

    @Test
    fun `the secret is not in the text of the connection`() {
        assertTrue(!testConnection.toString().contains(testConnection.secretAccessKey))
    }
}
