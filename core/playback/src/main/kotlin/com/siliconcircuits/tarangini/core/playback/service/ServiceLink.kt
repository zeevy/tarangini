/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.service

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import com.siliconcircuits.tarangini.core.domain.library.AudioAccess
import com.siliconcircuits.tarangini.core.domain.model.Page
import com.siliconcircuits.tarangini.core.domain.model.SongSort
import com.siliconcircuits.tarangini.core.domain.repository.LibraryRepository
import com.siliconcircuits.tarangini.core.playback.R
import com.siliconcircuits.tarangini.core.playback.session.CarProblems
import com.siliconcircuits.tarangini.core.playback.session.CarWithController
import com.siliconcircuits.tarangini.core.playback.session.NothingToPlay
import com.siliconcircuits.tarangini.core.playback.session.androidAutoOn

/**
 * The way from the session and its callback back to the service. The system can keep the binder of a
 * session, and with it the session and its callback, long after the service ended. So they hold this
 * link and never the service, and [cut] lets the service go.
 */
internal class ServiceLink(private var service: PlaybackService?) {
    fun cut() {
        service = null
    }

    fun spokenDone(session: MediaSession, caller: MediaSession.ControllerInfo, missing: NothingToPlay?) {
        service?.spokenDone(session, caller, missing)
    }

    fun carWithController() = CarWithController { service?.isAndroidAutoOn() == true }

    /**
     * The texts the car shows while it has nothing to list. A problem that needs the phone says so,
     * and says to do it when it is safe. [context] is the one of the application.
     */
    // The error of a session is API of Media3 that may still change.
    @OptIn(UnstableApi::class)
    fun carProblems(context: Context, access: AudioAccess, library: LibraryRepository) = CarProblems(
        noAccess = {
            val text = context.getString(R.string.car_allow_audio)
            // This is the one kind of error Media3 shows in the car for a list.
            SessionError(SessionError.ERROR_SESSION_AUTHENTICATION_EXPIRED, text).takeUnless { access.isAllowed() }
                // The car asks again only when it is told, so the lists are told once the permission is back.
                ?.also { service?.accessRefused() }
        },
        noSongs = {
            val none = library.songs(SongSort.TITLE, Page(1)).isEmpty()
            SessionError(SessionError.INFO_CANCELLED, context.getString(R.string.car_no_songs)).takeIf { none }
        },
    )
}
