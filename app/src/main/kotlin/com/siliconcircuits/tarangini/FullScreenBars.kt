/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini

/**
 * Keeps the status bar and the navigation bar hidden while the Full screen setting is on.
 *
 * Android shows the bars again after a dialog, a swipe from an edge or a return to the app, so
 * [apply] is called on every change of the setting and every time the window gets focus. When the
 * setting is off, the bars are shown only once, after it was on. That leaves a screen that hides
 * the bars for itself, such as Car mode, in charge of them.
 *
 * @param hide hides both system bars
 * @param show shows both system bars
 */
internal class FullScreenBars(private val hide: () -> Unit, private val show: () -> Unit) {
    private var wasHidden = false

    /** Hides the bars when [on] is true. Shows them when [on] is false and this class hid them before. */
    fun apply(on: Boolean) {
        if (on) {
            hide()
        } else if (wasHidden) {
            show()
        }
        wasHidden = on
    }
}
