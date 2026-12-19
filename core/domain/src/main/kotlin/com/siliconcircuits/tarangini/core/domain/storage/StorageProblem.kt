/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.storage

/**
 * Why a storage source refused a request, when the reason is not the network. The scan saves it for
 * Settings, and the player stops trying for the first two.
 *
 * A source with no network throws a plain [java.io.IOException] and no problem: nothing has to be
 * done but wait.
 */
enum class StorageProblem {
    /** The key or the sign-in is wrong or has run out. The person has to enter it again. */
    SIGN_IN_NEEDED,

    /** The key works but may not read this file or folder. The person has to change its rights. */
    NOT_ALLOWED,

    /** The storage asked the app to send fewer requests. A later try works. */
    LIMIT,
}
