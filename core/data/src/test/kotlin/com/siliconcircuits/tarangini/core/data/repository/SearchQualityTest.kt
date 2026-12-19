/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.repository

import com.siliconcircuits.tarangini.core.data.local.addSong
import com.siliconcircuits.tarangini.core.data.local.testDatabase
import com.siliconcircuits.tarangini.core.testing.library.FakeSongDownloads
import dagger.Lazy
import java.text.Normalizer
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Search on a library that looks like a real one: film songs, classical, ghazals, names in several scripts. */
@RunWith(RobolectricTestRunner::class)
class SearchQualityTest {
    private val database = testDatabase()
    private val search =
        DefaultSearchRepository(database.searchDao(), database.libraryDao(), Lazy { FakeSongDownloads() })
    private var nextFileId = 1

    @After
    fun closeDatabase() = database.close()

    private suspend fun song(title: String, artist: String = "Artist", album: String = "Album"): Long =
        database.addSong(title, artist, album, "${nextFileId++}")

    private suspend fun titles(text: String, limit: Int = 20) = search.search(text, limit).songs.map { it.title }

    @Test
    fun `a prefix of an artist name finds the artist and the songs of the artist`() = runTest {
        song("Mere Sapnon Ki Rani", artist = "Kishore Kumar", album = "Aradhana")
        song("Kishore Hits", artist = "Other")

        val found = search.search("kish")

        assertEquals(listOf("Kishore Hits", "Mere Sapnon Ki Rani"), found.songs.map { it.title })
        assertEquals(listOf("Kishore Kumar"), found.artists.map { it.name })
    }

    @Test
    fun `words in any order match across title, artist and album`() = runTest {
        song("Pyar Hua Ikrar Hua", artist = "Lata Mangeshkar", album = "Shree 420")
        song("Pyar Kiya", artist = "Rafi")

        assertEquals(listOf("Pyar Hua Ikrar Hua"), titles("lata pyar"))
        assertEquals(listOf("Pyar Hua Ikrar Hua"), titles("pyar lata"))
        assertEquals(listOf("Pyar Hua Ikrar Hua"), titles("420 pyar mangesh"))
    }

    @Test
    fun `case and accents do not matter, composed or decomposed`() = runTest {
        song("Raga Bhairavi", artist = "Pt. Bhimsen Joshi")
        song("Caf\u00E9 Blues", artist = "Beyonc\u00E9")
        val decomposed = Normalizer.normalize("Caf\u00E9 Noir", Normalizer.Form.NFD)
        song(decomposed)

        assertEquals(listOf("Raga Bhairavi"), titles("BHIMSEN"))
        assertEquals(listOf("Raga Bhairavi"), titles("bhimsen"))
        assertEquals(listOf("Caf\u00E9 Blues", decomposed), titles("cafe"))
        assertEquals(listOf("Caf\u00E9 Blues", decomposed), titles("CAF\u00C9"))
        assertEquals(listOf("Caf\u00E9 Blues"), titles("beyonce"))
        assertEquals(
            listOf("Caf\u00E9 Blues", decomposed),
            titles(Normalizer.normalize("caf\u00E9", Normalizer.Form.NFD)),
        )
    }

    @Test
    fun `apostrophes and punctuation inside a word do not break the match`() = runTest {
        song("Dil Se Re")
        song("Five O'Clock Shadow")
        song("Don\u2019t Stop")
        song("Dil-e-Nadan")

        assertEquals(listOf("Dil Se Re"), titles("dil se"))
        assertEquals(listOf("Five O'Clock Shadow"), titles("o'clock"))
        assertEquals(listOf("Don\u2019t Stop"), titles("don't"))
        assertEquals(listOf("Dil-e-Nadan"), titles("dil-e"))
    }

    @Test
    fun `a word in the middle of a name is found`() = runTest {
        song("Ek Pyar Ka Nagma Hai", artist = "Lata Mangeshkar")

        assertEquals(listOf("Ek Pyar Ka Nagma Hai"), titles("nagma"))
        assertEquals(listOf("Lata Mangeshkar"), search.search("mangeshkar").artists.map { it.name })
    }

    @Test
    fun `an exact title comes before a longer title that starts with it`() = runTest {
        song("Dil Se Re")
        song("Dil Se Dil Tak")
        song("Dil Se")
        song("Dil-Se")

        assertEquals("Dil Se", titles("dil se").first())
        assertEquals("Dil Se", titles("DIL SE!").first())
    }

    @Test
    fun `a song whose title starts with the text comes before one with an artist or album match only`() = runTest {
        song("Aaja", artist = "Kishore Kumar")
        song("Kishore Ki Yaad", artist = "Others")
        song("Zindagi Ek Safar", artist = "Kishore Kumar", album = "Kishore Gold")

        assertEquals("Kishore Ki Yaad", titles("kishore").first())
    }

    @Test
    fun `a name that starts with the text comes before one that has the word later`() = runTest {
        song("one", artist = "Rafi Kumar", album = "Rafi Hits")
        song("two", artist = "Kumar Sanu", album = "Best of Kumar")

        val found = search.search("kumar")

        assertEquals(listOf("Kumar Sanu", "Rafi Kumar"), found.artists.map { it.name })
        assertEquals(listOf("Best of Kumar"), found.albums.map { it.title })
    }

