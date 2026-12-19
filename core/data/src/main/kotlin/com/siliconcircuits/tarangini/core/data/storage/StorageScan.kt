/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.storage

import com.siliconcircuits.tarangini.core.data.di.IoDispatcher
import com.siliconcircuits.tarangini.core.data.local.TagReadMark
import com.siliconcircuits.tarangini.core.data.local.dao.SongKey
import com.siliconcircuits.tarangini.core.data.local.entity.SongSource
import com.siliconcircuits.tarangini.core.data.scan.AudioFile
import com.siliconcircuits.tarangini.core.data.scan.ScanPlan
import com.siliconcircuits.tarangini.core.data.scan.SongWriter
import com.siliconcircuits.tarangini.core.data.scan.planScan
import com.siliconcircuits.tarangini.core.domain.library.ScanSummary
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.domain.storage.StorageSource
import com.siliconcircuits.tarangini.core.domain.storage.StorageSources
import com.siliconcircuits.tarangini.core.domain.storage.StorageTagReader
import com.siliconcircuits.tarangini.core.domain.storage.storageProblem
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * Brings the library in step with the files of every storage source other than the phone.
 *
 * Each source is walked one folder at a time, with limits on the depth and the number of files,
 * because a cloud folder can be very large. The tags are read only for files that are new or that
 * changed, since each read goes over the network, and the songs are written in parts as their tags
 * come in, so a long first scan that is stopped keeps what it read.
 *
 * A source that was listed is marked as due for its artist photos, which [copyArtistPhotos] copies.
 *
 * Nothing here removes a song with its favourites and playlist places by mistake. A source that
 * cannot be listed now keeps all its songs, and a walk that stopped at a limit marks nothing as gone.
 * The songs of a source that is no longer there leave the lists but are never removed for good, so
 * they come back with their favourites when the source does.
 */
