/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.theme.Touch
import com.siliconcircuits.tarangini.feature.library.R

/** The search button of a screen header. */
@Composable
internal fun HeaderSearch(onSearch: () -> Unit) {
    IconButton(onClick = onSearch, modifier = Modifier.size(Touch.target)) {
        Icon(painterResource(CoreUiR.drawable.ic_search), stringResource(CoreUiR.string.action_search))
    }
}

/** The menu button of a screen header. It opens a short menu with Settings. */
@Composable
internal fun HeaderMenu(onSettings: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.size(Touch.target)) {
            Icon(painterResource(CoreUiR.drawable.ic_more), stringResource(R.string.library_menu))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.library_settings)) },
                onClick = {
                    open = false
                    onSettings()
                },
            )
        }
    }
}
