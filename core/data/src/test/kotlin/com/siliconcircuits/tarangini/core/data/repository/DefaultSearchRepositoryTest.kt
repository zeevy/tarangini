/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.data.repository

import com.siliconcircuits.tarangini.core.data.local.addSong
import com.siliconcircuits.tarangini.core.data.local.entity.SongSource
import com.siliconcircuits.tarangini.core.data.local.testDatabase
import com.siliconcircuits.tarangini.core.domain.download.DownloadState
import com.siliconcircuits.tarangini.core.domain.download.SongDownload
import com.siliconcircuits.tarangini.core.domain.model.SearchPlace
import com.siliconcircuits.tarangini.core.domain.model.SearchResults
import com.siliconcircuits.tarangini.core.domain.storage.StorageAddress
import com.siliconcircuits.tarangini.core.testing.library.FakeSongDownloads
import dagger.Lazy
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DefaultSearchRepositoryTest {
    private val database = testDatabase()
    private val downloads = FakeSongDownloads()
    private var downloadsOpened = false
    private val search = DefaultSearchRepository(
        database.searchDao(),
        database.libraryDao(),
        Lazy {
            downloadsOpened = true
            downloads
        },
    )
    private var nextFileId = 1

    @After
    fun closeDatabase() = database.close()

    private suspend fun song(title: String, artist: String = "Artist", album: String = "Album"): Long =
        database.addSong(title, artist, album, "${nextFileId++}")

    /** Saves a cloud song and returns its media address. */
    private suspend fun cloudSong(title: String, artist: String = "Artist", album: String = "Album"): String {
        val address = StorageAddress("debug-folder", "${nextFileId++}.mp3").uri
        database.addSong(title, artist, album, sourceId = address, source = SongSource.STORAGE)
        return address
    }

    private fun downloaded(vararg addresses: String, state: DownloadState = DownloadState.DONE) {
        downloads.states.value +=
            addresses.associateWith { SongDownload(state, if (state == DownloadState.DONE) 100 else 40) }
    }

    private fun SearchResults.names() = Triple(songs.map { it.title }, albums.map { it.title }, artists.map { it.name })

    @Test
    fun `a part from the middle of a word finds songs, albums and artists`() = runTest {
        song("Raga of Dawn", artist = "M Balamuralikrishna", album = "Sankarabharanam")

        listOf("murali", "Krishna", "bala murali krishna", "bala muralikrishna").forEach { text ->
            val found = search.search(text)

            assertEquals(text, listOf("Raga of Dawn"), found.songs.map { it.title })
            assertEquals(text, listOf("M Balamuralikrishna"), found.artists.map { it.name })
        }
        assertEquals(listOf("Sankarabharanam"), search.search("bharan").albums.map { it.title })
    }

    @Test
    fun `a word that starts with the text comes before a word that only holds it`() = runTest {
        song("Alone", artist = "M Balamuralikrishna")
        song("Sweet Murali")

        assertEquals(listOf("Sweet Murali", "Alone"), search.search("murali").songs.map { it.title })
        assertEquals(listOf("Sweet Murali"), search.search("murali", limit = 1).songs.map { it.title })
    }

    @Test
    fun `two letters or less match only the start of a word`() = runTest {
        song("Aradhana")

        assertTrue(search.search("ra").isEmpty)
        assertTrue(search.search("ara ha").isEmpty)
    }

    @Test
    fun `without the middle of words only the start of a word counts`() = runTest {
        song("Alone", artist = "M Balamuralikrishna")

        assertTrue(search.search("murali", inside = false).isEmpty)
        assertFalse(search.search("murali").isEmpty)
    }

    @Test
    fun `one syllable with its vowel signs is one letter and has to start a word`() = runTest {
        song("శ్రీకాంత్")

        assertTrue(search.search("కాం").isEmpty)
    }

    @Test
    fun `a part from the middle of a word finds a downloaded song`() = runTest {
        downloaded(cloudSong("Alone", artist = "M Balamuralikrishna"))
        cloudSong("Waiting", artist = "M Balamuralikrishna")

        val found = search.search("murali", place = SearchPlace.DOWNLOADED)

        assertEquals(listOf("Alone"), found.songs.map { it.title })
    }

    @Test
    fun `results come in three groups, songs, albums and artists`() = runTest {
        song("Morning Raga", artist = "Ravi Shankar", album = "Live in Delhi")
        song("Delhi Nights", artist = "Asha", album = "City Songs")
        song("Evening", artist = "Delhi Brothers", album = "First")

        val found = search.search("delhi")

        assertEquals(
            Triple(
                listOf("Delhi Nights", "Evening", "Morning Raga"),
                listOf("Live in Delhi"),
                listOf("Delhi Brothers"),
            ),
            found.names(),
        )
        assertEquals(1, found.albums.single().songCount)
        assertEquals("Ravi Shankar", found.albums.single().artist)
        assertEquals(found.songs.single { it.title == "Morning Raga" }.artworkUri, found.albums.single().artworkUri)
        assertEquals(1, found.artists.single().songCount)
    }

    @Test
    fun `a title that starts with the text comes first, then a word in the title, then artist and album`() = runTest {
        song("A song", artist = "Raga Group")
        song("The Raga of Dawn")
        song("Raga Bhairavi")
        song("Night Raga")
        song("Raga: Yaman")

        assertEquals(
            listOf("Raga Bhairavi", "Raga: Yaman", "Night Raga", "The Raga of Dawn", "A song"),
            search.search("raga").songs.map { it.title },
        )
    }

    @Test
    fun `albums and artists that start with the text come first`() = runTest {
        song("one", artist = "The Rain Band", album = "After the Rain")
        song("two", artist = "Rain Tree", album = "Rain Songs")

        val found = search.search("rain")

        assertEquals(listOf("Rain Songs", "After the Rain"), found.albums.map { it.title })
        assertEquals(listOf("Rain Tree", "The Rain Band"), found.artists.map { it.name })
    }

    @Test
    fun `every word must match, and the words of a song may be in different places`() = runTest {
        song("Morning Raga", artist = "Ravi Shankar", album = "Live in Delhi")
        song("Morning Walk", artist = "Other")

        val found = search.search("morn ravi")

        assertEquals(Triple(listOf("Morning Raga"), emptyList<String>(), emptyList<String>()), found.names())
        assertEquals(listOf("Ravi Shankar"), search.search("SHANK  rav").artists.map { it.name })
    }

    @Test
    fun `the start of a word of an Indian script does not find a word with another vowel`() = runTest {
        // Per script: a word, the start of it, and a start with the same consonant and another vowel.
        val words = listOf(
            Triple("గోవిందా", "గో", "గా"),
            Triple("गोविंदा", "गो", "गा"),
            Triple("கோவிந்தா", "கோ", "கா"),
            Triple("ಗೋವಿಂದಾ", "ಗೋ", "ಗಾ"),
            Triple("ഗോവിന്ദാ", "ഗോ", "ഗാ"),
            Triple("গোবিন্দ", "গো", "গা"),
        )
        words.forEach { (word, _, _) -> song(word) }

        words.forEach { (word, start, otherVowel) ->
            assertEquals(listOf(word), search.search(start).songs.map { it.title })
            assertEquals(word, emptyList<String>(), search.search(otherVowel).songs.map { it.title })
            // The bare consonant is the start of the word as it is written.
            assertEquals(listOf(word), search.search(start.take(1)).songs.map { it.title })
        }
    }

    @Test
    fun `Telugu and Hindi text finds songs with such tags`() = runTest {
        song("ఎందరో మహానుభావులు", artist = "త్యాగరాజు", album = "పంచరత్న కృతులు")
        song("रघुपति राघव", artist = "विष्णु दिगंबर", album = "भजन")

        assertEquals(listOf("ఎందరో మహానుభావులు"), search.search("మహాను").songs.map { it.title })
        assertEquals(listOf("త్యాగరాజు"), search.search("త్యాగ").artists.map { it.name })
        assertEquals(listOf("పంచరత్న కృతులు"), search.search("కృతు").albums.map { it.title })
        assertEquals(listOf("रघुपति राघव"), search.search("राघव").songs.map { it.title })
    }

    @Test
    fun `a text of signs only, or of nothing, finds nothing and does not fail`() = runTest {
        song("Plain")

        listOf("", "   ", "!!!", "\"", "* - ()", "'; --", "%_").forEach { text ->
            assertTrue(text, search.search(text).isEmpty)
        }
    }

    @Test
    fun `signs and search operators in the text are only text`() = runTest {
        song("Rock - Roll", artist = "AC/DC", album = "OR NOT")

        assertEquals(listOf("Rock - Roll"), search.search("rock & roll").songs.map { it.title })
        assertEquals(listOf("AC/DC"), search.search("ac/dc").artists.map { it.name })
        assertEquals(listOf("OR NOT"), search.search("OR NOT").albums.map { it.title })
        assertEquals(listOf("Rock - Roll"), search.search("\u0301 rock, roll!").songs.map { it.title })
        assertTrue(search.search("rock OR zzz").isEmpty)
        assertTrue(search.search("title:zzz").isEmpty)
    }

    @Test
    fun `a song whose file is gone is not found, and neither are its album and artist`() = runTest {
        val gone = song("Gone", artist = "Lost", album = "Missing")
        database.libraryDao().markMissing(listOf(gone), at = 1)

        assertTrue(search.search("gone").isEmpty)
        assertTrue(search.search("lost").isEmpty)
        assertTrue(search.search("missing").isEmpty)
    }

    @Test
    fun `each group has at most as many rows as were asked for`() = runTest {
        repeat(5) { song("Raga $it", artist = "Raga artist $it", album = "Raga album $it") }

        val found = search.search("raga", limit = 3)

        assertEquals(Triple(3, 3, 3), Triple(found.songs.size, found.albums.size, found.artists.size))
        listOf(0, 101).forEach { limit ->
            assertTrue(runCatching { search.search("raga", limit) }.exceptionOrNull() is IllegalArgumentException)
        }
    }

    @Test
    fun `only the start of a very long text is used`() = runTest {
        song("Rock - Roll")

        assertEquals(listOf("Rock - Roll"), search.search("rock" + " ".repeat(100_000) + "zzz").songs.map { it.title })
    }

    @Test
    fun `the phone place finds only songs on the phone, and their albums and artists`() = runTest {
        song("Rain Song", artist = "Rain Band", album = "Rain Days")
        cloudSong("Rain Cloud", artist = "Rain Sky", album = "Rain Air")

        val found = search.search("rain", place = SearchPlace.PHONE)

        assertEquals(Triple(listOf("Rain Song"), listOf("Rain Days"), listOf("Rain Band")), found.names())
        assertFalse(downloadsOpened)
    }

    @Test
    fun `the cloud place finds only cloud songs, downloaded or not, and their albums and artists`() = runTest {
        song("Rain Song", artist = "Rain Band", album = "Rain Days")
        cloudSong("Rain Cloud", artist = "Rain Sky", album = "Rain Air")
        downloaded(cloudSong("Rain Kept", artist = "Rain Sky", album = "Rain Air"))

        val found = search.search("rain", place = SearchPlace.CLOUD)

        assertEquals(Triple(listOf("Rain Cloud", "Rain Kept"), listOf("Rain Air"), listOf("Rain Sky")), found.names())
        // An album counts all its songs, as its screen lists them all.
        assertEquals(2, found.albums.single().songCount)
    }

    @Test
    fun `every place together is what a search with no place finds`() = runTest {
        song("Rain Song")
        cloudSong("Rain Cloud")

        assertEquals(search.search("rain"), search.search("rain", place = SearchPlace.ALL))
        assertEquals(listOf("Rain Cloud", "Rain Song"), search.search("rain").songs.map { it.title })
        assertFalse(downloadsOpened)
    }

    @Test
    fun `downloaded finds only cloud songs whose download is done, with no albums or artists`() = runTest {
        song("Rain Song")
        val done = cloudSong("Rain Done", album = "Rain Album")
        val waiting = cloudSong("Rain Waiting")
        val failed = cloudSong("Rain Failed")
        cloudSong("Rain Never")
        downloaded(done)
        downloaded(waiting, state = DownloadState.WAITING)
        downloaded(failed, state = DownloadState.FAILED)

        val found = search.search("rain", place = SearchPlace.DOWNLOADED)

        assertEquals(Triple(listOf("Rain Done"), emptyList<String>(), emptyList<String>()), found.names())
        assertEquals(done, found.songs.single().mediaUri)
    }

    @Test
    fun `downloaded songs keep the order of the search and the limit`() = runTest {
        downloaded(cloudSong("The Raga of Dawn"))
        cloudSong("Raga Never")
        downloaded(cloudSong("Raga Bhairavi"))
        downloaded(cloudSong("Night Raga"))
        downloaded(cloudSong("A song", artist = "Raga Group"))

        assertEquals(
            listOf("Raga Bhairavi", "Night Raga", "The Raga of Dawn", "A song"),
            search.search("raga", place = SearchPlace.DOWNLOADED).songs.map { it.title },
        )
        assertEquals(
            listOf("Raga Bhairavi", "Night Raga"),
            search.search("raga", limit = 2, place = SearchPlace.DOWNLOADED).songs.map { it.title },
        )
    }

    @Test
    fun `downloaded finds nothing when nothing is downloaded or the text has no word`() = runTest {
        cloudSong("Rain Cloud")

        assertTrue(search.search("rain", place = SearchPlace.DOWNLOADED).isEmpty)
        downloaded(cloudSong("Rain Kept"))
        assertTrue(search.search("!!", place = SearchPlace.DOWNLOADED).isEmpty)
    }

    @Test
    fun `the closest name is a song title, an artist or an album`() = runTest {
        song("Morning Raga", artist = "Ilaiyaraaja", album = "Bhairavi Songs")

        assertEquals("Morning Raga", search.closestName("morning ragaa"))
        assertEquals("Ilaiyaraaja", search.closestName("ilayaraja"))
        assertEquals("Bhairavi Songs", search.closestName("bairavi songs"))
        assertNull(search.closestName("thunder"))
    }

    @Test
    fun `a song whose file is gone gives no close name`() = runTest {
        val gone = song("Lost Melody", artist = "Nobody Else", album = "Gone Album")
        database.libraryDao().markMissing(listOf(gone), at = 1)

        assertNull(search.closestName("lost melodi"))
        assertNull(search.closestName("nobody els"))
        assertNull(search.closestName("gone albm"))
    }

    @Test
    fun `a spelling mistake finds the name that is nearest`() = runTest {
        song("Devi Brova", album = "The Divine Trinity")

        val found = search.search("The Devine")

        assertEquals(listOf("The Divine Trinity"), found.albums.map { it.title })
        assertEquals(listOf("Devi Brova"), found.songs.map { it.title })
    }

    @Test
    fun `a spelling mistake finds nothing when the start of a word only is asked for`() = runTest {
        song("Devi Brova", album = "The Divine Trinity")

        assertTrue(search.search("The Devine", inside = false).isEmpty)
    }

    @Test
    fun `a text that is nowhere near a name still finds nothing`() = runTest {
        song("Devi Brova", album = "The Divine Trinity")

        assertTrue(search.search("thunder").isEmpty)
    }
}
