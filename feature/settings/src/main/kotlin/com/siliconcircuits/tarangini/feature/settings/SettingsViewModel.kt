/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.siliconcircuits.tarangini.core.domain.audio.CarLoudness
import com.siliconcircuits.tarangini.core.domain.audio.FadeSettings
import com.siliconcircuits.tarangini.core.domain.audio.VolumeLevelling
import com.siliconcircuits.tarangini.core.domain.library.LibraryScanner
import com.siliconcircuits.tarangini.core.domain.library.LibraryStats
import com.siliconcircuits.tarangini.core.domain.library.ScanOutcome
import com.siliconcircuits.tarangini.core.domain.library.ScanState
import com.siliconcircuits.tarangini.core.domain.library.SourceStats
import com.siliconcircuits.tarangini.core.domain.model.Look
import com.siliconcircuits.tarangini.core.domain.model.ScanSettings
import com.siliconcircuits.tarangini.core.domain.playback.PlayCountTime
import com.siliconcircuits.tarangini.core.domain.repository.PlayHistory
import com.siliconcircuits.tarangini.core.domain.repository.SettingsRepository
import com.siliconcircuits.tarangini.core.domain.theme.ThemeSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * What the Settings screen shows.
 *
 * @property scan what is left out of the library now
 * @property folders every folder that holds audio, hidden ones too
 * @property scanState what the scanner does, for the text under "Rescan now"
 */
internal data class SettingsUiState(
    val look: Look = Look.FOLLOW_PHONE,
    val scan: ScanSettings = ScanSettings(),
    val folders: List<String> = emptyList(),
    val scanState: ScanState = ScanState.Idle,
    val levelling: Boolean = false,
    val fadeMs: Int = FadeSettings.DEFAULT_FADE_MS,
    val dynamicColour: Boolean = false,
    val fullScreen: Boolean = false,
    val carLoudness: CarLoudness = CarLoudness.NORMAL,
    val phoneStats: SourceStats? = null,
    val playCountTime: PlayCountTime = PlayCountTime.DEFAULT,
)

/** A thing that happened in Settings and is told with a short message. */
internal enum class SettingsEvent { HISTORY_CLEARED, LIBRARY_SCANNED }

/** Settings: what the library leaves out, a rescan and the play history. */
@HiltViewModel
internal class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val scanner: LibraryScanner,
    private val history: PlayHistory,
    private val sound: SoundSettings,
    private val theme: ThemeSettings,
    private val stats: LibraryStats,
) : ViewModel() {
    private val folders = MutableStateFlow<List<String>>(emptyList())
    private val happened = Channel<SettingsEvent>(Channel.BUFFERED)

    /** What the screen tells the person once: it shows each as a message. */
    val events: Flow<SettingsEvent> = happened.receiveAsFlow()

    val state: StateFlow<SettingsUiState> =
        combine(
            settings.look(),
            settings.scanSettings(),
            folders,
            scanner.state,
            sound.equalizer.settings().map { it.levelling != VolumeLevelling.OFF },
            ::SettingsUiState,
        )
            .combine(sound.fade.fadeMs()) { state, fadeMs -> state.copy(fadeMs = fadeMs) }
            .combine(sound.carLoudness.carLoudness()) { state, picked -> state.copy(carLoudness = picked) }
            .combine(sound.playCount.playCountTime()) { state, time -> state.copy(playCountTime = time) }
            .combine(theme.dynamicColour()) { state, on -> state.copy(dynamicColour = on) }
            .combine(theme.fullScreen()) { state, on -> state.copy(fullScreen = on) }
            .combine(stats.of(LibraryStats.PHONE)) { state, now -> state.copy(phoneStats = now) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), SettingsUiState())

    init {
        // A scan can find a new folder, so the list is read at the start and after every scan.
        viewModelScope.launch {
            scanner.state.collect { now ->
                if (now !is ScanState.Running) attempt { settings.audioFolders() }?.let { folders.value = it }
            }
        }
    }

    /** Saves the fade time; the player reads it at the next pause or song change. */
    fun setFadeMs(fadeMs: Int) {
        viewModelScope.launch { attempt { sound.fade.setFadeMs(fadeMs) } }
    }

    /**
     * Saves one playback choice: the loudness in the car or the play count time. A connected car and
     * the song that plays follow it at once.
     */
    fun changeSound(change: suspend SoundSettings.() -> Unit) {
        viewModelScope.launch { attempt { sound.change() } }
    }

    /** Saves the colours of the app. The theme reads the same setting, so every screen changes at once. */
    fun setLook(look: Look) {
        viewModelScope.launch { attempt { settings.setLook(look) } }
    }

    /**
     * Saves one theme setting: Dynamic colour or Full screen. The theme and
     * the window read the same settings, so every screen changes at once.
     */
    fun changeTheme(change: suspend ThemeSettings.() -> Unit) {
        viewModelScope.launch { attempt { theme.change() } }
    }

    /** Saves the shortest track that is kept and scans, so the lists change at once. */
    fun setMinTrackSeconds(seconds: Int) = changeLibrary { settings.setMinTrackSeconds(seconds) }

    /** Hides a folder or shows it again and scans, so the lists change at once. */
    fun setFolderHidden(path: String, hidden: Boolean) = changeLibrary { settings.setFolderHidden(path, hidden) }

    /** Scans now. A scan that ended well is told with [SettingsEvent.LIBRARY_SCANNED]. */
    fun rescan() {
        viewModelScope.launch {
            if (attempt { scanner.scan() } is ScanOutcome.Success) happened.send(SettingsEvent.LIBRARY_SCANNED)
        }
    }

    /**
     * Turns volume levelling on or off. On means each song by its own gain, the choice that suits a
     * mix of albums; the other saved sound settings stay as they are.
     */
    fun setLevelling(on: Boolean) {
        viewModelScope.launch {
            attempt {
                val now = sound.equalizer.settings().first()
                // A mode saved before (by album) stays when levelling is turned on again.
                val mode = when {
                    !on -> VolumeLevelling.OFF
                    now.levelling == VolumeLevelling.OFF -> VolumeLevelling.TRACK
                    else -> now.levelling
                }
                sound.equalizer.save(now.copy(levelling = mode))
            }
        }
    }

    /** Forgets every play and every play count. */
    fun clearHistory() {
        viewModelScope.launch {
            if (attempt { history.clear() } != null) happened.send(SettingsEvent.HISTORY_CLEARED)
        }
    }

    private fun changeLibrary(save: suspend () -> Unit) {
        viewModelScope.launch {
            attempt {
                save()
                scanner.scan()
            }
        }
    }

    private companion object {
        const val STOP_AFTER_MS = 5_000L
    }
}

/** The result, or null after a failure. A cancelled coroutine stays cancelled. */
private suspend fun <T> attempt(block: suspend () -> T): T? =
    runCatching { block() }.onFailure { if (it is CancellationException) throw it }.getOrNull()
