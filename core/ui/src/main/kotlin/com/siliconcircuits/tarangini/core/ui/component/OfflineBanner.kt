/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.ui.R
import com.siliconcircuits.tarangini.core.ui.theme.IconSize
import com.siliconcircuits.tarangini.core.ui.theme.Spacing

/**
 * A card that tells the phone has no network, so songs kept in the cloud that are not downloaded
 * cannot play. A screen reader announces it when it appears.
 */
@Composable
fun OfflineBanner(modifier: Modifier = Modifier) {
    val colours = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.large,
        color = colours.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(Spacing.gap),
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
            verticalAlignment = Alignment.Top,
        ) {
            Box(Modifier.size(CIRCLE).background(colours.secondaryContainer, CircleShape), Alignment.Center) {
                Icon(
                    painterResource(R.drawable.ic_cloud_off),
                    contentDescription = null,
                    modifier = Modifier.size(IconSize.action),
                    tint = colours.onSecondaryContainer,
                )
            }
            Column {
                Text(
                    text = stringResource(R.string.offline_title),
                    color = colours.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.offline_text),
                    color = colours.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

private val CIRCLE = 40.dp
