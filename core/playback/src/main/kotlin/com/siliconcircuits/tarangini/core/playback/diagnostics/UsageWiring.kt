/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.diagnostics

import androidx.media3.common.Player
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import com.siliconcircuits.tarangini.core.playback.service.PlaybackService

/** [callback] with every call in the usage log when the log is on, else [callback] itself. */
internal fun PlaybackService.DiagnosticsDependencies.logged(
    callback: MediaLibrarySession.Callback,
): MediaLibrarySession.Callback = usageLog().let { usage ->
    if (usage.isOn) LoggedSessionCallback(callback, usage) else callback
}

/** The player listener of the usage log when the log is on, else none. */
internal fun PlaybackService.DiagnosticsDependencies.usageListeners(): List<Player.Listener> =
    usageLog().let { usage -> if (usage.isOn) listOf(UsageListener(usage)) else emptyList() }
