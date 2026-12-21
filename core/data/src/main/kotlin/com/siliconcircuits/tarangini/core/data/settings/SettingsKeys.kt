/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.settings

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey

/**
 * The keys of the settings store. A key name is what is saved on the phone,
 * so a name is never changed and never used again for another meaning.
 */
internal object SettingsKeys {
    /** The file the settings are saved in. */
    const val FILE_NAME = "settings"

    /** The name of the picked `Look`. An older value that is not a `Look` counts as no value. */
    val THEME_MODE = stringPreferencesKey("theme_mode")

    /** Not used: the app has its own two looks, not the wallpaper colours. The key name never changes. */
    val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")

    /** True while songs are downloaded only on a network that costs nothing per byte. No value counts as true. */
    val DOWNLOADS_WIFI_ONLY = booleanPreferencesKey("downloads_wifi_only")

    /** True while a cloud song heard to its end stays on the phone. No value counts as true. */
    val KEEP_PLAYED_SONGS = booleanPreferencesKey("keep_played_songs")

    /** The fade time before and after a pause or a song change, in milliseconds. */
    val FADE_MS = intPreferencesKey("fade_ms")

    /** The name of the loudness in the car: a `CarLoudness`. */
    val CAR_LOUDNESS = stringPreferencesKey("car_loudness")

    /** Not used: the look is one. The key name stays taken, as an install may hold a value. */
    val VISUAL_MODE = stringPreferencesKey("visual_mode")

    /** Not used: the app has one accent colour. The key name stays taken, as an install may hold a value. */
    val DISPLAY_COLOUR = stringPreferencesKey("display_colour")

    /**
     * True while the accent comes from the wallpaper. A new key, not [DYNAMIC_COLOR]: an old install may
     * hold a value there from before the app had its own looks, and that must not switch this on.
     */
    val DYNAMIC_COLOUR_ON = booleanPreferencesKey("dynamic_colour_on")

    /** True while the system bars are hidden in the whole app. No value counts as false. */
    val FULL_SCREEN = booleanPreferencesKey("full_screen")

    /** How much of a song must be heard to count as played: the name of a `PlayCountTime`. */
    val PLAY_COUNT_TIME = stringPreferencesKey("play_count_time")

    /** Files shorter than this many seconds are left out of the library. */
    val MIN_TRACK_SECONDS = intPreferencesKey("min_track_seconds")

    /** When this is not empty, only these folders are scanned. */
    val INCLUDED_FOLDERS = stringSetPreferencesKey("included_folders")

    /** The order of the list of all songs: the name of a `SongSort`. */
    val SONG_SORT = stringPreferencesKey("song_sort")

    /** Folders a scan skips. */
    val EXCLUDED_FOLDERS = stringSetPreferencesKey("excluded_folders")

    /** True when the equalizer is on. */
    val EQUALIZER_ON = booleanPreferencesKey("equalizer_on")

    /** The name of the picked `EqualizerPreset`, or no value when the bands were set by hand. */
    val EQUALIZER_PRESET = stringPreferencesKey("equalizer_preset")

    /** The gain of each band in dB, as numbers with a comma between them. */
    val EQUALIZER_GAINS = stringPreferencesKey("equalizer_gains")

    /** The bass boost in percent. */
    val EQUALIZER_BASS = intPreferencesKey("equalizer_bass")

    /** True when a song plays with the preset of its genre. */
    val EQUALIZER_GENRES_ON = booleanPreferencesKey("equalizer_genres_on")

    /** The preset of each genre, each as the preset name, a tab and the genre key. */
    val EQUALIZER_GENRE_PRESETS = stringSetPreferencesKey("equalizer_genre_presets")

    /** The name of the volume levelling mode: OFF, TRACK or ALBUM. */
    val EQUALIZER_LEVELLING = stringPreferencesKey("equalizer_levelling")

    /** The texts of the last searches, newest first, one on each line. */
    val RECENT_SEARCHES = stringPreferencesKey("recent_searches")

    /**
     * What the last good scan of the phone saw: the MediaStore generation and the scan settings, as one
     * text. The next scan reads the file list only when it differs.
     */
    val PHONE_SCAN_STAMP = stringPreferencesKey("phone_scan_stamp")

    /** The time of the last scan of the storage source with this id. One key for each source id. */
    fun cloudScanTime(sourceId: String) = longPreferencesKey("cloud_scan_time_$sourceId")

    /** The time the last scan finished that read the source with this id; the phone has its own id. */
    fun lastScan(sourceId: String) = longPreferencesKey("last_scan_$sourceId")

    /** The fingerprint of the files the last scan of the storage source with this id listed. */
    fun cloudScanPrint(sourceId: String) = stringPreferencesKey("cloud_scan_print_$sourceId")

    /** Why the last scan could not list the storage source with this id: a `StorageProblem` name. */
    fun cloudScanProblem(sourceId: String) = stringPreferencesKey("cloud_scan_problem_$sourceId")
}
