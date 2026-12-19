/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.session

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarWithControllerTest {
    private var controller = false
    private val car = CarWithController { controller }

    @Test
    fun `the car counts only with the controller and the projection`() {
        assertFalse(car.isInCar())

        controller = true
        assertFalse(car.isInCar())

        car.projecting = true
        assertTrue(car.isInCar())
    }

    @Test
    fun `a controller that stays after the car is unplugged does not count`() {
        controller = true
        car.projecting = true
        assertTrue(car.isInCar())

        // Android Auto says the car is gone, but the old kind of browser is still on the session.
        car.projecting = false
        assertFalse(car.isInCar())
    }

    @Test
    fun `the projection without a controller of Android Auto does not count`() {
        car.projecting = true

        assertFalse(car.isInCar())
    }
}
