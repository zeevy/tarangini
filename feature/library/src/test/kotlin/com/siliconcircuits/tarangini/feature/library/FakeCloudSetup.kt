/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library

import android.content.Context
import com.siliconcircuits.tarangini.core.ui.extension.CloudSetup

/** A cloud storage that does nothing when opened, for the tests of the first screens. */
internal open class NamedCloudSetup(
    override val name: String,
    override val order: Int = 0,
    override val isAvailable: Boolean = true,
) : CloudSetup {
    override fun open(context: Context) = Unit
}

/** The one storage most tests offer. */
internal object FakeCloudSetup : NamedCloudSetup("Amazon S3")
