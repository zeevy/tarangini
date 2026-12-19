/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.extension

import android.content.Context
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * A cloud storage that a person can connect from the first screens of the app, when there is no
 * music on the phone yet. A storage source module adds one, such as `:source:s3`. With none, the
 * screens show no button for it.
 */
interface CloudSetup {
    /** The name of the storage, as it is written on the buttons, such as "Amazon S3". */
    val name: String

    /** False while the storage cannot be used yet, such as before a setup step it needs. */
    val isAvailable: Boolean

    /** The place of its button among the others: a smaller number comes first. */
    val order: Int get() = 0

    /** Opens the form that connects the storage. */
    fun open(context: Context)
}

/** The setups a person can use now, in the order of their buttons. */
fun Collection<CloudSetup>.offered(): List<CloudSetup> =
    filter { it.isAvailable }.sortedWith(compareBy({ it.order }, { it.name }))

/** The cloud storages the first screens offer, one button each. The app provides them. */
val LocalCloudSetup: ProvidableCompositionLocal<List<CloudSetup>> = staticCompositionLocalOf { emptyList() }
