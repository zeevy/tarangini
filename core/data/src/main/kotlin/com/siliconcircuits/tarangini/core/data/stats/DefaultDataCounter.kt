/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.stats

import com.siliconcircuits.tarangini.core.data.common.TimeSource
import com.siliconcircuits.tarangini.core.data.di.ApplicationScope
import com.siliconcircuits.tarangini.core.data.local.dao.UsageDao
import com.siliconcircuits.tarangini.core.domain.stats.DataCounter
import com.siliconcircuits.tarangini.core.domain.stats.DataKind
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Tells whether the phone reads over mobile data now. Wi-Fi, a cable and no network all count as not mobile. */
internal fun interface MobileCheck {
    fun isMobile(): Boolean
}

/**
 * Collects the bytes in memory and writes the sums every [FLUSH_MS] while bytes come, and when
 * [flush] is called. A read of the player adds only to a counter in memory, so playback never waits
 * for the database.
 */
@Singleton
internal class DefaultDataCounter @Inject constructor(
    private val usage: UsageDao,
    private val time: TimeSource,
    private val mobile: MobileCheck,
    @ApplicationScope private val scope: CoroutineScope,
) : DataCounter {
    private val waiting = ConcurrentHashMap<Pair<DataKind, Boolean>, AtomicLong>()
    private var writer: Job? = null

    override fun add(kind: DataKind, bytes: Long) {
        if (bytes <= 0) return
        waiting.getOrPut(kind to mobile.isMobile()) { AtomicLong() }.addAndGet(bytes)
        synchronized(this) {
            if (writer?.isActive != true) {
                writer = scope.launch {
                    delay(FLUSH_MS)
                    flush()
                }
            }
        }
    }

    override suspend fun flush() {
        val day = dayOf(time.nowMs())
        waiting.forEach { (key, count) ->
            val bytes = count.getAndSet(0)
            if (bytes > 0) usage.addBytes(day, key.first.name.lowercase(), if (key.second) MOBILE else WIFI, bytes)
        }
    }

    private companion object {
        const val FLUSH_MS = 30_000L
        const val WIFI = "wifi"
        const val MOBILE = "mobile"
    }
}
