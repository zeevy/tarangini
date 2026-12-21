/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.service

import android.os.Bundle
import android.os.Looper
import android.os.Process
import androidx.media3.common.MediaLibraryInfo
import androidx.media3.session.MediaSession
import com.siliconcircuits.tarangini.core.playback.TestPlaybackApp
import java.lang.ref.WeakReference
import java.time.Duration
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = TestPlaybackApp::class)
class PlaybackServiceReleasedTest {
    private val app = RuntimeEnvironment.getApplication() as TestPlaybackApp

    private fun caller() = MediaSession.ControllerInfo.createTestOnlyControllerInfo(
        app.packageName,
        1,
        Process.myUid(),
        MediaLibraryInfo.VERSION_INT,
        MediaLibraryInfo.INTERFACE_VERSION,
        true,
        Bundle.EMPTY,
        true,
    )

    /**
     * Starts and ends a service. The session is handed back, as the system can keep the binder of a
     * session, and with it the session and its callback, long after the service ended.
     */
    private fun endedService(): Pair<Any, WeakReference<PlaybackService>> {
        val controller = Robolectric.buildService(PlaybackService::class.java).create()
        val session = requireNotNull(controller.get().onGetSession(caller()))
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        val service = WeakReference(controller.get())
        controller.destroy()
        return session to service
    }

    @Test
    fun `an ended service is not kept by the session that outlives it`() {
        val (session, service) = endedService()

        repeat(GC_ROUNDS) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
            System.gc()
            Thread.sleep(GC_PAUSE_MS)
        }

        assertNull("The session still holds the ended service: $session", service.get())
    }

    private companion object {
        const val GC_ROUNDS = 10
        const val GC_PAUSE_MS = 50L
    }
}
