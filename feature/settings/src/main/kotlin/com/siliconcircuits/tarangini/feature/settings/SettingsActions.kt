/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings

import com.siliconcircuits.tarangini.core.domain.audio.CarLoudness
import com.siliconcircuits.tarangini.core.domain.model.Look
import com.siliconcircuits.tarangini.core.domain.playback.PlayCountTime

/** What the person can do on the Settings screen. */
internal class SettingsActions(
    val onSetLook: (Look) -> Unit = {},
    val onSetDynamicColour: (Boolean) -> Unit = {},
    val onSetFullScreen: (Boolean) -> Unit = {},
    val onSetMinTrackSeconds: (Int) -> Unit = {},
    val onSetFolderHidden: (path: String, hidden: Boolean) -> Unit = { _, _ -> },
    val onRescan: () -> Unit = {},
    val onClearHistory: () -> Unit = {},
    val onSetLevelling: (Boolean) -> Unit = {},
    val onSetFadeMs: (Int) -> Unit = {},
    val onSetCarLoudness: (CarLoudness) -> Unit = {},
    val onOpenLicences: () -> Unit = {},
    val onOpenCarMode: () -> Unit = {},
    val onSetPlayCountTime: (PlayCountTime) -> Unit = {},
)
