/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.backup

import com.siliconcircuits.tarangini.core.domain.audio.CarLoudness
import com.siliconcircuits.tarangini.core.domain.audio.EqualizerPreset
import com.siliconcircuits.tarangini.core.domain.audio.EqualizerSettings
import com.siliconcircuits.tarangini.core.domain.audio.MAX_BAND_GAIN_DB
import com.siliconcircuits.tarangini.core.domain.audio.VolumeLevelling
import com.siliconcircuits.tarangini.core.domain.model.Look
import com.siliconcircuits.tarangini.core.domain.model.MAX_MIN_TRACK_SECONDS
import com.siliconcircuits.tarangini.core.domain.model.SongSort
import com.siliconcircuits.tarangini.core.domain.playback.PlayCountTime
import org.json.JSONArray
import org.json.JSONObject

/** The settings block of a backup file. A file that is read is not trusted: see [BackupFormat]. */
internal object BackupSettingsFormat {
    private const val MAX_HIDDEN_FOLDERS = 1_000
    private const val MAX_BANDS = 32
    private const val MAX_GENRES = 500
    private const val MAX_GENRE_KEY = 200
    private const val MAX_FADE_MS = 10_000

    fun write(settings: BackupSettings): JSONObject = JSONObject()
        .put("minTrackSeconds", settings.minTrackSeconds)
        .put("hiddenFolders", JSONArray(settings.hiddenFolders))
        .put("songSort", settings.songSort?.name)
        .put("look", settings.look?.name)
        .put("dynamicColour", settings.dynamicColour)
        .put("fullScreen", settings.fullScreen)
        .put("fadeMs", settings.fadeMs)
        .put("carLoudness", settings.carLoudness?.name)
        .put("playCountTime", settings.playCountTime?.name)
        .put("wifiOnly", settings.wifiOnly)
        .put("keepPlayed", settings.keepPlayed)
        .put("equalizer", settings.equalizer?.let(::equalizerJson))

    private fun equalizerJson(equalizer: EqualizerSettings) = JSONObject()
        .put("on", equalizer.isOn)
        .put("preset", equalizer.preset?.name)
        .put("gains", JSONArray(equalizer.ownGains.map(Float::toDouble)))
        .put("bass", equalizer.bassBoost)
        .put("genresOn", equalizer.genresOn)
        .put("genres", JSONObject(equalizer.genrePresets.mapValues { it.value.name }))
        .put("levelling", equalizer.levelling.name)

    fun read(settings: JSONObject) = BackupSettings(
        minTrackSeconds = settings.optInt("minTrackSeconds", -1).takeIf { it in 0..MAX_MIN_TRACK_SECONDS },
        hiddenFolders = BackupFormat.paths(settings.optJSONArray("hiddenFolders"), MAX_HIDDEN_FOLDERS),
        songSort = SongSort.entries.firstOrNull { it.name == settings.optString("songSort") },
        look = Look.entries.firstOrNull { it.name == settings.optString("look") },
        dynamicColour = switchOf(settings, "dynamicColour"),
        fullScreen = switchOf(settings, "fullScreen"),
        fadeMs = settings.optInt("fadeMs", -1).takeIf { it in 0..MAX_FADE_MS },
        carLoudness = CarLoudness.entries.firstOrNull { it.name == settings.optString("carLoudness") },
        playCountTime = PlayCountTime.entries.firstOrNull { it.name == settings.optString("playCountTime") },
        wifiOnly = switchOf(settings, "wifiOnly"),
        keepPlayed = switchOf(settings, "keepPlayed"),
        equalizer = settings.optJSONObject("equalizer")?.let(::equalizerOf),
    )

    /**
     * The equalizer of the file, or null when the block is damaged. It is taken as a whole, so a part
     * of it must not put defaults in place of what the person set on this phone.
     */
    private fun equalizerOf(saved: JSONObject): EqualizerSettings? {
        val isOn = switchOf(saved, "on")
        val levelling = VolumeLevelling.entries.firstOrNull { it.name == saved.optString("levelling") }
        // No preset is written when the bands were set by hand. A name that is not known is damage.
        val preset = presetNamed(saved.optString("preset"))
        val unknownPreset = saved.has("preset") && preset == null
        if (isOn == null || levelling == null || unknownPreset) return null
        val genres = saved.optJSONObject("genres")
        val gains = saved.optJSONArray("gains")
        return EqualizerSettings(
            isOn = isOn,
            preset = preset,
            ownGains = (0 until minOf(gains?.length() ?: 0, MAX_BANDS)).map { index ->
                gains?.optDouble(index)?.takeIf { it.isFinite() }?.toFloat()
                    ?.coerceIn(-MAX_BAND_GAIN_DB, MAX_BAND_GAIN_DB) ?: 0f
            },
            bassBoost = saved.optInt("bass", 0).coerceIn(0, EqualizerSettings.MAX_BASS_PERCENT),
            genresOn = switchOf(saved, "genresOn") ?: false,
            genrePresets = genres?.keys()?.asSequence()?.take(MAX_GENRES)?.mapNotNull { key ->
                val genre = BackupFormat.clean(key).take(MAX_GENRE_KEY)
                presetNamed(genres.optString(key))?.takeIf { genre.isNotEmpty() }?.let { genre to it }
            }?.toMap().orEmpty(),
            levelling = levelling,
        )
    }

    private fun presetNamed(name: String) = EqualizerPreset.entries.firstOrNull { it.name == name }

    /** A switch only when the file holds a true or a false, not a text or a number. */
    private fun switchOf(from: JSONObject, key: String) = from.opt(key) as? Boolean
}
