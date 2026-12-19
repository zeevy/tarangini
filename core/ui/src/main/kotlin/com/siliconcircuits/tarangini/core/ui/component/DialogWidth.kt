/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/**
 * The window of a dialog that takes the width [dialogWidth] gives it. Android's own width would leave a
 * short dialog narrow in the middle of a phone, with its buttons crowded.
 */
val WideDialog = DialogProperties(usePlatformDefaultWidth = false)

/**
 * The width of every dialog of the app: the whole width of a phone less a margin, and never wider than
 * the Material limit of 560 dp on a tablet. Use it with [WideDialog].
 */
fun Modifier.dialogWidth(): Modifier = padding(horizontal = DialogMargin).widthIn(max = MaxDialogWidth).fillMaxWidth()

private val DialogMargin = 16.dp
private val MaxDialogWidth = 560.dp
