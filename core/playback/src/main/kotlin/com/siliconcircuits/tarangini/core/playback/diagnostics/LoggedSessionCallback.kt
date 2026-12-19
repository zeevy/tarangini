/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.diagnostics

import android.content.Intent
import android.os.Bundle
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Rating
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.FutureCallback
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.siliconcircuits.tarangini.core.domain.diagnostics.UsageLog

/**
 * Puts every call of a session caller and its answer in the usage log, then hands the call on to
 * [inner] unchanged. It is used only when the log is on (the debug build), so the release build
 * runs [inner] alone.
 *
 * The log holds what a caller sent and what it got: the spoken text, the list it opened, how many
 * songs came back and the first title, or the error. Never a file path or a secret.
 *
 * Every method of the Media3 callback has a default body in Java, and Kotlin's `by` does not hand
 * those on. So each method is handed on here by hand. Only [onConnectAsync] and the
 * [onCustomCommand] with a progress reporter keep the Media3 default, which calls the overload
 * below. `LoggedSessionCallbackTest` fails when a method is missing.
 */
// The callback hands on Media3 calls that are API that may still change.
@OptIn(UnstableApi::class)
@Suppress("TooManyFunctions") // One override for each method of the Media3 callback.
internal class LoggedSessionCallback(private val inner: MediaLibrarySession.Callback, private val usage: UsageLog) :
    MediaLibrarySession.Callback {
    override fun onGetLibraryRoot(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<MediaItem>> = inner.onGetLibraryRoot(session, browser, params).logged(
        usage,
        "car.root",
        "caller" to browser.packageName,
    ) { result -> listOf("code" to result.resultCode) }

    override fun onGetItem(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        mediaId: String,
    ): ListenableFuture<LibraryResult<MediaItem>> = inner.onGetItem(session, browser, mediaId)

    override fun onSubscribe(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        parentId: String,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<Void>> = inner.onSubscribe(session, browser, parentId, params)

    override fun onUnsubscribe(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        parentId: String,
    ): ListenableFuture<LibraryResult<Void>> = inner.onUnsubscribe(session, browser, parentId)

    override fun onPostConnect(session: MediaSession, controller: MediaSession.ControllerInfo) =
        inner.onPostConnect(session, controller)

    override fun onPlayerCommandRequest(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        playerCommand: Int,
    ): Int = inner.onPlayerCommandRequest(session, controller, playerCommand)

    override fun onSetRating(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaId: String,
        rating: Rating,
    ): ListenableFuture<SessionResult> = inner.onSetRating(session, controller, mediaId, rating)

    override fun onSetRating(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        rating: Rating,
    ): ListenableFuture<SessionResult> = inner.onSetRating(session, controller, rating)

    override fun onPlaybackResumption(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
    ): ListenableFuture<MediaItemsWithStartPosition> = inner.onPlaybackResumption(mediaSession, controller)

    override fun onMediaButtonEvent(
        session: MediaSession,
        controllerInfo: MediaSession.ControllerInfo,
        intent: Intent,
    ): Boolean = inner.onMediaButtonEvent(session, controllerInfo, intent)

    override fun onConnect(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
    ): MediaSession.ConnectionResult = inner.onConnect(session, controller).also { result ->
        usage.record("caller.connect", "caller" to controller.packageName, "accepted" to result.isAccepted)
    }

    override fun onDisconnected(session: MediaSession, controller: MediaSession.ControllerInfo) {
        usage.record("caller.disconnect", "caller" to controller.packageName)
        inner.onDisconnected(session, controller)
    }

    override fun onPlayerInteractionFinished(
        session: MediaSession,
        controllerInfo: MediaSession.ControllerInfo,
        playerCommands: Player.Commands,
    ) {
        val commands = (0 until playerCommands.size()).map { playerCommands.get(it) }
        usage.record("caller.command", "caller" to controllerInfo.packageName, "commands" to commands)
        inner.onPlayerInteractionFinished(session, controllerInfo, playerCommands)
    }

    override fun onGetChildren(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        parentId: String,
        page: Int,
        pageSize: Int,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
        inner.onGetChildren(session, browser, parentId, page, pageSize, params).logged(
            usage,
            "car.list",
            "caller" to browser.packageName,
            "list" to parentId,
            "page" to page,
        ) { result -> listOf("code" to result.resultCode, "rows" to result.value?.size) }

    override fun onSearch(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        query: String,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<Void>> {
        usage.record("car.search", "caller" to browser.packageName, "text" to query)
        return inner.onSearch(session, browser, query, params)
    }

    override fun onGetSearchResult(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        query: String,
        page: Int,
        pageSize: Int,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
        inner.onGetSearchResult(session, browser, query, page, pageSize, params).logged(
            usage,
            "car.search.results",
            "caller" to browser.packageName,
            "text" to query,
        ) { result ->
            listOf("rows" to result.value?.size, "first" to result.value?.firstOrNull()?.mediaMetadata?.title)
        }

    override fun onSetMediaItems(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaItems: List<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ): ListenableFuture<MediaItemsWithStartPosition> {
        val first = mediaItems.firstOrNull()?.requestMetadata
        return inner.onSetMediaItems(mediaSession, controller, mediaItems, startIndex, startPositionMs).logged(
            usage,
            "queue.set",
            "caller" to controller.packageName,
            "items" to mediaItems.size,
            "spoken" to first?.searchQuery,
            "focus" to first?.extras?.spokenFocus(),
        ) { result ->
            listOf("songs" to result.mediaItems.size, "first" to result.mediaItems.firstOrNull()?.mediaMetadata?.title)
        }
    }

    override fun onAddMediaItems(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaItems: List<MediaItem>,
    ): ListenableFuture<List<MediaItem>> = inner.onAddMediaItems(mediaSession, controller, mediaItems).logged(
        usage,
        "queue.add",
        "caller" to controller.packageName,
        "items" to mediaItems.size,
    ) { result -> listOf("songs" to result.size) }

    override fun onPlaybackResumption(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        isForPlayback: Boolean,
    ): ListenableFuture<MediaItemsWithStartPosition> =
        inner.onPlaybackResumption(mediaSession, controller, isForPlayback).logged(
            usage,
            "queue.resume",
            "caller" to controller.packageName,
            "play" to isForPlayback,
        ) { result -> listOf("songs" to result.mediaItems.size, "at" to result.startIndex) }

    override fun onCustomCommand(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        customCommand: SessionCommand,
        args: Bundle,
    ): ListenableFuture<SessionResult> = inner.onCustomCommand(session, controller, customCommand, args).logged(
        usage,
        "caller.button",
        "caller" to controller.packageName,
        "button" to customCommand.customAction,
    ) { result -> listOf("code" to result.resultCode) }
}

/** Logs [event] with [fields] and, once this answer is there, with what [answer] reads from it or the error. */
private fun <T> ListenableFuture<T>.logged(
    usage: UsageLog,
    event: String,
    vararg fields: Pair<String, Any?>,
    answer: (T) -> List<Pair<String, Any?>>,
): ListenableFuture<T> {
    Futures.addCallback(
        this,
        object : FutureCallback<T> {
            // A value the log cannot read must not break the call it only looks at.
            override fun onSuccess(result: T) {
                runCatching { usage.record(event, fields.asList() + answer(result)) }
            }

            override fun onFailure(t: Throwable) = usage.record(event, fields.asList() + ("error" to t.message))
        },
        MoreExecutors.directExecutor(),
    )
    return this
}

/** The kind the assistant says the person named, when it says one. */
private fun Bundle.spokenFocus(): String? = getString(MediaStore.EXTRA_MEDIA_FOCUS)
