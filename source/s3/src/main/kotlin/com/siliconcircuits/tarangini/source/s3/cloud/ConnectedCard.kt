/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3.cloud

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.siliconcircuits.tarangini.core.domain.library.SourceStats
import com.siliconcircuits.tarangini.core.ui.component.DialogAction
import com.siliconcircuits.tarangini.core.ui.component.SettingsRow
import com.siliconcircuits.tarangini.core.ui.component.SourceStatsRow
import com.siliconcircuits.tarangini.core.ui.component.StorageProblemRow
import com.siliconcircuits.tarangini.core.ui.component.ThemedAlertDialog
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.Touch
import com.siliconcircuits.tarangini.source.s3.R

/**
 * The rows of one connected cloud storage in Settings: its [name] with the [place] it reads, the
 * problem of its last scan when there is one, its numbers, and Edit and Remove. Remove asks first.
 *
 * @param stats the numbers of the source, or null while they load
 */
@OptIn(ExperimentalLayoutApi::class) // FlowRow keeps the buttons readable at the largest font.
@Composable
internal fun ConnectedCard(
    name: String,
    place: String,
    stats: SourceStats?,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    SettingsRow(name, place, onClick = null)
    stats?.problem?.let { StorageProblemRow(it) }
    SourceStatsRow(stats)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
        Action(R.string.cloud_edit, onClick = onEdit)
        Action(R.string.cloud_remove, isDanger = true, onClick = { asking = true })
    }
    if (asking) {
        ThemedAlertDialog(
            title = stringResource(R.string.cloud_remove_title, name),
            onDismiss = { asking = false },
            confirm = DialogAction(stringResource(R.string.cloud_remove), onClick = {
                asking = false
                onRemove()
            }),
            destructive = true,
        ) { Text(stringResource(R.string.cloud_remove_question)) }
    }
}

@Composable
private fun Action(label: Int, onClick: () -> Unit, isDanger: Boolean = false) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = Touch.target),
        colors = if (isDanger) {
            ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
        } else {
            ButtonDefaults.textButtonColors()
        },
    ) { Text(stringResource(label)) }
}
