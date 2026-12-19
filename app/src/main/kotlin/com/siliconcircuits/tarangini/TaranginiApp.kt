/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini

import android.app.Application
import androidx.work.Configuration
import com.siliconcircuits.tarangini.core.domain.backup.PhoneBackup
import com.siliconcircuits.tarangini.core.domain.library.LibraryWatcher
import com.siliconcircuits.tarangini.core.playback.controller.PlaybackScreenWatcher
import com.siliconcircuits.tarangini.core.ui.image.installArtworkLoader
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * The application. At process start it sets the cover loader and starts the library watcher and the phone backup.
 */
@HiltAndroidApp
class TaranginiApp :
    Application(),
    Configuration.Provider {
    /** The settings of WorkManager, which runs the rescan job. It reads them when it is first used. */
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    // Hilt can give an Application its objects only through fields that are set after it is made.
    @Suppress("LateinitUsage")
    @Inject
    lateinit var playbackScreenWatcher: PlaybackScreenWatcher

    @Suppress("LateinitUsage")
    @Inject
    lateinit var libraryWatcher: LibraryWatcher

    @Suppress("LateinitUsage")
    @Inject
    lateinit var phoneBackup: PhoneBackup

    override fun onCreate() {
        // First, so the checks of a debug build also see what the start itself does.
        installDebugChecks()
        super.onCreate()
        installArtworkLoader()
        // The playback connection is open while a screen is open, so it must hear of every screen from the first one.
        registerActivityLifecycleCallbacks(playbackScreenWatcher)
        // Every start of the app process brings the library in step: a screen, the playback service or the rescan job.
        // Before the first scan ends, so a copy Android put back is restored after it.
        phoneBackup.start()
        libraryWatcher.start()
        registerActivityLifecycleCallbacks(SaveBackupOnLeave(phoneBackup))
    }
}
