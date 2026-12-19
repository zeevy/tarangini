/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import com.siliconcircuits.tarangini.core.domain.storage.StorageProblem
import com.siliconcircuits.tarangini.core.ui.R
import com.siliconcircuits.tarangini.core.ui.theme.IconSize
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.Touch

/**
 * The line on the card of a storage source that says why its last scan could not read it, such as
 * "Sign in again", with what to do under it. It has the size and the text styles of a [SettingsRow],
 * in the error colour and with a warning sign in front, so it sits in the card like the other rows.
 */
@Composable
fun StorageProblemRow(problem: StorageProblem, modifier: Modifier = Modifier) {
    val (title, note) = when (problem) {
        StorageProblem.SIGN_IN_NEEDED -> R.string.storage_problem_sign_in to R.string.storage_problem_sign_in_note
        StorageProblem.NOT_ALLOWED -> R.string.storage_problem_not_allowed to R.string.storage_problem_not_allowed_note
        StorageProblem.LIMIT -> R.string.storage_problem_limit to R.string.storage_problem_limit_note
    }
    val colours = MaterialTheme.colorScheme
    Row(
        // One stop for a screen reader: the title, then what to do.
        modifier = modifier.fillMaxWidth().heightIn(min = Touch.target).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.gap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_warning),
            contentDescription = null,
            modifier = Modifier.size(IconSize.inline),
            tint = colours.error,
        )
        Column(Modifier.weight(1f).padding(vertical = Spacing.small)) {
            Text(stringResource(title), color = colours.error, style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(note), color = colours.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
