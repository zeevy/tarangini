/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.domain.storage

/**
 * Every storage source of the app. The providers are asked on each call, so a source added while
 * the app runs is found without a restart.
 */
class StorageSources(private val providers: Set<StorageProvider>) {
    /**
     * The sources, sorted by id. A source whose id cannot be part of an address, or is
     * [PHONE_ID], is left out. Of two sources with the same id only the first is kept.
     */
    fun all(): List<StorageSource> = providers.flatMap { it.sources() }
        .filter { it.id != PHONE_ID && StorageAddress.isSourceId(it.id) }
        .distinctBy { it.id }
        .sortedBy { it.id }

    /** The source with the id [id], or null when there is none. */
    fun byId(id: String): StorageSource? = all().firstOrNull { it.id == id }

    /** What every user of the registry shares. */
    companion object {
        /** The id that stands for the songs of the phone. No storage source can take it. */
        const val PHONE_ID = "local"
    }
}
