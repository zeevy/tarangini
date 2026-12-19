/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings

import androidx.annotation.StringRes

/**
 * A page of Settings. The Settings home lists them and each one opens from its own row. The title of
 * a page is the name of its row.
 */
enum class SettingsPage(@StringRes val title: Int) {
    /** The rows that other modules add for a cloud storage. */
    CLOUD(R.string.settings_page_cloud),

    /** Hidden folders, the shortest track and a rescan. */
    LIBRARY(R.string.settings_page_library),

    /** The download rows. */
    DOWNLOADS(R.string.settings_downloads),

    /** Volume levelling, fade time, loudness in the car, car mode and the sleep timer. */
    PLAYBACK(R.string.settings_sound),

    /** The theme, Dynamic colour and Full screen. */
    APPEARANCE(R.string.settings_appearance),

    /** Backup, restore and clearing the history. */
    DATA(R.string.settings_page_data),

    /** Hours played, data used, space and library numbers, and the most played. */
    STATS(R.string.settings_page_stats),

    /** The privacy policy, the licences and the version. */
    ABOUT(R.string.settings_about),
}
