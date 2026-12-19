/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings.backup

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siliconcircuits.tarangini.core.domain.backup.BackupRestore
import com.siliconcircuits.tarangini.core.ui.R as CoreUiR
import com.siliconcircuits.tarangini.core.ui.component.DialogAction
import com.siliconcircuits.tarangini.core.ui.component.LocalAppMessages
import com.siliconcircuits.tarangini.core.ui.component.SettingsRow
import com.siliconcircuits.tarangini.core.ui.component.SettingsSection
import com.siliconcircuits.tarangini.core.ui.component.ThemedBottomSheet
import com.siliconcircuits.tarangini.core.ui.component.WideDialog
import com.siliconcircuits.tarangini.core.ui.component.dialogWidth
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.feature.settings.R

/** The Backup group of Settings, with the file pickers of the system. */
@Composable
internal fun BackupSection(viewModel: BackupViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The file the person chose to read, kept until they say how to read it.
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_FILE_TYPE)) { file ->
        file?.let { viewModel.backUpTo(it.toString()) }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { file ->
        chosen = file?.toString()
    }
    BackupMessages(state.saved, onShow = viewModel::close)
    val context = LocalContext.current
    val shareTitle = stringResource(R.string.settings_backup_share)
    LaunchedEffect(state.share) {
        state.share?.let {
            share(context, Uri.parse(it), shareTitle)
            viewModel.close()
        }
    }
    BackupContent(
        state = state,
        actions = BackupActions(
            // A phone with no file picker gets no crash: nothing opens.
            onBackUp = { runCatching { save.launch(BACKUP_FILE_NAME) } },
            onShare = viewModel::share,
            onPickFile = { runCatching { open.launch(BACKUP_FILE_TYPES) } },
            onRestore = { replace ->
                chosen?.let { viewModel.restoreFrom(it, replace) }
                chosen = null
            },
            onCancel = { chosen = null },
            onClose = viewModel::close,
        ),
        asksHow = chosen != null,
    )
}

/** Shows "Backup saved" as a message of the shell when [saved] is true, then calls [onShow]. */
@Composable
internal fun BackupMessages(saved: Boolean?, onShow: () -> Unit) {
    val messages = LocalAppMessages.current
    val text = stringResource(R.string.message_backup_saved)
    val done by rememberUpdatedState(onShow)
    LaunchedEffect(saved) {
        if (saved == true) {
            messages.show(text)
            done()
        }
    }
}

/**
 * The two backup rows and what they have to tell.
 *
 * @param asksHow true while a file is chosen and the person has not said how to read it
 */
@Composable
internal fun BackupContent(state: BackupUiState, actions: BackupActions, asksHow: Boolean = false) {
    SettingsSection(stringResource(R.string.settings_backup)) {
        // While a backup is written or read the rows say so and cannot be tapped.
        val busy = stringResource(R.string.backup_busy)
        SettingsRow(
            stringResource(R.string.settings_backup_save),
            if (state.busy) busy else stringResource(R.string.settings_backup_save_text),
            actions.onBackUp.takeUnless { state.busy },
        )
        SettingsRow(
            stringResource(R.string.settings_backup_share),
            if (state.busy) busy else stringResource(R.string.settings_backup_share_text),
            actions.onShare.takeUnless { state.busy },
        )
        SettingsRow(
            stringResource(R.string.settings_backup_restore),
            if (state.busy) busy else stringResource(R.string.settings_backup_restore_text),
            actions.onPickFile.takeUnless { state.busy },
        )
        Text(
            stringResource(R.string.settings_backup_android),
            modifier = Modifier.padding(vertical = Spacing.small),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
    if (asksHow) RestoreChoice(actions)
    when (state.saved) {
        // A saved backup is told with a message of the shell, which the section posts.
        null, true -> Unit

        false -> Told(R.string.settings_backup_save, stringResource(R.string.backup_save_failed), actions.onClose)
    }
    state.restored?.let { Told(R.string.settings_backup_restore, restoreText(it), actions.onClose) }
}

/**
 * Replace takes things away, so the person chooses with the two ways named and explained. Cancel is
 * on the left as in every dialog, then Replace in red, then Add as the confirm button.
 */
@Composable
private fun RestoreChoice(actions: BackupActions) {
    ThemedBottomSheet(
        title = stringResource(R.string.settings_backup_restore),
        onDismiss = actions.onCancel,
        confirm = DialogAction(stringResource(R.string.backup_restore_add), onClick = { actions.onRestore(false) }),
        extra = DialogAction(
            stringResource(R.string.backup_restore_replace),
            onClick = { actions.onRestore(true) },
            destructive = true,
        ),
    ) { LongText(stringResource(R.string.backup_restore_question)) }
}

@Composable
private fun Told(title: Int, text: String, onClose: () -> Unit) {
    ThemedBottomSheet(
        title = stringResource(title),
        onDismiss = onClose,
        confirm = DialogAction(stringResource(R.string.settings_done), onClose),
        dismissLabel = null,
    ) { LongText(text) }
}

/** A text of a dialog that can be longer than the dialog is high at a large font, so it scrolls. */
@Composable
private fun LongText(text: String) {
    Text(text, modifier = Modifier.verticalScroll(rememberScrollState()))
}

@Composable
private fun restoreText(result: BackupRestore): String = when (result) {
    is BackupRestore.Done -> {
        val done = stringResource(R.string.backup_restore_done, result.favourites, result.playlists)
        val missing = result.songsNotFound
        if (missing == 0) {
            done
        } else {
            done + " " + pluralStringResource(R.plurals.backup_restore_not_found, missing, missing)
        }
    }

    BackupRestore.TooLarge -> stringResource(R.string.backup_restore_too_large)

    BackupRestore.NotABackup -> stringResource(R.string.backup_restore_not_a_backup)

    BackupRestore.NewerVersion -> stringResource(R.string.backup_restore_newer)

    BackupRestore.NoLibrary -> stringResource(R.string.backup_restore_no_library)

    BackupRestore.Failed -> stringResource(R.string.backup_restore_failed)
}

/** Opens the list of apps that can take a file. The app picked may read this one address. */
private fun share(context: Context, file: Uri, title: String) {
    val send = Intent(Intent.ACTION_SEND)
        .setType(BACKUP_FILE_TYPE)
        .putExtra(Intent.EXTRA_STREAM, file)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, file)
    // A phone with no app for it gets no crash: nothing opens.
    runCatching { context.startActivity(Intent.createChooser(send, title)) }
}

/** The name a new backup file is offered with. */
private const val BACKUP_FILE_NAME = "tarangini-backup.json"
private const val BACKUP_FILE_TYPE = "application/json"

/** Many file apps give such a file no type, so any file can be picked. The content is checked. */
private val BACKUP_FILE_TYPES = arrayOf(BACKUP_FILE_TYPE, "*/*")
