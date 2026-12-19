/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3.setup

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.siliconcircuits.tarangini.core.domain.theme.ThemeSettings
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * The three step setup of the S3 connection, opened from the Cloud storage page. The extra [EXTRA_OTHER]
 * is true for another S3 service.
 */
@AndroidEntryPoint
internal class S3SettingsActivity : ComponentActivity() {
    @Inject
    lateinit var themeSettings: ThemeSettings

    /** Hides and shows the system bars as the Full screen setting says, as the main screen does. */
    private val viewModel: S3SettingsViewModel by viewModels()

    private val bars by lazy { WindowCompat.getInsetsController(window, window.decorView) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.begin(intent.getBooleanExtra(EXTRA_OTHER, false))
        // Only while the screen shows, so the bars are not changed for a window nobody sees.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                themeSettings.fullScreen().collect { on ->
                    if (on) {
                        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        bars.hide(WindowInsetsCompat.Type.systemBars())
                    } else {
                        bars.show(WindowInsetsCompat.Type.systemBars())
                    }
                }
            }
        }
        setContent {
            // Dark or light is the night mode of the app, which the main screen saves with Android.
            val dynamic by themeSettings.dynamicColour().collectAsStateWithLifecycle(initialValue = false)
            TaranginiTheme(dynamic = dynamic) {
                val state by viewModel.state.collectAsStateWithLifecycle()
                val actions = remember(viewModel) {
                    S3SetupActions(
                        setBucket = viewModel::setBucket,
                        findRegion = { viewModel.findRegion() },
                        next = viewModel::next,
                        // Back goes one step back; from the first step it closes the screen.
                        back = { if (!viewModel.back()) finish() },
                        goTo = viewModel::goTo,
                        finish = ::finish,
                    )
                }
                S3SettingsContent(form = viewModel.form, state = state, actions = actions)
            }
        }
    }

    companion object {
        /** True when the setup is for another S3 service than AWS. */
        const val EXTRA_OTHER = "other"

        fun intent(context: Context, other: Boolean = false): Intent =
            Intent(context, S3SettingsActivity::class.java).putExtra(EXTRA_OTHER, other)
    }
}
