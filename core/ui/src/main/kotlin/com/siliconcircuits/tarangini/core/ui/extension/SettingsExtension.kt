/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.extension

import androidx.compose.runtime.Composable

/**
 * A part of Settings that another module adds, such as the form of a cloud storage from the
 * `:source:s3` module. The app gets every part as a Hilt set and shows the rows of each one at the end
 * of the "Library and storage" group. The set may be empty.
 *
 * A part shows only rows (`SettingsRow` and the like from `core:ui`); a form of its own opens in an
 * activity of its module.
 */
interface SettingsExtension {
    /** Where the part stands among the others: a lower number first. */
    val order: Int

    /** The rows of the part. */
    @Composable
    fun Rows()
}
