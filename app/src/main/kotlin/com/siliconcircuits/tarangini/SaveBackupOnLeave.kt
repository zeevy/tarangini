/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.siliconcircuits.tarangini.core.domain.backup.PhoneBackup

/** Writes the copy Android keeps when a screen is left, so it holds what the person just changed. */
internal class SaveBackupOnLeave(private val backup: PhoneBackup) : Application.ActivityLifecycleCallbacks {
    override fun onActivityStopped(activity: Activity) = backup.saveSoon()

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

    override fun onActivityStarted(activity: Activity) = Unit

    override fun onActivityResumed(activity: Activity) = Unit

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

    override fun onActivityDestroyed(activity: Activity) = Unit
}
