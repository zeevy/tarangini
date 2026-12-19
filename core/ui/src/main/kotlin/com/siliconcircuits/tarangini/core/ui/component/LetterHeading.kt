/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.ui.theme.Spacing

/**
 * The letter that starts a group of rows in a list by name, in the accent colour. The list shows one
 * before the first row of each letter.
 */
@Composable
fun LetterHeading(letter: String, modifier: Modifier = Modifier) {
    Text(
        text = letter,
        modifier = modifier
            .padding(start = Spacing.medium, end = Spacing.medium, top = Spacing.gap, bottom = 4.dp)
            .semantics { heading() },
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleSmall,
    )
}
