/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import com.siliconcircuits.tarangini.core.ui.component.AppSnackbarHost
import com.siliconcircuits.tarangini.core.ui.component.LocalAppMessages
import com.siliconcircuits.tarangini.core.ui.component.rememberSnackbarMessages
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme

/**
 * Shows [content] with the message host that the shell gives in the app, so a test can read the text
 * a screen posts.
 */
internal fun AndroidComposeTestRule<*, ComponentActivity>.setContentWithMessages(content: @Composable () -> Unit) =
    setContent {
        TaranginiTheme {
            val messages = rememberSnackbarMessages()
            CompositionLocalProvider(LocalAppMessages provides messages) {
                content()
                AppSnackbarHost(messages)
            }
        }
    }
