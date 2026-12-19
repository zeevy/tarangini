/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.player.navigation

import kotlinx.serialization.Serializable

/** The full player, opened by a tap on the display of the player. The mini player is hidden on it. */
@Serializable
data object FullPlayerRoute
