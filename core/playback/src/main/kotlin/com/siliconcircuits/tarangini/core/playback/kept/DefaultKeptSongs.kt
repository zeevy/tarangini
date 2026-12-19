/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.playback.kept

import com.siliconcircuits.tarangini.core.domain.download.DownloadSettings
import com.siliconcircuits.tarangini.core.domain.download.KeptSongs
import com.siliconcircuits.tarangini.core.domain.hook.CrashReporter
import com.siliconcircuits.tarangini.core.domain.hook.ReportedProblem
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.playback.di.PlaybackCoroutineScope
import com.siliconcircuits.tarangini.core.playback.di.StreamIoDispatcher
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Decides what stays in [KeptCache]. A copy stays when its song was heard and the whole file is
 * there. Every other entry goes, except that of the current and the next song, which the player
 * may still be filling, and one a load has open. Over [limit] the least wanted copies go.
 *
 * One change runs at a time, on the IO dispatcher.
 */
@Singleton
internal class DefaultKeptSongs(
    private val cache: KeptCache,
    private val library: KeptLibrary,
    private val settings: DownloadSettings,
    private val io: CoroutineDispatcher,
    private val crashes: CrashReporter,
    scope: CoroutineScope,
    private val limit: Long = LIMIT_BYTES,
) : KeptSongs {
    // Dagger cannot leave out a default value, so this one names all but the limit.
    @Inject
    constructor(
        cache: KeptCache,
        library: KeptLibrary,
        settings: DownloadSettings,
        @StreamIoDispatcher io: CoroutineDispatcher,
        crashes: CrashReporter,
        @PlaybackCoroutineScope scope: CoroutineScope,
    ) : this(cache, library, settings, io, crashes, scope, LIMIT_BYTES)

    private val used = MutableStateFlow(0L)
    private val changing = Mutex()

    // The one place for "off removes the copies", so a switch in Settings and one restored from a
    // backup do the same. It stays below the fields it uses.
    init {
        scope.launch { settings.keepPlayed().collect { on -> if (!on) tidy() } }
    }

    override fun usedBytes(): Flow<Long> = flow {
        change {}
        emitAll(used)
    }

    /**
     * A play of the song at [mediaUri] ended, by its end or by a skip. [heard] says that enough of
     * it was heard. [upNext] are the songs the player has now and next.
     */
    suspend fun playEnded(mediaUri: String, heard: Boolean, upNext: Set<String>) = changeCopies {
        if (heard && settings.keepPlayed().first() && !library.isDownloaded(mediaUri)) {
            library.keyOf(mediaUri)?.let { key ->
                // After a skip the load may still be open, with the last bytes of the file to come.
                if (!cache.keepIfWhole(key)) {
                    cache.open.onceClosed(key) { crashes.reporting { cache.keepIfWhole(key) } }
                }
            }
        }
        sweep(upNext)
        cache.keepTo(limit, library, upNext)
    }

    /** Removes what has no place here any more, such as what a crash in the middle of a song left. */
    suspend fun tidy(upNext: Set<String> = emptySet()) = changeCopies { sweep(upNext) }

    /** As [change], when there is a copy at all: a phone that played no cloud song never opens the cache. */
    private suspend fun changeCopies(block: suspend () -> Unit) {
        if (withContext(io) { cache.hasFiles() }) change(block)
    }

    /** The person downloaded the song at [mediaUri], so its copy here is not needed. */
    suspend fun downloaded(mediaUri: String) = change { cache.removeWhere { it == mediaUri } }

    override suspend fun removeAll() = change { cache.removeWhere { true } }

    override suspend fun removeSource(sourceId: String) =
        change { cache.removeWhere { StorageAddress.parse(it)?.sourceId == sourceId } }

    private suspend fun change(block: suspend () -> Unit) {
        withContext(io) {
            changing.withLock {
                crashes.reporting {
                    block()
                    used.value = cache.keys().filter(cache::isKept).sumOf(cache::sizeOf)
                }
            }
        }
    }

    private suspend fun sweep(upNext: Set<String>) {
        val on = settings.keepPlayed().first()
        cache.keys().filterNot { on && belongs(it, upNext) }.forEach(cache::remove)
    }

    /** True for the copy of a file as it is now, that is kept or may still be filled. */
    private fun belongs(key: String, upNext: Set<String>): Boolean {
        val address = addressOf(key)
        val current = key == library.keyOf(address) && !library.isDownloaded(address)
        // Open is asked first: a load that closes just now marks its copy before it counts as closed.
        return current && (key in cache.open || address in upNext || cache.isKept(key))
    }

    private companion object {
        /** 1 GB, about 100 songs at 320 kbps. */
        const val LIMIT_BYTES = 1L * 1024 * 1024 * 1024
    }
}

private fun KeptCache.removeWhere(address: (String) -> Boolean) =
    keys().filter { address(addressOf(it)) }.forEach(::remove)

/**
 * Removes the least wanted kept copies until the rest fit into [limit] bytes. The copies of the
 * songs in [upNext] and those a load has open are left, also when the rest is then over the limit.
 */
private suspend fun KeptCache.keepTo(limit: Long, library: KeptLibrary, upNext: Set<String>) {
    val kept = keys().filter(::isKept)
    var total = kept.sumOf(::sizeOf)
    if (total <= limit) return
    val free = kept.filterNot { addressOf(it) in upNext || it in open }
    for (key in library.leastWantedFirst(free)) {
        total -= sizeOf(key)
        remove(key)
        if (total <= limit) break
    }
}

/**
 * A cache that does not open, a full phone or a closed database must not end the app. There is then
 * only no copy. The failure is reported by its class name alone, as its message can hold an address.
 */
private inline fun CrashReporter.reporting(work: () -> Unit) {
    runCatching(work).onFailure {
        if (it is CancellationException) throw it
        report(ReportedProblem.KEEPING_SONG_FAILED, it.javaClass.simpleName)
    }
}
