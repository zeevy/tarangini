/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3.setup

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.DialogAction
import com.siliconcircuits.tarangini.core.ui.component.ScreenHeader
import com.siliconcircuits.tarangini.core.ui.component.ThemedAlertDialog
import com.siliconcircuits.tarangini.core.ui.theme.IconSize
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.Touch
import com.siliconcircuits.tarangini.source.s3.R
import com.siliconcircuits.tarangini.source.s3.S3Field

/**
 * The setup of an S3 connection in three steps: the bucket, the key and a test. One thing is asked at
 * a time. Nothing is saved before the test passes.
 */
@Composable
internal fun S3SettingsContent(
    form: S3Form,
    state: S3SetupState,
    actions: S3SetupActions,
    modifier: Modifier = Modifier,
) {
    // Back goes one step back; from the first step it closes the screen.
    BackHandler(enabled = state.step != S3Step.BUCKET, onBack = actions.back)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = Spacing.screenMargin),
    ) {
        ScreenHeader(
            stringResource(if (state.other) R.string.s3_other_name else R.string.s3_name),
            onBack = actions.back,
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = Spacing.small),
            verticalArrangement = Arrangement.spacedBy(Spacing.gap),
        ) {
            Progress(state.step)
            Text(
                stringResource(headingOf(state.step)),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            when (state.step) {
                S3Step.BUCKET -> BucketStep(form, state, actions)
                S3Step.KEY -> KeyStep(form, state)
                S3Step.TEST -> TestStep(state.test, actions)
            }
        }
        Buttons(state, actions)
    }
}

private fun headingOf(step: S3Step) = when (step) {
    S3Step.BUCKET -> R.string.s3_heading_bucket
    S3Step.KEY -> R.string.s3_heading_key
    S3Step.TEST -> R.string.s3_heading_test
}

private fun nameOf(step: S3Step) = when (step) {
    S3Step.BUCKET -> R.string.s3_step_bucket
    S3Step.KEY -> R.string.s3_step_key
    S3Step.TEST -> R.string.s3_step_test
}

/** The 3 part bar with the name of each step under it. A screen reader hears one line. */
@Composable
private fun Progress(current: S3Step) {
    val said = stringResource(R.string.s3_progress, current.ordinal + 1, stringResource(nameOf(current)))
    val colours = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = said },
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        S3Step.entries.forEach { step ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.small / 2)) {
                val reached = step.ordinal <= current.ordinal
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = Spacing.small / 2)
                        .background(
                            color = if (reached) colours.primary else colours.outlineVariant,
                            shape = MaterialTheme.shapes.extraSmall,
                        ),
                )
                Text(
                    stringResource(nameOf(step)),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (step == current) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun BucketStep(form: S3Form, state: S3SetupState, actions: S3SetupActions) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.gap)) {
        val wrong = if (state.showWrong) form.invalid(state.other) else emptySet()
        val valid = form.invalid(state.other)
        var had by remember { mutableStateOf(false) }
        S3TextField(
            value = form.bucket,
            onChange = actions.setBucket,
            label = R.string.s3_field_bucket,
            isWrong = S3Field.BUCKET in wrong,
            isRight = form.bucket.isNotBlank() && S3Field.BUCKET !in valid,
            note = R.string.s3_field_bucket_note,
            modifier = Modifier.onFocusChanged {
                // Leaving the field with a valid name finds the region.
                if (had && !it.isFocused) actions.findRegion()
                had = it.isFocused
            },
        )
        S3TextField(
            form.folder,
            { form.folder = it },
            R.string.s3_field_folder,
            S3Field.FOLDER in wrong,
            isRight = form.folder.isNotBlank() && S3Field.FOLDER !in valid,
            note = R.string.s3_field_folder_note,
        )
        if (state.other) {
            S3TextField(
                form.endpoint,
                { form.endpoint = it },
                R.string.s3_field_endpoint,
                S3Field.ENDPOINT in wrong,
                isRight = form.endpoint.isNotBlank() && S3Field.ENDPOINT !in valid,
                note = R.string.s3_field_endpoint_note,
            )
            RegionField(form.region, { form.region = it }, S3Field.REGION in wrong)
        } else {
            RegionLine(form, state.region, S3Field.REGION in wrong)
        }
    }
}

