/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.queue

import javax.inject.Inject
import javax.inject.Singleton

/**
 * How the phone UI reaches the whole queue. The playback service fills it when it makes its player and
 * empties it when it ends. The phone UI and the service run in the same process, so the screens use
 * the queue the session plays, in places of the whole queue, with no copy of it.
 *
 * Read it on the main thread, after the media controller of the app is connected: the service is
 * running then.
 */
@Singleton
internal class QueueWindowLink @Inject constructor() {
    /** The queue of the running service, or null while no service runs. */
    var queue: QueueCommands? = null
}
