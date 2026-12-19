/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3.setup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme

/** The setup screen with a state the test sets, and a note of what the buttons did. */
internal class S3Screen(var state: S3SetupState, val form: S3Form = S3Form(null)) {
    val calls = ArrayList<String>()
    private var shown by mutableStateOf(state)

    fun set(next: S3SetupState) {
        state = next
        shown = next
    }

    private val actions = S3SetupActions(
        setBucket = { form.bucket = it },
        findRegion = { calls += "region" },
        next = { calls += "next" },
        back = { calls += "back" },
        goTo = { calls += "goTo ${it.name}" },
        finish = { calls += "finish" },
    )

    @Composable
    fun Content() {
        TaranginiTheme { S3SettingsContent(form, shown, actions) }
    }
}

/** A form that has every part right, with a secret that must never show. */
internal fun filledForm() = S3Form(null).apply {
    bucket = "songs"
    folder = "music"
    accessKeyId = "AKIAIOSFODNN7EXAMPLE"
    secret = SECRET
}

internal const val SECRET = "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY"

/** The states the screen has, for the screen tests and the pictures. */
internal object S3States {
    val bucketFound = S3SetupState(region = S3Region.Found("ap-south-1"))
    val bucketNotFound = S3SetupState(region = S3Region.NotFound)
    val bucketOther = S3SetupState(other = true)
    val key = S3SetupState(step = S3Step.KEY, region = S3Region.Found("ap-south-1"))
    val running = S3SetupState(step = S3Step.TEST, test = S3Test.Running)
    val passed = S3SetupState(step = S3Step.TEST, test = S3Test.Passed)
    val noBucket = S3SetupState(step = S3Step.TEST, test = S3Test.Failed(S3Cause.NO_BUCKET, bucketReached = false))
    val keyRefused = S3SetupState(step = S3Step.TEST, test = S3Test.Failed(S3Cause.KEY_REFUSED, bucketReached = true))
}
