/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini

import android.content.pm.ApplicationInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.xmlpull.v1.XmlPullParser

/** What Android may copy into the person's Google backup: one file, and nothing that holds a key or a path. */
@RunWith(RobolectricTestRunner::class)
class BackupRulesTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `Android backup is on`() {
        assertTrue(context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0)
    }

    @Test
    fun `only the backup file leaves the phone`() {
        val parser = context.resources.getXml(R.xml.data_extraction_rules)
        val rules = mutableListOf<String>()
        var section = ""
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG) continue
            when (parser.name) {
                "cloud-backup", "device-transfer" -> section = parser.name

                "include", "exclude" ->
                    rules += "$section ${parser.name} " +
                        "${parser.getAttributeValue(null, "domain")} ${parser.getAttributeValue(null, "path")}"
            }
        }

        assertEquals(
            listOf(
                "cloud-backup include file phone-backup/backup.json",
                "device-transfer include file phone-backup/backup.json",
            ),
            rules,
        )
    }
}
