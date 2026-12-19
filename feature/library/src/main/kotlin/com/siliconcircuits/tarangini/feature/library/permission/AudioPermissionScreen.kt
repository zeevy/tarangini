/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.library.permission

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.siliconcircuits.tarangini.core.ui.R as UiR
import com.siliconcircuits.tarangini.core.ui.component.ContentCard
import com.siliconcircuits.tarangini.core.ui.component.ScreenHeader
import com.siliconcircuits.tarangini.core.ui.extension.LocalCloudSetup
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.core.ui.theme.Touch
import com.siliconcircuits.tarangini.feature.library.R

/**
 * Shown in place of the library while the app may not read audio files. The first time it is the
 * Welcome screen with one button that asks Android. After a refusal it is Access needed: the three
 * steps in the settings of Android, and the button that opens them.
 *
 * @param title the name of the screen that is held back, such as Library, shown on Access needed
 */
@Composable
internal fun AudioPermissionScreen(
    state: AudioPermissionState,
    onAllow: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.library_title),
) {
    // The surface gives the text on it its colour.
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        if (state == AudioPermissionState.NOT_ASKED) {
            WelcomeContent(onAllow)
        } else {
            AccessNeededContent(title, onOpenSettings)
        }
    }
}

/** First run: what the app does, one button to allow access, and what it looks for. */
@Composable
internal fun WelcomeContent(onAllow: () -> Unit) {
    val colours = MaterialTheme.colorScheme
    ScrollingPage {
        Row(
            modifier = Modifier.heightIn(min = HEADER_HEIGHT),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.small),
        ) {
            Icon(painterResource(UiR.drawable.ic_music_note), contentDescription = null, tint = colours.primary)
            Text(
                text = stringResource(R.string.library_welcome_app),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
        }
        WelcomeBanner()
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(
                text = stringResource(R.string.library_welcome_title),
                color = colours.primary,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = stringResource(R.string.library_welcome_subtitle),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
            )
            Paragraph(AnnotatedString(stringResource(R.string.library_welcome_text)))
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            WideButton(stringResource(R.string.library_welcome_allow), UiR.drawable.ic_settings_phone, onAllow)
            val context = LocalContext.current
            LocalCloudSetup.current.forEach { cloud ->
                OutlinedButton(
                    onClick = { cloud.open(context) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = Touch.target),
                ) {
                    Icon(
                        painterResource(UiR.drawable.ic_cloud),
                        contentDescription = null,
                        modifier = Modifier.size(ButtonDefaults.IconSize),
                    )
                    Text(
                        text = stringResource(R.string.library_empty_cloud, cloud.name),
                        modifier = Modifier.padding(start = ButtonDefaults.IconSpacing),
                    )
                }
            }
            Footnote(stringResource(R.string.library_welcome_privacy))
        }
        Text(
            text = stringResource(R.string.library_welcome_looks_for),
            modifier = Modifier.padding(start = Spacing.medium).semantics { heading() },
            color = colours.primary,
            style = MaterialTheme.typography.titleSmall,
        )
        ContentCard(Modifier.fillMaxWidth().padding(bottom = Spacing.medium)) {
            Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                LookForRow(
                    UiR.drawable.ic_music_note,
                    stringResource(R.string.library_welcome_files),
                    stringResource(R.string.library_welcome_files_text),
                )
                LookForRow(
                    UiR.drawable.ic_favourite,
                    stringResource(R.string.library_welcome_likes),
                    stringResource(R.string.library_welcome_likes_text),
                )
            }
        }
    }
}

/** The permission was refused: say how to turn it on, and open the settings of the app. */
@Composable
internal fun AccessNeededContent(title: String, onOpenSettings: () -> Unit) {
    val colours = MaterialTheme.colorScheme
    val name = stringResource(R.string.library_permission_name)
    ScrollingPage(
        pinned = {
            WideButton(
                stringResource(R.string.library_access_open_settings),
                UiR.drawable.ic_settings_sliders,
                onOpenSettings,
            )
        },
    ) {
        ScreenHeader(title)
        AccessBanner()
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.small),
            ) {
                Icon(
                    painterResource(UiR.drawable.ic_settings_lock),
                    contentDescription = stringResource(R.string.library_access_lock),
                    modifier = Modifier.size(ICON),
                    tint = colours.error,
                )
                Text(
                    text = stringResource(R.string.library_access_title),
                    color = colours.error,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Text(
                text = stringResource(R.string.library_access_subtitle),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
            )
            Paragraph(boldName(stringResource(R.string.library_access_text, name), name))
        }
        ContentCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                listOf(
                    stringResource(R.string.library_access_step_1),
                    stringResource(R.string.library_access_step_2),
                    stringResource(R.string.library_access_step_3, name),
                ).forEachIndexed { index, step -> StepRow(index + 1, step) }
            }
        }
    }
}

// One column for the page; it scrolls. The [pinned] part stays under it, in view at any font size.
@Composable
private fun ScrollingPage(pinned: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenMargin),
            verticalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) { content() }
        if (pinned != null) {
            Box(Modifier.fillMaxWidth().padding(horizontal = Spacing.screenMargin, vertical = Spacing.medium)) {
                pinned()
            }
        }
    }
}

@Composable
private fun WideButton(label: String, icon: Int, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = Touch.target)) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        Text(text = label, modifier = Modifier.padding(start = ButtonDefaults.IconSpacing))
    }
}

@Composable
private fun StepRow(number: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
        Box(
            Modifier.size(STEP_CIRCLE).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number.toString(),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Text(text = text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun boldName(text: String, name: String): AnnotatedString {
    val strong = MaterialTheme.colorScheme.onSurface
    return buildAnnotatedString {
        val at = text.indexOf(name)
        if (at < 0) {
            append(text)
        } else {
            append(text.substring(0, at))
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = strong)) { append(name) }
            append(text.substring(at + name.length))
        }
    }
}

private val HEADER_HEIGHT = 56.dp
private val ICON = 20.dp
private val STEP_CIRCLE = 32.dp
