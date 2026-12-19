/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.network

import kotlinx.coroutines.flow.Flow

/**
 * Whether the phone has a network that reaches the internet. The offline strip of the Library and the
 * cover reads of cloud songs use it. It tells nothing else about the network.
 */
interface NetworkState {
    /** True when a network with internet is up now, or when this cannot be told. */
    fun isOnline(): Boolean

    /** The state now, then each change. It holds no duplicates. */
    fun changes(): Flow<Boolean>
}
