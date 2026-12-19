/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.network

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.siliconcircuits.tarangini.core.domain.network.NetworkState
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * [NetworkState] from the connectivity service of Android. The permission ACCESS_NETWORK_STATE is
 * normal: it is given at install and reads no data of the person. When Android still refuses the
 * call, the answer is "online", so no screen shows a false offline notice.
 */
@Singleton
internal class ConnectivityNetworkState @Inject constructor(@ApplicationContext context: Context) : NetworkState {
    private val manager: ConnectivityManager? = context.getSystemService(ConnectivityManager::class.java)

    @SuppressLint("MissingPermission")
    override fun isOnline(): Boolean = try {
        val capabilities = manager?.activeNetwork?.let(manager::getNetworkCapabilities)
        manager == null || capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    } catch (_: SecurityException) {
        true
    }

    @SuppressLint("MissingPermission")
    override fun changes(): Flow<Boolean> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(isOnline())
            }

            override fun onLost(network: Network) {
                trySend(isOnline())
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                trySend(isOnline())
            }
        }
        val registered = try {
            manager?.registerDefaultNetworkCallback(callback)
            manager != null
        } catch (_: SecurityException) {
            false
        }
        trySend(isOnline())
        awaitClose { if (registered) manager?.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()
}
