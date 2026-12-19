/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini

import android.app.SearchManager
import android.app.UiModeManager
import android.content.Intent
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.siliconcircuits.tarangini.core.domain.library.ArtistPhotos
import com.siliconcircuits.tarangini.core.domain.model.Look
import com.siliconcircuits.tarangini.core.domain.playback.PlaybackController
import com.siliconcircuits.tarangini.core.domain.repository.SettingsRepository
import com.siliconcircuits.tarangini.core.domain.theme.ThemeSettings
import com.siliconcircuits.tarangini.core.ui.extension.CloudSetup
import com.siliconcircuits.tarangini.core.ui.extension.LocalArtistPhotos
import com.siliconcircuits.tarangini.core.ui.extension.LocalCloudSetup
import com.siliconcircuits.tarangini.core.ui.extension.SettingsExtension
import com.siliconcircuits.tarangini.core.ui.extension.offered
import com.siliconcircuits.tarangini.core.ui.theme.TaranginiTheme
import com.siliconcircuits.tarangini.feature.player.miniplayer.MiniPlayer
import com.siliconcircuits.tarangini.feature.player.navigation.CarMode
import com.siliconcircuits.tarangini.feature.player.navigation.FullPlayer
import com.siliconcircuits.tarangini.feature.player.navigation.PlayerTab
import com.siliconcircuits.tarangini.feature.settings.SettingsSections
import com.siliconcircuits.tarangini.navigation.TaranginiShell
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * The one activity of the app. It builds the shell with the screens of every feature.
 * It also handles the voice search intent.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var playback: PlaybackController

    @Inject
    lateinit var settings: SettingsRepository

    /** The parts other modules add to Settings, such as the form of a cloud storage. */
    @Inject
    lateinit var themeSettings: ThemeSettings

    @Inject
    lateinit var settingsExtensions: Set<@JvmSuppressWildcards SettingsExtension>

    /** The cloud storages the first screens can offer. */
    @Inject
    lateinit var cloudSetups: Set<@JvmSuppressWildcards CloudSetup>

    @Inject
    lateinit var artistPhotos: ArtistPhotos

    /** Hides and shows the system bars as the Full screen setting says. */
    private val bars by lazy {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        FullScreenBars(
            hide = {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            },
            show = { controller.show(WindowInsetsCompat.Type.systemBars()) },
        )
    }

    private var fullScreen = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // The icons of the system bars follow the night mode of the app, which is the saved look.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        holdSplashScreen()
        // A screen that is built again, after a turn of the phone, must not start the request a second time.
        if (savedInstanceState == null) playSpokenRequest(intent)
        lifecycleScope.launch { settings.look().collect(::applyLook) }
        lifecycleScope.launch {
            themeSettings.fullScreen().collect {
                fullScreen = it
                bars.apply(it)
            }
        }
        setContent {
            val dynamic by themeSettings.dynamicColour().collectAsStateWithLifecycle(initialValue = false)
            val photos by remember { artistPhotos.photos }.collectAsStateWithLifecycle(initialValue = emptyMap())
            TaranginiTheme(dynamic = dynamic) {
                CompositionLocalProvider(
                    LocalCloudSetup provides cloudSetups.offered(),
                    LocalArtistPhotos provides photos,
                ) {
                    TaranginiShell(
                        miniPlayer = { onOpen, modifier -> MiniPlayer(onOpen = onOpen, modifier = modifier) },
                        player = { targets, modifier -> PlayerTab(targets, modifier) },
                        fullPlayer = { targets, onClose -> FullPlayer(targets, onClose) },
                        carMode = { onClose -> CarMode(onClose) },
                        settings = { page, onOpenPage, onOpenLicences, onOpenCarMode ->
                            SettingsSections(
                                page,
                                onOpenPage,
                                onOpenLicences,
                                onOpenCarMode,
                                extensions = settingsExtensions.sortedBy { it.order },
                            )
                        },
                    )
                }
            }
        }
    }

    /**
     * Hands the look to Android as the night mode of this app. Android keeps it between starts, so
     * the window before the first frame, the bar icons and the system dialogs already have the right
     * colours, and the theme follows it through the dark mode it reads. A change starts the screen
     * again with the new mode; the same mode again changes nothing.
     */
    private fun applyLook(look: Look) {
        val mode = when (look) {
            Look.FOLLOW_PHONE -> UiModeManager.MODE_NIGHT_AUTO
            Look.LIGHT -> UiModeManager.MODE_NIGHT_NO
            Look.DARK -> UiModeManager.MODE_NIGHT_YES
        }
        getSystemService(UiModeManager::class.java)?.setApplicationNightMode(mode)
    }

    /** The bars come back after a dialog or a return to the app, so they are hidden again when the window has focus. */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && fullScreen) bars.apply(true)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        playSpokenRequest(intent)
    }

    /**
     * "Play ... on Tarangini", said to the voice assistant of the phone, opens the app with the words.
     * Any app can send this, so the words are only ever text to search the library for.
     */
    private fun playSpokenRequest(intent: Intent?) {
        if (intent?.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) {
            // Extras of another app can fail to read. Then the request counts as one with no words.
            val words = runCatching { intent.getStringExtra(SearchManager.QUERY) }.getOrNull().orEmpty()
            playback.playSpoken(words.take(MOST_WORDS))
        }
    }
}

// A spoken request is a few words. The rest of a longer text is dropped.
private const val MOST_WORDS = 200
