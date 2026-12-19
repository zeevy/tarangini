/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.stats

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * [MobileCheck] from the connectivity service. The permission ACCESS_NETWORK_STATE is declared by the app.
 * When Android refuses the call, the answer is "not mobile".
 */
internal class ConnectivityMobileCheck @Inject constructor(@ApplicationContext context: Context) : MobileCheck {
    private val manager: ConnectivityManager? = context.getSystemService(ConnectivityManager::class.java)

    @SuppressLint("MissingPermission")
    override fun isMobile(): Boolean = try {
        val capabilities = manager?.activeNetwork?.let(manager::getNetworkCapabilities)
        capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true &&
            !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    } catch (@Suppress("SwallowedException") refused: SecurityException) {
        false
    }
}
