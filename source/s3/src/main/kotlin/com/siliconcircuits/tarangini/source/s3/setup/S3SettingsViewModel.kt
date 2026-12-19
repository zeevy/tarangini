/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.source.s3.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.siliconcircuits.tarangini.source.s3.S3Client
import com.siliconcircuits.tarangini.source.s3.S3Connection
import com.siliconcircuits.tarangini.source.s3.S3Connections
import com.siliconcircuits.tarangini.source.s3.S3Field
import com.siliconcircuits.tarangini.source.s3.S3Io
import com.siliconcircuits.tarangini.source.s3.S3RegionFinder
import com.siliconcircuits.tarangini.source.s3.cloud.SourceRefresh
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

@HiltViewModel
internal class S3SettingsViewModel internal constructor(
    private val connections: S3Connections,
    private val refresh: () -> Unit,
    private val clientOf: (S3Connection) -> S3Client,
    private val regionOf: (String) -> String?,
    private val io: CoroutineDispatcher,
) : ViewModel() {
    @Inject
    constructor(
        connections: S3Connections,
        refresh: SourceRefresh,
        http: OkHttpClient,
        @S3Io io: CoroutineDispatcher,
    ) : this(connections, { refresh.added() }, { S3Client(it, http) }, S3RegionFinder(http)::find, io)

    private val saved = connections.connection().value
    val form = S3Form(saved)

    private val shown = MutableStateFlow(
        S3SetupState(
            other = saved?.endpoint != null,
            editing = saved != null,
            region = if (saved != null && saved.endpoint == null) S3Region.Found(saved.region) else S3Region.Idle,
        ),
    )
    val state: StateFlow<S3SetupState> = shown.asStateFlow()

    private var regionBucket: String? = saved?.bucket
    private var detectJob: Job? = null
    private var testJob: Job? = null

    /** Tells the setup whether it is for another S3 service. A saved connection decides for itself. */
    fun begin(other: Boolean) {
        if (!shown.value.editing) shown.update { it.copy(other = other) }
    }

    fun setBucket(text: String) {
        form.bucket = text
        if (text.trim() != regionBucket && shown.value.region != S3Region.Idle) {
            detectJob?.cancel()
            shown.update { it.copy(region = S3Region.Idle) }
        }
    }

    /**
     * Finds the region of the bucket, once for each name. Only AWS buckets with a name of the right form
     * are asked; another S3 service never is. Returns the job, or null when nothing is asked.
     */
    fun findRegion(): Job? {
        val bucket = form.bucket.trim()
        val asks = !shown.value.other && S3Field.BUCKET !in form.invalid(false)
        val known = bucket == regionBucket && shown.value.region != S3Region.Idle
        if (asks && !known) {
            regionBucket = bucket
            shown.update { it.copy(region = S3Region.Detecting) }
            detectJob = viewModelScope.launch {
                val code = withContext(io) { regionOf(bucket) }
                code?.let { form.region = it }
                shown.update { it.copy(region = code?.let(S3Region::Found) ?: S3Region.NotFound) }
            }
        }
        return detectJob.takeIf { asks }
    }

    /** The main button: leaves the step when its parts are right, or runs the test again. */
    fun next() {
        val state = shown.value
        when (state.step) {
            S3Step.BUCKET -> leaveBucket(state)

            S3Step.KEY -> if (stepIsRight(state)) {
                goTo(S3Step.TEST)
                startTest()
            }

            S3Step.TEST -> startTest()
        }
    }

    /** One step back. False at the first step, where the screen closes. */
    fun back(): Boolean {
        val previous = shown.value.step.ordinal - 1
        if (previous < 0) return false
        goTo(S3Step.entries[previous])
        return true
    }

    /** Shows [step] and drops the result of a running connection test. */
    fun goTo(step: S3Step) {
        testJob?.cancel()
        shown.update { it.copy(step = step, test = S3Test.Idle, showWrong = false) }
    }

    private fun stepIsRight(state: S3SetupState): Boolean {
        val wrong = form.invalid(state.other).intersect(fieldsOf(state))
        if (wrong.isNotEmpty()) shown.update { it.copy(showWrong = true) }
        return wrong.isEmpty()
    }

    private fun leaveBucket(state: S3SetupState) {
        if (!stepIsRight(state)) return
        viewModelScope.launch {
            val before = state.region
            findRegion()?.join()
            val after = shown.value.region
            // The first miss shows the region picker; the next tap takes the region that was picked.
            val picked = before == S3Region.NotFound && after == before
            if (state.other || after is S3Region.Found || picked) {
                goTo(S3Step.KEY)
            } else {
                shown.update { it.copy(showWrong = true) }
            }
        }
    }

    /** Reads the top folder of the bucket once, and saves only when that worked. */
    private fun startTest() {
        val connection = form.toConnection(shown.value.other)
        testJob?.cancel()
        shown.update { it.copy(test = S3Test.Running) }
        testJob = viewModelScope.launch {
            val outcome = withContext(io) { clientOf(connection).test(connection.folder) }
            if (outcome == S3Test.Passed) {
                connections.save(connection)
                form.keepSecret()
                refresh()
            }
            shown.update { it.copy(test = outcome) }
        }
    }
}

/** The fields the step asks for. */
private fun fieldsOf(state: S3SetupState): Set<S3Field> = when (state.step) {
    S3Step.BUCKET -> buildSet {
        add(S3Field.BUCKET)
        add(S3Field.FOLDER)
        if (state.other) {
            add(S3Field.ENDPOINT)
            add(S3Field.REGION)
        } else if (state.region == S3Region.NotFound) {
            add(S3Field.REGION)
        }
    }

    S3Step.KEY, S3Step.TEST -> setOf(S3Field.ACCESS_KEY, S3Field.SECRET)
}
