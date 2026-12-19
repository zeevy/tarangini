/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3.setup

import android.content.Context
import com.siliconcircuits.tarangini.core.ui.extension.CloudSetup
import javax.inject.Inject

/** The "Connect Amazon S3" button of the first screens. It opens the same form as Settings. */
internal class S3CloudSetup @Inject constructor() : CloudSetup {
    override val name: String = "Amazon S3"

    override val isAvailable: Boolean = true

    override fun open(context: Context) {
        context.startActivity(S3SettingsActivity.intent(context))
    }
}