internal class StorageScan @Inject constructor(
    private val sources: StorageSources,
    private val tags: StorageTagReader,
    /** Writes the songs; the scan of the phone's files writes through it too. */
    val writer: SongWriter,
    private val state: CloudScanState,
    private val photos: DefaultArtistPhotos,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) {
    /**
     * Scans every storage source and writes the difference.
     *
     * @param now the time of the scan, in milliseconds since 1970 UTC
     * @param expiredBefore a song whose file has been gone since before this time is removed for good
     * @param force false skips a source that was scanned less than 6 hours ago, with no request to it
     * @param progress told how many files of how many are done
     */
    suspend fun scan(
        now: Long,
        expiredBefore: Long,
        force: Boolean,
        progress: (done: Int, total: Int) -> Unit,
    ): ScanSummary {
        val known = cloudSources
        val cloud = known.take(MAX_SOURCES)
        val stored = writer.library.songKeys(SongSource.STORAGE).groupBy { StorageAddress.parse(it.sourceId)?.sourceId }
        if (cloud.isEmpty() && stored.isEmpty()) return NOTHING
        var summary = NOTHING
        cloud.forEach { source ->
            summary += scanSource(source, stored[source.id].orEmpty(), Run(now, expiredBefore, force, progress))
        }
        // A source past the limit is still there: only the songs of a source that is not in the registry are gone.
        val ofGoneSources = stored.filterKeys { id -> known.none { it.id == id } }.values.flatten()
        if (ofGoneSources.isNotEmpty()) {
            val plan = planScan(ofGoneSources, emptyList(), emptyList(), expiredBefore)
            summary += bringInStep(plan.copy(expired = emptyList()), now, progress).summary
        }
        return summary
    }

    /** Copies the artist photos that are due, in a job of its own: call it when the scan is over. */
    fun copyArtistPhotos() = photos.copyDue(cloudSources.take(MAX_SOURCES))

    /** The storage sources as they are now. */
    private val cloudSources
        get() = sources.all()

    /**
     * Scans one source. A listing that is complete and has the fingerprint saved by the last good
     * scan changes nothing, so it makes no plan, no tag read and no write: only the scan time is saved.
     * A forced scan always makes the plan, and reads again the tags of the files it had given up. The time
     * and the fingerprint are saved only after a complete walk of a listing that is not empty, whose files
     * were all brought in. A walk that stopped at a limit, a tag that failed, or an empty listing (a source
     * that is locked shows no files) makes the next scan look again.
     */
    private suspend fun scanSource(source: StorageSource, rows: List<SongKey>, run: Run): ScanSummary {
        val fresh = !run.force && state.isFresh(source.id, run.now)
        val walked = if (fresh) null else listedAt(source, run.now)
        // Marked before a scan time is saved, so a fresh source still has its photos copied.
        if (walked != null) photos.markDue(source)
        val print = walked?.let { ListingFingerprint.of(it.files) }.orEmpty()
        return when {
            // A source scanned a moment ago keeps its songs; one that cannot be listed keeps them too.
            walked == null -> NOTHING.copy(unchanged = if (fresh) rows.count { it.missingSince == null } else 0)

            !run.force && canSkip(rows, walked) && print == state.print(source.id) -> {
                state.save(source.id, run.now, print)
                NOTHING.copy(unchanged = walked.files.size)
            }

            else -> {
                // A scan that stops half way must not leave a time or a fingerprint that fits the old library.
                state.forget(source.id)
                // A normal scan leaves a given-up file alone until it changes.
                // A forced one ("Rescan now") reads it again.
                val known = if (run.force) rows else rows.keepingGivenUp(walked.files)
                val plan = planScan(known, walked.files, emptyList(), run.expiredBefore)
                val marks = rows.associate { it.sourceId to it.dateModified }
                val step =
                    bringInStep(if (walked.complete) plan else plan.keepingTheRest(), run.now, run.progress, marks)
                if (isGoodScan(walked, step.allRead)) state.save(source.id, run.now, print)
                step.summary
            }
        }
    }

    /**
     * The audio files of [source] as [listed] gives them. A scan that read the file list counts as a
     * scan for the time shown in Settings, also when nothing changed, and clears a saved problem.
     */
    private suspend fun listedAt(source: StorageSource, now: Long): StorageWalk.Walked? = listed(source)?.also {
        state.markScanned(source.id, now)
        state.saveProblem(source.id, null)
    }

    /**
     * The audio files of [source], or null when it cannot be listed now. A refusal with a known
     * problem is saved for Settings; a failure of the network leaves the saved one as it is.
     */
    private suspend fun listed(source: StorageSource): StorageWalk.Walked? = try {
        withContext(io) { StorageWalk(source).files() }
    } catch (failure: CancellationException) {
        throw failure
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") failure: Exception) {
        // A storage source module can fail in any way. The songs it gave before stay.
        failure.storageProblem()?.let { state.saveProblem(source.id, it) }
        null
    }

    private suspend fun bringInStep(
        plan: ScanPlan,
        now: Long,
        progress: (done: Int, total: Int) -> Unit,
        marks: Map<String, Long> = emptyMap(),
    ): Step {
        var notRead = 0
        var unread = 0
        if (!plan.isEmpty) {
            val toRead = plan.added + plan.updated
            val newIds = plan.added.mapTo(HashSet()) { it.id }
            var done = 0
            // Counts files whose tags are read in the part now running, so the progress moves for each file.
            val readInPart = AtomicInteger()
            try {
                // Each part is written as soon as its tags are in, so a stopped scan keeps the parts it wrote.
                toRead.chunked(WRITE_PART).forEach { part ->
                    readInPart.set(0)
                    val read = withTags(part, marks) { progress(done + readInPart.incrementAndGet(), toRead.size) }
                    // A new file whose tags failed is written with a marker too.
                    unread += read.count { TagReadMark.isMark(it.dateModified) }
                    // A changed file whose tags failed keeps its old row and tags; only its marker is written.
                    val (added, others) = read.partition { it.id in newIds }
                    val (failed, updated) = others.partition { TagReadMark.isMark(it.dateModified) }
                    val saving = plan.onlySaving(added, updated)
                    writer.write(saving, now, SongSource.STORAGE, { _, _ -> }, cleanUp = false)
                    writer.setFileFacts(SongSource.STORAGE, failed)
                    notRead += failed.size
                    done += part.size
                    progress(done, toRead.size)
                }
            } catch (stopped: CancellationException) {
                // The unused albums, artists and folders of the parts written so far must not stay.
                withContext(NonCancellable) { if (plan.updated.isNotEmpty()) writer.removeUnused() }
                throw stopped
            }
            // The clean-up runs once, after the last part, not after each part.
            val rest = plan.copy(added = emptyList(), updated = emptyList())
            val cleanUp = plan.updated.isNotEmpty() || plan.expired.isNotEmpty() || plan.refiled.isNotEmpty()
            writer.write(rest, now, SongSource.STORAGE, progress, cleanUp)
        }
        val summary = ScanSummary(
            added = plan.added.size,
            // A file whose tags could not be read is not counted: it changes nothing the person can see.
            updated = plan.updated.size - notRead + plan.refiled.size,
            removed = plan.gone.size,
            unchanged = plan.unchanged,
        )
        return Step(summary, allRead = unread == 0)
    }

    /**
     * The stored rows with each given-up file whose listing time has not changed shown as unchanged.
     * A given-up row keeps the listing time inside its marker, so a new time makes the file new again.
     */
    private fun List<SongKey>.keepingGivenUp(files: List<AudioFile>): List<SongKey> {
        val times = files.associate { it.id to it.dateModified }
        return map { row ->
            val time = times[row.sourceId]
            if (time != null && row.dateModified == TagReadMark.givenUp(time)) row.copy(dateModified = time) else row
        }
    }

    /**
     * [files] with the tags read from each file, a few at a time. A file whose tags cannot be read keeps its name.
     * [onRead] runs once after each file, whether its tags were read or not.
     */
    private suspend fun withTags(
        files: List<AudioFile>,
        marks: Map<String, Long>,
        onRead: () -> Unit,
    ): List<AudioFile> = files.chunked(READS_AT_ONCE).flatMap { batch ->
        coroutineScope {
            batch.map { file -> async { file.withTags(marks[file.id]).also { onRead() } } }.awaitAll()
        }
    }

    /**
     * The file with its tags. When they cannot be read now (no network, a source error) the file gets
     * a marker in place of its change time (see [TagReadMark]), so the next scan reads the tags again,
     * until the try limit is reached.
     *
     * @param stored the change time now stored for the file, or null for a new file
     */
    private suspend fun AudioFile.withTags(stored: Long?): AudioFile {
        val found = StorageAddress.parse(id)?.let { tags.read(it) }
            ?: return copy(dateModified = TagReadMark.afterFailure(stored, dateModified))
        return copy(
            title = found.title,
            artist = found.artist,
            albumArtist = found.albumArtist,
            album = found.album,
            durationMs = found.durationMs,
            trackNumber = found.trackNumber,
            discNumber = found.discNumber,
            year = found.year,
            genre = found.genre,
        )
    }

    private operator fun ScanSummary.plus(other: ScanSummary) = ScanSummary(
        added = added + other.added,
        updated = updated + other.updated,
        removed = removed + other.removed,
        unchanged = unchanged + other.unchanged,
    )

    /** What one scan of all sources shares. */
    private class Run(
        val now: Long,
        val expiredBefore: Long,
        val force: Boolean,
        val progress: (done: Int, total: Int) -> Unit,
    )

    /** The summary of a bring-in, and whether the tags of all its files were read (a failed one is tried again). */
    private class Step(val summary: ScanSummary, val allRead: Boolean)

    private companion object {
        val NOTHING = ScanSummary(added = 0, updated = 0, removed = 0, unchanged = 0)

        /** How many files are read and written together. */
        const val WRITE_PART = 200

        /** At most this many sources are scanned, so a faulty list of sources cannot fill the library. */
        const val MAX_SOURCES = 20

        /** Tag reads at the same time. Each waits mostly on the network. */
        const val READS_AT_ONCE = 8
    }
}

