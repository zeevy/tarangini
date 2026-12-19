/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.stats

import com.siliconcircuits.tarangini.core.data.local.testDatabase
import com.siliconcircuits.tarangini.core.domain.stats.DataKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DefaultDataCounterTest {
    private val database = testDatabase()
    private var mobile = false

    @After
    fun closeDatabase() = database.close()

    private fun kotlinx.coroutines.test.TestScope.counter() =
        DefaultDataCounter(database.usageDao(), { 86_400_000L * 3 }, { mobile }, backgroundScope)

    @Test
    fun `bytes are written when the counter is flushed, split by kind and network`() = runTest {
        val counter = counter()

        counter.add(DataKind.STREAM, 100)
        counter.add(DataKind.STREAM, 50)
        mobile = true
        counter.add(DataKind.STREAM, 7)
        counter.add(DataKind.DOWNLOAD, 1_000)
        counter.flush()

        val sums = database.usageDao().dataSums(monthStart = 0).first().associate {
            (it.kind to it.network) to
                it.lifetime
        }
        assertEquals(
            mapOf(
                ("stream" to "wifi") to 150L,
                ("stream" to "mobile") to 7L,
                ("download" to "mobile") to 1_000L,
            ),
            sums,
        )
    }

    @Test
    fun `nothing is written for each read, only after the wait`() = runTest {
        // A scope with real time: the 30 seconds never pass during the test.
        val waiting = CoroutineScope(Job() + Dispatchers.Default)
        val counter = DefaultDataCounter(database.usageDao(), { 0L }, { false }, waiting)

        counter.add(DataKind.STREAM, 10)
        counter.add(DataKind.STREAM, 20)

        assertEquals(emptyList<Any>(), database.usageDao().dataSums(0).first())
        waiting.cancel()
    }

    @Test
    fun `only the days from the month start count for the month`() = runTest {
        val usage = database.usageDao()
        usage.addBytes(day = 5, kind = "stream", network = "wifi", bytes = 100)
        usage.addBytes(day = 40, kind = "stream", network = "wifi", bytes = 30)

        val row = usage.dataSums(monthStart = 30).first().single()

        assertEquals(130L, row.lifetime)
        assertEquals(30L, row.month)
    }

    @Test
    fun `zero or negative bytes add nothing`() = runTest {
        val counter = counter()

        counter.add(DataKind.STREAM, 0)
        counter.add(DataKind.STREAM, -5)
        counter.flush()

        assertEquals(emptyList<Any>(), database.usageDao().dataSums(0).first())
    }
}
