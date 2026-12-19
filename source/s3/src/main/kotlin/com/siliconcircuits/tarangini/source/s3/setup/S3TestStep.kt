/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.theme.IconSize
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.Touch
import com.siliconcircuits.tarangini.source.s3.R

/** The check lines, then the card that tells the result. */
@Composable
internal fun TestStep(test: S3Test, actions: S3SetupActions) {
    val failed = test as? S3Test.Failed
    val (bucket, key) = checksOf(test)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.gap)) {
        CheckLine(R.string.s3_check_bucket, bucket)
        CheckLine(R.string.s3_check_key, key)
        if (test == S3Test.Passed) {
            ResultCard(
                CoreUiR.drawable.ic_cloud_done,
                R.string.s3_connected,
                R.string.s3_connected_text,
                isError = false,
            )
        }
        if (failed != null) FailedCard(failed.cause, actions)
    }
}

/** The state of the two check lines. One listing makes both: a 403 means the bucket answered. */
private fun checksOf(test: S3Test): Pair<Check, Check> = when (test) {
    S3Test.Passed -> Check.PASSED to Check.PASSED

    is S3Test.Failed ->
        if (test.bucketReached) Check.PASSED to Check.FAILED else Check.FAILED to Check.WAITING

    else -> Check.RUNNING to Check.WAITING
}

@Composable
private fun FailedCard(cause: S3Cause, actions: S3SetupActions) {
    val (title, text) = when (cause) {
        S3Cause.NO_BUCKET -> R.string.s3_cause_no_bucket to R.string.s3_cause_no_bucket_text
        S3Cause.KEY_REFUSED -> R.string.s3_cause_key_refused to R.string.s3_cause_key_refused_text
        S3Cause.NO_ANSWER -> R.string.s3_cause_no_answer to R.string.s3_cause_no_answer_text
    }
    val goTo = if (cause.fault == S3Step.KEY) R.string.s3_go_key else R.string.s3_go_bucket
    ResultCard(CoreUiR.drawable.ic_warning, title, text, isError = true) {
        FilledTonalButton(
            onClick = { actions.goTo(cause.fault) },
            modifier = Modifier.fillMaxWidth().heightIn(min = Touch.target),
        ) { Text(stringResource(goTo)) }
    }
}

private enum class Check { WAITING, RUNNING, PASSED, FAILED }

@Composable
private fun CheckLine(text: Int, check: Check) {
    val said = stringResource(
        when (check) {
            Check.WAITING -> R.string.s3_check_waiting
            Check.RUNNING -> R.string.s3_check_running
            Check.PASSED -> R.string.s3_check_passed
            Check.FAILED -> R.string.s3_check_failed
        },
    )
    Row(
        Modifier.fillMaxWidth().heightIn(min = Touch.target).semantics(mergeDescendants = true) {
            stateDescription = said
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        Box(Modifier.size(IconSize.action), contentAlignment = Alignment.Center) {
            when (check) {
                Check.PASSED -> Tick()

                Check.RUNNING -> CircularProgressIndicator(Modifier.size(IconSize.inline))

                Check.FAILED -> Icon(
                    painterResource(CoreUiR.drawable.ic_close),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )

                Check.WAITING -> Unit
            }
        }
        Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun ResultCard(icon: Int, title: Int, text: Int, isError: Boolean, action: (@Composable () -> Unit)? = null) {
    val colours = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.large,
        color = if (isError) colours.errorContainer else colours.primaryContainer,
        contentColor = if (isError) colours.onErrorContainer else colours.onPrimaryContainer,
    ) {
        Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
            ) {
                Icon(painterResource(icon), contentDescription = null)
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            }
            Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
            action?.invoke()
        }
    }
}