    @Test
    fun `one letter finds names that start with it and the limit holds`() = runTest {
        repeat(300) { song("Song $it", artist = "Artist $it") }
        song("Aaja Re")

        val found = search.search("a", limit = 5)

        assertEquals(5, found.songs.size)
        assertEquals("Aaja Re", found.songs.first().title)
        assertEquals(5, found.artists.size)
    }

    @Test
    fun `a very long text and many words do not fail`() = runTest {
        song("Raga")

        val words = (1..500).joinToString(" ") { "word$it" }
        assertTrue(search.search(words).isEmpty)
        assertTrue(search.search("x".repeat(5_000)).isEmpty)
        assertEquals(listOf("Raga"), titles("raga " + "\u0301".repeat(1_000)))
    }

    @Test
    fun `quotes and operators typed by the person are only text`() = runTest {
        song("Rock And Roll", artist = "NEAR NOT")
        song("He said \"hello\"")

        val typed = listOf(
            "\"", "\"\"\"", "rock\"", "\"rock", "rock AND", "OR", "NOT", "NEAR/2", "NEAR(rock roll)", "-rock",
            "rock*", "(rock", "col:", "title:rock", "^rock", "a OR b", "'", "''",
        )
        typed.forEach { search.search(it) }
        assertEquals(listOf("Rock And Roll"), titles("rock AND roll"))
        assertEquals(listOf("Rock And Roll"), titles("\"rock\""))
        assertEquals(listOf("He said \"hello\""), titles("\"hello\""))
        assertEquals(listOf("Rock And Roll"), titles("NEAR"))
    }

    @Test
    fun `names in Devanagari and Telugu are found by word, prefix and across fields`() = runTest {
        song(
            "\u0932\u0917 \u091C\u093E \u0917\u0932\u0947",
            artist = "\u0932\u0924\u093E \u092E\u0902\u0917\u0947\u0936\u0915\u0930",
            album = "\u0935\u094B \u0915\u094C\u0928 \u0925\u0940",
        )
        song(
            "\u0C0E\u0C02\u0C26\u0C30\u0C4B \u0C2E\u0C39\u0C3E\u0C28\u0C41\u0C2D\u0C3E\u0C35\u0C41\u0C32\u0C41",
            artist = "\u0C24\u0C4D\u0C2F\u0C3E\u0C17\u0C30\u0C3E\u0C1C\u0C41",
        )

        assertEquals(1, titles("\u0932\u0924\u093E \u0917\u0932\u0947").size)
        assertEquals(1, titles("\u0935\u094B \u0932\u0917").size)
        assertEquals(1, titles("\u0C2E\u0C39\u0C3E\u0C28\u0C41 \u0C24\u0C4D\u0C2F\u0C3E\u0C17").size)
    }

    @Test
    fun `albums and artists come once, also when many songs match`() = runTest {
        repeat(5) { song("Raga $it", artist = "Raga Man", album = "Raga Album") }

        val found = search.search("raga")

        assertEquals(1, found.artists.size)
        assertEquals(1, found.albums.size)
        assertEquals(5, found.albums.single().songCount)
        assertEquals(5, found.songs.size)
    }

    @Test
    fun `names with initials are found however the person types them`() = runTest {
        song("Ee Reyi", artist = "S.P. Balasubrahmanyam", album = "Hits")
        song("Kaise Jiyunga", artist = "K. J. Yesudas")
        song("Mercy", artist = "A.R. Rahman")
        song("Janaki Song", artist = "S. Janaki")
        song("Other", artist = "Spice Girls")

        listOf("spb", "sp", "s.p.", "s p", "s.p. bala", "sp balasub", "S P B").forEach { typed ->
            assertTrue(typed, "Ee Reyi" in titles(typed))
        }
        assertEquals(listOf("Ee Reyi"), titles("sp bala"))
        assertEquals(listOf("Kaise Jiyunga"), titles("kj yesudas"))
        assertEquals(listOf("Kaise Jiyunga"), titles("k.j. yesu"))
        assertEquals(listOf("Mercy"), titles("ar rahman"))
        assertEquals(listOf("A.R. Rahman"), search.search("arr").artists.map { it.name })
        assertEquals(listOf("S.P. Balasubrahmanyam"), search.search("spb").artists.map { it.name })
        // One initial before a name is not joined with anything, and the plain word still works.
        assertEquals(listOf("Janaki Song"), titles("s janaki"))
        assertEquals(listOf("Janaki Song"), titles("janaki"))
    }

    @Test
    fun `two ways to write the same letter are one`() = runTest {
        // U+095B is the Hindi letter za in one piece; keyboards send ja and the dot as two characters.
        song("\u095B\u0902\u091C\u0940\u0930")
        song("\uFF32\uFF41\uFF47\uFF41")

        assertEquals(1, titles("\u091C\u093C\u0902\u091C\u0940").size)
        assertEquals(1, titles("\u095B\u0902\u091C\u0940").size)
        assertEquals(1, titles("raga").size)
    }
}
