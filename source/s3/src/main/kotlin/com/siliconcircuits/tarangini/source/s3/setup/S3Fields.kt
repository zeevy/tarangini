/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.source.s3.R

/** The tick of a part that passed or has the right form. The text next to it says the same. */
@Composable
internal fun Tick() {
    Icon(
        painter = painterResource(CoreUiR.drawable.ic_check),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
    )
}

/** What the app does with the bucket: it only reads. */
@Composable
internal fun LockNote() {
    Row(
        Modifier.padding(horizontal = Spacing.small),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        Icon(
            painter = painterResource(CoreUiR.drawable.ic_settings_lock),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(R.string.s3_lock_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * The region: a text field with a list of common AWS regions under it. The person can still type, as
 * another S3 service has names of its own, such as `auto`.
 */
@OptIn(ExperimentalMaterial3Api::class) // The dropdown of a text field is still marked experimental.
@Composable
internal fun RegionField(value: String, onChange: (String) -> Unit, isWrong: Boolean) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        S3TextField(
            value = value,
            onChange = onChange,
            label = R.string.s3_field_region,
            isWrong = isWrong,
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(
                    expanded = open,
                    modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.SecondaryEditable),
                )
            },
        )
        // The screen has the colour of a menu, so the list takes the next one to stand out.
        ExposedDropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            REGIONS.forEach { (code, name) ->
                DropdownMenuItem(
                    text = { Text(stringResource(name)) },
                    onClick = {
                        onChange(code)
                        open = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}

/** The regions the list offers: the code and the name shown for it. */
private val REGIONS = listOf(
    "ap-south-1" to R.string.s3_region_mumbai,
    "ap-south-2" to R.string.s3_region_hyderabad,
    "ap-southeast-1" to R.string.s3_region_singapore,
    "eu-central-1" to R.string.s3_region_frankfurt,
    "us-east-1" to R.string.s3_region_virginia,
)

/**
 * An outlined text field. [isRight] shows a tick at its end; [isWrong] shows the error text. A secret
 * field uses the mask and takes no part in saved state.
 */
@Composable
internal fun S3TextField(
    value: String,
    onChange: (String) -> Unit,
    label: Int,
    isWrong: Boolean,
    modifier: Modifier = Modifier,
    isRight: Boolean = false,
    note: Int? = null,
    isSecret: Boolean = false,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        isError = isWrong,
        supportingText = when {
            isWrong -> ({ Text(stringResource(R.string.s3_wrong_form)) })
            note != null -> ({ Text(stringResource(note)) })
            else -> null
        },
        singleLine = true,
        visualTransformation = if (isSecret) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            autoCorrectEnabled = false,
            keyboardType = if (isSecret) KeyboardType.Password else KeyboardType.Ascii,
            imeAction = ImeAction.Next,
        ),
        // The border has the text colour of a hint, so it stays above the contrast a reader needs.
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        trailingIcon = trailingIcon ?: if (isRight && !isWrong) ({ OkTick() }) else null,
        modifier = modifier.fillMaxWidth(),
    )
}

/** The tick at the end of a field with the right form. It has the words a screen reader says. */
@Composable
private fun OkTick() {
    Icon(
        painter = painterResource(CoreUiR.drawable.ic_check),
        contentDescription = stringResource(R.string.s3_field_ok),
        tint = MaterialTheme.colorScheme.primary,
    )
}
