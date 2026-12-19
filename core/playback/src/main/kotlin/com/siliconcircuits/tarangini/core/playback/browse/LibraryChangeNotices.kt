/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.browse

import com.siliconcircuits.tarangini.core.domain.repository.FavouriteRepository
import com.siliconcircuits.tarangini.core.domain.repository.LibraryRepository
import com.siliconcircuits.tarangini.core.domain.repository.PlayHistory
import com.siliconcircuits.tarangini.core.domain.repository.PlaylistRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/** The lists a person makes. A change of one of them concerns only its own lists in the car. */
internal class PersonalLists(
    val favourites: FavouriteRepository,
    val history: PlayHistory,
    val playlists: PlaylistRepository,
)

/**
 * What the car needs when the audio permission comes back.
 *
 * @property isAllowed reads the permission now
 * @property back runs once the permission is back, before the lists are told
 */
internal class AccessReturn(val isAllowed: () -> Boolean, val back: () -> Unit)

/**
 * Tells the car to read its lists again after the library changed, so a
 * new song shows in the car without a restart. Also after the audio
 * permission came back, so the lists the car was refused show again.
 *
 * @param opened the ids of the lists the car has read
 * @param notify tells the car that the list with this id changed
 * @param access reads the permission and clears the error the car was shown
 */
internal class LibraryChangeNotices(
    private val library: LibraryRepository,
    private val personal: PersonalLists,
    private val scope: CoroutineScope,
    private val opened: () -> Collection<String>,
    private val notify: (String) -> Unit,
    private val access: AccessReturn = AccessReturn(isAllowed = { true }, back = {}),
) {
    private var jobs: List<Job> = emptyList()
    private var accessWatch: Job? = null

    /**
     * A car list was refused because the audio permission is not given. The car does not ask again by
     * itself, and the permission coming back changes nothing in the library when the songs are the same.
     * So the permission is read every [ACCESS_CHECK_MS] until it is back, and then every list the car
     * opened is told. One watch at a time, and it ends with [end].
     */
    fun accessRefused() {
        if (accessWatch?.isActive == true) return
        accessWatch = scope.launch {
            while (!access.isAllowed()) delay(ACCESS_CHECK_MS)
            access.back()
            opened().forEach(notify)
        }
    }

    /** Starts to watch the library and the lists a person makes. */
    fun start() {
        // The first value of each is the state at the start, which the car has not read yet.
        jobs = listOf(
            // A scan of many files changes the library many times. The car is told once, after the last change.
            scope.launch { library.changes().drop(1).collectLatest { tellAfterQuiet { true } } },
            // A new mark or a counted play changes one list only. The list the driver looks at is
            // not read again for it.
            scope.launch { personal.favourites.songIds().drop(1).collectLatest { tellAfterQuiet(FAVOURITES::equals) } },
            scope.launch { personal.history.changes().drop(1).collectLatest { tellAfterQuiet(HEARD::contains) } },
            scope.launch {
                personal.playlists.changes().drop(1).collectLatest { tellAfterQuiet { it.startsWith(PLAYLIST) } }
            },
        )
    }

    private suspend fun tellAfterQuiet(concerns: (String) -> Boolean) {
        delay(QUIET_MS)
        opened().filter(concerns).forEach(notify)
    }

    /** Stops the watch. */
    fun end() {
        jobs.forEach(Job::cancel)
        jobs = emptyList()
        accessWatch?.cancel()
        accessWatch = null
    }

    private companion object {
        const val QUIET_MS = 1_000L

        // A person gives the permission back in the settings or in the app; two seconds later the car shows it.
        const val ACCESS_CHECK_MS = 2_000L
        val FAVOURITES = MediaId.Favourites.encode()

        // The two lists that a counted play changes.
        val HEARD = setOf(MediaId.Recent.encode(), MediaId.MostPlayed.encode())

        // The list of playlists and every playlist start with this word.
        val PLAYLIST = MediaId.Playlists.encode().dropLast(1)
    }
}
