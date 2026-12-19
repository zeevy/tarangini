/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.session

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class CarConnectedTest {
    private val context = RuntimeEnvironment.getApplication()

    private fun androidAuto(): FakeCarHost =
        Robolectric.buildContentProvider(FakeCarHost::class.java).create("androidx.car.app.connection").get()

    private fun TestScope.watch(): MutableList<Boolean> {
        val seen = mutableListOf<Boolean>()
        backgroundScope.launch { context.carConnected(UnconfinedTestDispatcher(testScheduler)).toList(seen) }
        runCurrent()
        return seen
    }

    private fun TestScope.carHostTells() {
        context.sendBroadcast(Intent("androidx.car.app.connection.action.CAR_CONNECTION_UPDATED"))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        runCurrent()
    }

    @Test
    fun `a phone with no Android Auto is not in a car`() = runTest {
        assertEquals(listOf(false), watch())
    }

    @Test
    fun `Android Auto connecting and leaving is followed`() = runTest {
        val host = androidAuto()
        val seen = watch()

        host.state = PROJECTION
        carHostTells()
        // A second word of the same state, as with a second car app, changes nothing.
        carHostTells()
        host.state = NOT_CONNECTED
        carHostTells()

        assertEquals(listOf(false, true, false), seen)
    }

    @Test
    fun `a car that was connected before the app started counts`() = runTest {
        androidAuto().state = PROJECTION

        assertEquals(listOf(true), watch())
    }

    @Test
    fun `a car head unit that runs the app itself is a car`() = runTest {
        shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_AUTOMOTIVE, true)

        assertEquals(listOf(true), watch())
    }

    private companion object {
        const val NOT_CONNECTED = 0
        const val PROJECTION = 2
    }
}

/** What Android Auto answers when it is asked whether the phone is connected to a car. */
class FakeCarHost : ContentProvider() {
    var state = 0

    override fun onCreate() = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor = MatrixCursor(arrayOf("CarConnectionState")).apply { addRow(arrayOf(state)) }

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}
