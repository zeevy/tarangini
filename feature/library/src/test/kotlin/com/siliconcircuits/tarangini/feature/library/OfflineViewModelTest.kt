/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library

import com.siliconcircuits.tarangini.core.testing.MainDispatcherRule
import com.siliconcircuits.tarangini.core.testing.library.FakeSongDownloads
import com.siliconcircuits.tarangini.core.testing.playback.FakeNetworkState
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class OfflineViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val network = FakeNetworkState()

    @Test
    fun `it is not offline while a network is up`() = runTest {
        val viewModel = OfflineViewModel(network, FakeSongDownloads())

        assertEquals(false, viewModel.offline.value)
    }

    @Test
    fun `it follows the network when it goes and comes back`() = runTest {
        val viewModel = OfflineViewModel(network, FakeSongDownloads())
        // The value is shared only while somebody collects it.
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.offline.collect {} }

        network.online.value = false
        assertEquals(true, viewModel.offline.value)
        network.online.value = true
        assertEquals(false, viewModel.offline.value)
    }

    @Test
    fun `it starts offline when the phone has no network at the start`() = runTest {
        network.online.value = false

        assertEquals(true, OfflineViewModel(network, FakeSongDownloads()).offline.value)
    }

    @Test
    fun `with no cloud source the strip never shows, also offline`() = runTest {
        network.online.value = false
        val viewModel = OfflineViewModel(network, FakeSongDownloads(isAvailable = false))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.offline.collect {} }

        assertEquals(false, viewModel.offline.value)
    }
}
