/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini

import android.app.Activity

private const val SPLASH_HOLD_MS = 700L
private const val SPLASH_FADE_MS = 250L

/**
 * Keeps the splash screen on the screen for a short time after the first frame, then fades it out.
 *
 * The app starts so fast that the system removes the splash screen at once, and the logo is never seen.
 * Call this once from `onCreate`, before the content is set.
 */
internal fun Activity.holdSplashScreen() {
    splashScreen.setOnExitAnimationListener { splash ->
        splash.animate()
            .alpha(0f)
            .setStartDelay(SPLASH_HOLD_MS)
            .setDuration(SPLASH_FADE_MS)
            .withEndAction { splash.remove() }
            .start()
    }
}
