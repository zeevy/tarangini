/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.ui.R
import com.siliconcircuits.tarangini.core.ui.theme.AppText
import com.siliconcircuits.tarangini.core.ui.theme.Touch

/**
 * The top bar of a screen, 56 dp high: a back button when [onBack] is given, then the [logo] when
 * one is given, then the title, then the [actions]. It has no colour of its own, so the ground
 * shows through. The screen gives it the side margin.
 */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    logo: Int? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    // The header lies on the ground with no surface under it, so it sets the text colour itself.
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Row(
            modifier = modifier.height(HeaderHeight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack, modifier = Modifier.size(Touch.target)) {
                    Icon(painterResource(R.drawable.ic_back), stringResource(R.string.action_back))
                }
            }
            if (logo != null) {
                Image(
                    painter = painterResource(logo),
                    contentDescription = null,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp).size(LogoSize),
                )
            }
            // The title is already large, so it grows only up to 1.3 times; at the largest font a
            // full scale title next to two buttons would be cut to a few letters.
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, minOf(density.fontScale, MAX_TITLE_FONT_SCALE)),
            ) {
                Text(
                    text = title,
                    modifier = Modifier
                        .weight(1f)
                        // With no back button the title starts where the text in the cards starts.
                        .padding(start = if (onBack == null && logo == null) 4.dp else 0.dp)
                        .semantics { heading() },
                    style = AppText.screenTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            actions()
        }
    }
}

private val HeaderHeight = 56.dp

/** The side of the logo shown before a title. */
private val LogoSize = 32.dp

/** The most a header title grows with the font size of the phone. */
private const val MAX_TITLE_FONT_SCALE = 1.3f
