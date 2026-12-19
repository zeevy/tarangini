/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.session

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * True while the phone is connected to Android Auto, or while the app runs on the car itself.
 *
 * The controllers of the media session cannot tell this. Android Auto reaches the session as a
 * browser of the old kind, and Android never says when such a browser leaves, so it would still count
 * after the phone left the car. So Android Auto is asked, the way the car library of AndroidX asks it.
 * Collect it on the main thread, so the receiver is gone as soon as the collector is. Only the question to
 * Android Auto is asked on [io].
 */
internal fun Context.carConnected(io: CoroutineDispatcher): Flow<Boolean> =
    carNews().conflate().map { withContext(io) { isInCar() } }.distinctUntilChanged()

/** One value at the start, and one each time Android Auto says that the connection changed. */
private fun Context.carNews(): Flow<Unit> = callbackFlow {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            trySend(Unit)
        }
    }
    // Android Auto sends it, so the receiver is open to other apps. It only makes the app ask again.
    val news = IntentFilter(CAR_CONNECTION_UPDATED)
    ContextCompat.registerReceiver(this@carNews, receiver, news, ContextCompat.RECEIVER_EXPORTED)
    trySend(Unit)
    awaitClose { unregisterReceiver(receiver) }
}

private fun Context.isInCar(): Boolean =
    packageManager.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE) || isProjecting()

/** Whether Android Auto shows this phone on a car screen. No answer counts as no. */
private fun Context.isProjecting(): Boolean = runCatching {
    contentResolver.query(CAR_CONNECTION, arrayOf(CAR_CONNECTION_STATE), null, null, null)?.use { answer ->
        val column = answer.getColumnIndex(CAR_CONNECTION_STATE)
        column >= 0 && answer.moveToFirst() && answer.getInt(column) != NOT_CONNECTED
    }
}.getOrNull() == true

// The names of androidx.car.app.connection.CarConnection.
private val CAR_CONNECTION: Uri = Uri.parse("content://androidx.car.app.connection")
private const val CAR_CONNECTION_STATE = "CarConnectionState"
private const val CAR_CONNECTION_UPDATED = "androidx.car.app.connection.action.CAR_CONNECTION_UPDATED"
private const val NOT_CONNECTED = 0
