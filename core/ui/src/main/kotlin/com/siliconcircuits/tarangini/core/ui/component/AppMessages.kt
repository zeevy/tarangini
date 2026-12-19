/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The one way a screen tells the listener that an action worked, such as "Added to queue" or
 * "History cleared". A screen reads it with `LocalAppMessages.current` and calls [show]. The shell
 * owns the host that draws the message (see [AppSnackbarHost]), so every screen gives the same look.
 */
interface AppMessages {
    /**
     * Shows [text] for a short time. A new message replaces the one on screen.
     *
     * @param actionLabel the words of a button in the message, such as "Undo", or null for none
     * @param onAction called when the button is tapped
     */
    fun show(text: String, actionLabel: String? = null, onAction: () -> Unit = {})
}

/** Messages that go nowhere: the value of [LocalAppMessages] where no shell has set one, as in a test. */
object NoMessages : AppMessages {
    override fun show(text: String, actionLabel: String?, onAction: () -> Unit) = Unit
}

/** [AppMessages] that queue their texts on one [hostState], which an [AppSnackbarHost] draws. */
class SnackbarMessages(val hostState: SnackbarHostState, private val scope: CoroutineScope) : AppMessages {
    override fun show(text: String, actionLabel: String?, onAction: () -> Unit) {
        scope.launch {
            hostState.currentSnackbarData?.dismiss()
            val result = hostState.showSnackbar(text, actionLabel, duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) onAction()
        }
    }
}

/**
 * The messages of the screen the caller is in. [NoMessages] until the shell provides its own. A local is
 * right here: every screen posts messages and none should pass a host down its parameters.
 */
@Suppress("CompositionLocalAllowlist")
val LocalAppMessages = staticCompositionLocalOf<AppMessages> { NoMessages }

/** Makes the [SnackbarMessages] of a shell. Hand it to `LocalAppMessages` and to [AppSnackbarHost]. */
@Composable
fun rememberSnackbarMessages(): SnackbarMessages {
    val scope = rememberCoroutineScope()
    return remember(scope) { SnackbarMessages(SnackbarHostState(), scope) }
}

/**
 * The place where [messages] are drawn: the Material snackbar in the colours of the theme. The
 * shell puts it once, above the bottom bar.
 */
@Composable
fun AppSnackbarHost(messages: SnackbarMessages, modifier: Modifier = Modifier) {
    SnackbarHost(messages.hostState, modifier)
}
