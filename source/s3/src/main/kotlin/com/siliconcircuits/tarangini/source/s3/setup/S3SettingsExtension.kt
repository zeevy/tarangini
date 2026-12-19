/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3.setup

import android.content.Context
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.siliconcircuits.tarangini.core.domain.library.LibraryStats
import com.siliconcircuits.tarangini.core.ui.component.SettingsRow
import com.siliconcircuits.tarangini.core.ui.extension.SettingsExtension
import com.siliconcircuits.tarangini.core.ui.theme.Spacing
import com.siliconcircuits.tarangini.source.s3.R
import com.siliconcircuits.tarangini.source.s3.S3Connection
import com.siliconcircuits.tarangini.source.s3.S3Connections
import com.siliconcircuits.tarangini.source.s3.S3StorageSource
import com.siliconcircuits.tarangini.source.s3.cloud.ConnectedCard
import com.siliconcircuits.tarangini.source.s3.cloud.SourceRefresh
import javax.inject.Inject

/**
 * The rows of the Cloud storage page of Settings. With no storage: "Add storage" with Amazon S3 and
 * Other S3 service. With a connection: a card line with the bucket and folder, and Edit and Remove. The
 * scan is started from Library in Settings, which shows its progress.
 */
internal class S3SettingsExtension @Inject constructor(
    private val connections: S3Connections,
    private val refresh: SourceRefresh,
    private val stats: LibraryStats,
) : SettingsExtension {
    override val order: Int = 10

    @Composable
    override fun Rows() {
        val connection by connections.connection().collectAsState()
        val context = LocalContext.current
        val saved = connection
        when {
            saved == null -> AddStorage { open(context, other = it) }
            else -> Connected(saved, onEdit = { open(context, other = saved.endpoint != null) })
        }
    }

    @Composable
    private fun AddStorage(onOpen: (other: Boolean) -> Unit) {
        Text(
            stringResource(R.string.s3_add_storage),
            modifier = Modifier.padding(top = Spacing.small).semantics { heading() },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SettingsRow(
            stringResource(R.string.s3_name),
            stringResource(R.string.s3_not_set_up),
            onClick = { onOpen(false) },
        )
        SettingsRow(
            stringResource(R.string.s3_other_name),
            stringResource(R.string.s3_other_note),
            onClick = { onOpen(true) },
        )
    }

    @Composable
    private fun Connected(connection: S3Connection, onEdit: () -> Unit) {
        val place = if (connection.folder.isEmpty()) {
            stringResource(R.string.s3_bucket, connection.bucket)
        } else {
            stringResource(R.string.s3_bucket_folder, connection.bucket, connection.folder)
        }
        val source by remember { stats.of(S3StorageSource.ID) }.collectAsState(initial = null)
        ConnectedCard(stringResource(R.string.s3_name), place, source, onEdit = onEdit, onRemove = ::remove)
    }

    /** Its kept songs leave the phone, and its songs leave the library at the scan that follows. */
    private fun remove() {
        connections.remove()
        refresh.removed(S3StorageSource.ID)
    }

    private fun open(context: Context, other: Boolean) =
        context.startActivity(S3SettingsActivity.intent(context, other))
}