/** What the app knows of the region: a line when it was found, the picker when it was not. */
@Composable
private fun RegionLine(form: S3Form, region: S3Region, isWrong: Boolean) {
    when (region) {
        S3Region.Idle -> Unit

        S3Region.Detecting -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            CircularProgressIndicator(Modifier.size(IconSize.action))
            Text(stringResource(R.string.s3_region_finding), style = MaterialTheme.typography.bodyMedium)
        }

        is S3Region.Found -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            Tick()
            Text(stringResource(R.string.s3_region_found, region.code), style = MaterialTheme.typography.bodyLarge)
        }

        S3Region.NotFound -> {
            Text(
                stringResource(R.string.s3_region_not_found),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            RegionField(form.region, { form.region = it }, isWrong)
        }
    }
}

@Composable
private fun KeyStep(form: S3Form, state: S3SetupState) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.gap)) {
        val wrong = if (state.showWrong) form.invalid(state.other) else emptySet()
        val valid = form.invalid(state.other)
        var guide by rememberSaveable { mutableStateOf(false) }
        Text(
            stringResource(R.string.s3_key_help),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = { guide = true }, modifier = Modifier.heightIn(min = Touch.target)) {
            Text(stringResource(R.string.s3_guide_open))
        }
        if (guide) {
            ThemedAlertDialog(
                title = stringResource(R.string.s3_guide_title),
                onDismiss = { guide = false },
                confirm = DialogAction(stringResource(R.string.s3_guide_close), onClick = { guide = false }),
                dismissLabel = null,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                    listOf(R.string.s3_guide_1, R.string.s3_guide_2, R.string.s3_guide_3, R.string.s3_guide_4)
                        .forEach { Text(stringResource(it)) }
                }
            }
        }
        S3TextField(
            form.accessKeyId,
            { form.accessKeyId = it },
            R.string.s3_field_access_key,
            S3Field.ACCESS_KEY in wrong,
            isRight = form.accessKeyId.isNotBlank() && S3Field.ACCESS_KEY !in valid,
        )
        S3TextField(
            value = form.secret,
            onChange = { form.secret = it },
            label = R.string.s3_field_secret,
            isWrong = S3Field.SECRET in wrong,
            isRight = form.secret.isNotEmpty() && S3Field.SECRET !in valid,
            note = if (form.hasSavedKey) R.string.s3_field_secret_note else null,
            isSecret = true,
        )
        LockNote()
    }
}

/** The main button, full width, and the quiet one under it. */
@Composable
private fun Buttons(state: S3SetupState, actions: S3SetupActions) {
    val test = state.test
    val main = when {
        state.step == S3Step.BUCKET -> R.string.s3_next
        state.step == S3Step.KEY -> R.string.s3_save
        test == S3Test.Passed -> R.string.s3_done
        test is S3Test.Failed -> R.string.s3_test_again
        else -> null
    }
    Column(
        Modifier.padding(vertical = Spacing.small),
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        // While the test runs there is nothing to press but the way back, so a test is not started twice.
        if (main != null) {
            Button(
                onClick = if (test == S3Test.Passed) actions.finish else actions.next,
                modifier = Modifier.fillMaxWidth().heightIn(min = Touch.target),
            ) { Text(stringResource(main)) }
        }
        if (test != S3Test.Passed) {
            FilledTonalButton(
                onClick = actions.back,
                modifier = Modifier.fillMaxWidth().heightIn(min = Touch.target),
            ) { Text(stringResource(if (state.step == S3Step.BUCKET) R.string.s3_cancel else R.string.s3_back)) }
        }
    }
}
