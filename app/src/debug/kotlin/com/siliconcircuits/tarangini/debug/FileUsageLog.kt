/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.debug

import android.content.Context
import com.siliconcircuits.tarangini.core.domain.diagnostics.UsageLogWriter
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.Executor
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import org.json.JSONObject

/**
 * Writes the usage log of the debug build: one JSON line per event in
 * `files/usage-log/usage-<date>.jsonl` of the app's own storage, pulled with
 * `adb exec-out run-as com.siliconcircuits.tarangini cat files/usage-log/usage-<date>.jsonl`.
 *
 * The lines are written in order on one background thread, so a caller on the main thread never
 * waits for the disk. A value is cut to [MAX_VALUE] characters, a day stops at [MAX_DAY_BYTES],
 * and files older than [KEEP_DAYS] days are removed at the first line of a day.
 */
@Singleton
class FileUsageLog(
    private val folderOf: () -> File,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val run: Executor = writerThread(),
) : UsageLogWriter {
    @Inject
    constructor(@ApplicationContext context: Context) : this({ File(context.filesDir, FOLDER) })

    // Only the writer thread touches it.
    private var cleanedFor: LocalDate? = null

    override fun write(timeMs: Long, event: String, fields: List<Pair<String, String?>>) {
        // A full disk or a missing folder must not end the app: the log only helps to look at a problem.
        run.execute { runCatching { append(timeMs, event, fields) } }
    }

    private fun append(timeMs: Long, event: String, fields: List<Pair<String, String?>>) {
        val time = Instant.ofEpochMilli(timeMs).atZone(zone())
        val day = time.toLocalDate()
        val folder = folderOf().apply { mkdirs() }
        if (cleanedFor != day) {
            removeOld(folder, day)
            cleanedFor = day
        }
        val file = File(folder, "usage-$day.jsonl")
        if (file.length() >= MAX_DAY_BYTES) return
        val line = JSONObject()
            .put("t", time.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
            .put("e", event)
        fields.forEach { (name, value) -> line.put(name, value?.take(MAX_VALUE) ?: JSONObject.NULL) }
        file.appendText(line.toString() + "\n")
    }

    private fun removeOld(folder: File, today: LocalDate) {
        val oldest = today.minusDays(KEEP_DAYS)
        folder.listFiles().orEmpty().forEach { file ->
            val day = runCatching {
                LocalDate.parse(file.name.removePrefix("usage-").removeSuffix(".jsonl"))
            }.getOrNull()
            if (day != null && day < oldest) file.delete()
        }
    }

    companion object {
        /** Lines that wait for the disk at most; more are dropped, so a burst cannot fill the memory. */
        private const val MAX_WAITING = 1_000

        /** One named background thread that does not keep the app alive, with a bounded queue. */
        private fun writerThread(): Executor = ThreadPoolExecutor(
            1,
            1,
            0L,
            TimeUnit.MILLISECONDS,
            ArrayBlockingQueue(MAX_WAITING),
            { task -> Thread(task, "usage-log").apply { isDaemon = true } },
            ThreadPoolExecutor.DiscardPolicy(),
        )

        /** The folder of the log, inside the files folder of the app. */
        const val FOLDER = "usage-log"

        /** The longest value kept; a song list or an error text is cut here. */
        const val MAX_VALUE = 300

        /** A day of the log stops here, so a loop of events cannot fill the phone. */
        const val MAX_DAY_BYTES = 10L * 1024 * 1024

        /** How many days of the log are kept. */
        const val KEEP_DAYS = 14L
    }
}

/** Adds the file writer of the usage log to the debug build. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class DebugUsageLogModule {
    @Binds
    @IntoSet
    abstract fun fileUsageLog(log: FileUsageLog): UsageLogWriter
}
