/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.diagnostics

import android.os.Bundle
import android.os.Process
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaLibraryInfo
import androidx.media3.common.MediaMetadata
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.siliconcircuits.tarangini.core.playback.TestPlaybackApp
import com.siliconcircuits.tarangini.core.playback.service.PlaybackService
import com.siliconcircuits.tarangini.core.playback.session.PlaybackSessionCallback
import com.siliconcircuits.tarangini.core.testing.diagnostics.FakeUsageLog
import java.lang.reflect.Method
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = TestPlaybackApp::class)
class LoggedSessionCallbackTest {
    private val usage = FakeUsageLog()
    private val car = MediaSession.ControllerInfo.createTestOnlyControllerInfo(
        "com.google.android.projection.gearhead",
        1,
        Process.myUid() + 7,
        MediaLibraryInfo.VERSION_INT,
        MediaLibraryInfo.INTERFACE_VERSION,
        false,
        Bundle.EMPTY,
        true,
    )
    private val song = MediaItem.Builder()
        .setMediaId("song.1")
        .setMediaMetadata(MediaMetadata.Builder().setTitle("Raag Bhopali").build())
        .build()

    private val inner = object : MediaLibrarySession.Callback {
        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaItemsWithStartPosition> =
            if (mediaItems.single().requestMetadata.searchQuery == "zzz") {
                Futures.immediateFailedFuture(UnsupportedOperationException("Nothing in your library matches that"))
            } else {
                Futures.immediateFuture(MediaItemsWithStartPosition(listOf(song), 0, 0))
            }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> = Futures.immediateFuture(LibraryResult.ofItem(root, params))
    }
    private val root = MediaItem.Builder()
        .setMediaId("root")
        .setMediaMetadata(MediaMetadata.Builder().setIsBrowsable(true).setIsPlayable(false).build())
        .build()
    private val logged = LoggedSessionCallback(inner, usage)
    private val player = ExoPlayer.Builder(RuntimeEnvironment.getApplication()).build()
    private val session = MediaSession.Builder(RuntimeEnvironment.getApplication(), player).setId("test").build()

    @After
    fun release() {
        session.release()
        player.release()
    }

    private fun spoken(text: String) = MediaItem.Builder()
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setSearchQuery(text).build())
        .build()

    @Test
    fun `a spoken request is logged with the songs it found`() {
        val answer = logged.onSetMediaItems(session, car, listOf(spoken("raag bhoopali on tharangini")), 0, 0)

        assertEquals(song, answer.get().mediaItems.single())
        assertEquals(
            "queue.set caller=com.google.android.projection.gearhead items=1 spoken=raag bhoopali on tharangini " +
                "focus=null songs=1 first=Raag Bhopali",
            usage.events.single(),
        )
    }

    @Test
    fun `a request that found nothing is logged with its error`() {
        logged.onSetMediaItems(session, car, listOf(spoken("zzz")), 0, 0)

        assertEquals(
            "queue.set caller=com.google.android.projection.gearhead items=1 spoken=zzz focus=null " +
                "error=Nothing in your library matches that",
            usage.events.single(),
        )
    }

    @Test
    fun `the car gets the library root of the real callback`() {
        val service = Robolectric.buildService(PlaybackService::class.java).create().get()
        val librarySession = requireNotNull(service.onGetSession(car))

        val answer = logged.onGetLibraryRoot(librarySession, car, null)
        service.onDestroy()

        assertEquals("root", answer.get().value?.mediaId)
        assertEquals(listOf("car.root caller=com.google.android.projection.gearhead code=0"), usage.events)
    }

    @Test
    fun `every method of the Media3 callback is handed on`() {
        val declared = LoggedSessionCallback::class.java.declaredMethods.map { it.signature() }.toSet()
        val missing = MediaLibrarySession.Callback::class.java.methods
            .map { it.signature() }
            .filterNot { it in declared || it in KEPT_DEFAULTS }

        assertEquals(emptyList<String>(), missing)
    }

    @Test
    fun `the real callback does not change a method the wrapper leaves to Media3`() {
        val changed = PlaybackSessionCallback::class.java.declaredMethods.map { it.signature() }

        assertEquals(emptyList<String>(), changed.filter { it in KEPT_DEFAULTS })
    }

    private fun Method.signature() = name + parameterTypes.joinToString(",", "(", ")") { it.simpleName }

    private companion object {
        /** Media3 defaults that only call another overload, which the wrapper hands on. */
        val KEPT_DEFAULTS = setOf(
            "onConnectAsync(MediaSession,ControllerInfo)",
            "onCustomCommand(MediaSession,ControllerInfo,SessionCommand,Bundle,ProgressReporter)",
        )
    }
}
