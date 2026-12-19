/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.testing.playback

import com.siliconcircuits.tarangini.core.domain.network.NetworkState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** A network state for tests. A test sets [online]; it starts online. */
class FakeNetworkState : NetworkState {
    /** Whether the phone has a network now. */
    val online = MutableStateFlow(true)

    override fun isOnline(): Boolean = online.value

    override fun changes(): Flow<Boolean> = online
}