/**
 * True when a complete listing may skip the plan if its fingerprint is the same. A song marked gone
 * needs the plan, which removes it for good after the keep time, and a source with no stored song
 * but files in its listing needs it to bring them in.
 */
private fun canSkip(rows: List<SongKey>, walked: StorageWalk.Walked): Boolean =
    walked.complete && rows.none { it.missingSince != null } && (rows.isNotEmpty() || walked.files.isEmpty())

/**
 * True when the time and the fingerprint of a scan may be saved: the walk was complete, every tag
 * was read, and the listing was not empty. A source that is locked lists no files, so an empty
 * listing must not make the next start skip it.
 */
private fun isGoodScan(walked: StorageWalk.Walked, allRead: Boolean): Boolean =
    walked.complete && allRead && walked.files.isNotEmpty()

/** The plan of a walk that stopped at a limit: it adds and changes songs but marks none as gone. */
private fun ScanPlan.keepingTheRest() =
    copy(gone = emptyList(), hidden = emptyList(), lostWhileHidden = emptyList(), expired = emptyList())

/** A part of the plan that saves only these files and marks nothing. */
private fun ScanPlan.onlySaving(added: List<AudioFile>, updated: List<AudioFile>) = copy(
    added = added,
    updated = updated,
    refiled = emptyList(),
    gone = emptyList(),
    hidden = emptyList(),
    lostWhileHidden = emptyList(),
    expired = emptyList(),
)
