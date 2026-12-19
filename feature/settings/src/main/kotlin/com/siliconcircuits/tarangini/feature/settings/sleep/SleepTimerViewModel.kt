/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.feature.settings.sleep

import androidx.lifecycle.ViewModel
import com.siliconcircuits.tarangini.core.domain.model.SleepState
import com.siliconcircuits.tarangini.core.domain.playback.SleepTimer
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.ceil
import kotlinx.coroutines.flow.StateFlow

/** The choices of the sleep timer box: no timer, a time in minutes, or the end of the song. */
internal sealed interface SleepChoice {
    data object Off : SleepChoice

    data class After(val minutes: Int) : SleepChoice

    data object EndOfSong : SleepChoice
}

/** The choices in the order of the box. */
internal val SLEEP_CHOICES: List<SleepChoice> = listOf(
    SleepChoice.Off,
    SleepChoice.After(15),
    SleepChoice.After(30),
    SleepChoice.After(45),
    SleepChoice.After(60),
    SleepChoice.EndOfSong,
)

/**
 * The choice the box shows as on for the timer [state], or null when a timer runs for a time that
 * is no choice, such as one set from the player. The time left is counted down, so it is rounded up
 * to whole minutes before it is compared.
 */
internal fun choiceOf(state: SleepState): SleepChoice? = when (state) {
    SleepState.Off -> SleepChoice.Off

    SleepState.EndOfTrack -> SleepChoice.EndOfSong

    is SleepState.Timed -> {
        val left = ceil(state.leftMs / MS_PER_MINUTE).toInt()
        SLEEP_CHOICES.filterIsInstance<SleepChoice.After>().firstOrNull { it.minutes == left }
    }
}

/** Sets the sleep timer of the player. The timer belongs to the player, so it goes on when Settings closes. */
@HiltViewModel
internal class SleepTimerViewModel @Inject constructor(private val timer: SleepTimer) : ViewModel() {
    /** What the timer does right now. */
    val state: StateFlow<SleepState> = timer.state

    /** Applies a [choice] of the box. A new timer takes the place of the one before. */
    fun choose(choice: SleepChoice) {
        when (choice) {
            SleepChoice.Off -> timer.cancel()
            is SleepChoice.After -> timer.stopAfter(choice.minutes)
            SleepChoice.EndOfSong -> timer.stopAtEndOfTrack()
        }
    }
}

private const val MS_PER_MINUTE = 60_000.0
