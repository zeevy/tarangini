/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.permission

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.ui.R as UiR

/**
 * The picture above the Welcome screen: a phone with a music note, a cloud and a note beside it, on the
 * primary container. It is decoration and is not read out.
 */
@Composable
internal fun WelcomeBanner(modifier: Modifier = Modifier) {
    val colours = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(BANNER_HEIGHT)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(colours.primaryContainer)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxWidth().height(BANNER_HEIGHT)) {
            // A round shape at the top right edge, cut by the frame.
            drawCircle(
                colours.tertiaryContainer,
                radius = size.height * CIRCLE_SHARE,
                center = Offset(size.width * CIRCLE_RIGHT, 0f),
            )
            val phone = Size(PHONE_WIDTH.toPx(), PHONE_HEIGHT.toPx())
            val corner = CornerRadius(PHONE_CORNER.toPx())
            val at = Offset((size.width - phone.width) / 2, (size.height - phone.height) / 2)
            drawRoundRect(colours.primary, at, phone, corner)
            val inset = PHONE_FRAME.toPx()
            drawRoundRect(
                colours.surface,
                Offset(at.x + inset, at.y + inset),
                Size(phone.width - 2 * inset, phone.height - 2 * inset),
                CornerRadius(PHONE_CORNER.toPx() / 2),
            )
        }
        Icon(
            painterResource(UiR.drawable.ic_music_note),
            contentDescription = null,
            modifier = Modifier.size(NOTE_SIZE),
            tint = colours.primary,
        )
        Icon(
            painterResource(UiR.drawable.ic_music_note),
            contentDescription = null,
            modifier = Modifier.size(SMALL_ICON).offset(x = -PHONE_SIDE, y = -SMALL_LIFT),
            tint = colours.primary.copy(alpha = SOFT_ALPHA),
        )
        Icon(
            painterResource(UiR.drawable.ic_cloud),
            contentDescription = null,
            modifier = Modifier.size(CLOUD_SIZE).offset(x = PHONE_SIDE, y = CLOUD_LIFT),
            tint = colours.tertiary.copy(alpha = SOFT_ALPHA),
        )
    }
}

/**
 * The picture above Access needed: a folder with a lock on the tertiary container. It is decoration and
 * is not read out.
 */
@Composable
internal fun AccessBanner(modifier: Modifier = Modifier) {
    val colours = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(BANNER_HEIGHT)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(colours.tertiaryContainer)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxWidth().height(BANNER_HEIGHT)) {
            // A pale round shape at the bottom left edge, cut by the frame.
            drawCircle(
                colours.surface.copy(alpha = SOFT_ALPHA),
                radius = size.height * CIRCLE_SHARE,
                center = Offset(size.width * CIRCLE_LEFT, size.height),
            )
        }
        Icon(
            painterResource(UiR.drawable.ic_folder),
            contentDescription = null,
            modifier = Modifier.size(FOLDER_SIZE),
            tint = colours.secondaryContainer,
        )
        Icon(
            painterResource(UiR.drawable.ic_settings_lock),
            contentDescription = null,
            modifier = Modifier.size(LOCK_SIZE).offset(x = LOCK_SIDE, y = LOCK_DROP),
            tint = colours.primary,
        )
    }
}

private val BANNER_HEIGHT = 120.dp
private val PHONE_WIDTH = 56.dp
private val PHONE_HEIGHT = 100.dp
private val PHONE_CORNER = 12.dp
private val PHONE_FRAME = 6.dp
private val NOTE_SIZE = 40.dp
private val SMALL_ICON = 24.dp
private val CLOUD_SIZE = 40.dp
private val CLOUD_LIFT = 24.dp
private val FOLDER_SIZE = 72.dp
private val LOCK_SIZE = 40.dp
private val LOCK_SIDE = 28.dp
private val LOCK_DROP = 12.dp
private val PHONE_SIDE = 80.dp
private val SMALL_LIFT = 20.dp
private const val CIRCLE_RIGHT = 0.9f
private const val CIRCLE_LEFT = 0.1f
private const val CIRCLE_SHARE = 0.8f
private const val SOFT_ALPHA = 0.7f
