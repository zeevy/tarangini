/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.session

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession

/**
 * Whether the car is connected, for the Like gesture: an Android Auto controller is on the media
 * session, and Android Auto says the phone is in the car.
 *
 * The controller alone is not enough. Android Auto reaches the session as a browser of the old kind,
 * and Android never says when such a browser leaves, so it can stay after the car is unplugged. The
 * same keys on a headphone would then add likes. The answer of Android Auto itself ends at unplug.
 */
internal class CarWithController(private val controllerConnected: () -> Boolean) {
    /** Set from the connection state of Android Auto, see [carConnected]. */
    @Volatile
    var projecting: Boolean = false

    /** True only while both the controller and the projection are there. */
    fun isInCar(): Boolean = projecting && controllerConnected()
}

/** True while a controller of Android Auto that the car may use is connected to [session]. */
// Whether the system trusts a caller is API of Media3 that may still change.
@OptIn(UnstableApi::class)
internal fun androidAutoOn(session: MediaSession?, callers: CallerPolicy): Boolean =
    session?.connectedControllers.orEmpty().any {
        it.packageName == ANDROID_AUTO_PACKAGE &&
            callers.accessFor(it.packageName, it.uid, it.isTrusted) == CallerAccess.CAR
    }
