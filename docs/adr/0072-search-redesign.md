# ADR 0072: Search redesign

- Status: accepted, 5 Dec 2026. Builds on ADR 0014 (library search), ADR 0017 (search screen) and ADR 0066 (search by place).
- Decision D109.
- Rules: D1, D2, D4, U1, U6, U9, U10, T1.

## Context

The library has about 16,000 songs: Hindi, Telugu, Tamil and Malayalam film songs, Indian classical, ghazals, devotional and English. Names come in Latin letters and in Indian scripts. The search of ADR 0014 was checked with tests for prefixes, any order of words, case, accents, signs, operators typed by the person, missing files, the limit of a group and names in Devanagari and Telugu. All of those already worked.

Two problems were found. A name with initials is cut into single letters by the search table, so "spb", "sp" and "arr" found nothing. These short forms are how people type "S.P. Balasubrahmanyam" and "A.R. Rahman". And one letter can be written in two ways (the Hindi letter za as one character, or as ja plus a dot), which the table does not join.

The screen showed three plain groups. The design asks for a display style field, chips, groups with a count and a screen for no results with tips and recent searches.

## Decisions

| Decision | Options looked at | Reason |
|---|---|---|
| `SearchText.indexed` writes each title, artist and album into the search table in compatibility composed form, followed by the joined initials ("SP") and the first letters of all the words ("SPB") when the name has an initial. `FtsQuery` puts a search text in the same form | A second table of short names; an `OR` in the query for each short word; fuzzy match on every query | Extra words in the same columns need no new column, no new query and no change of the ranking. An `OR` in a query depends on the query syntax of the phone's SQLite, and does not work after a column name |
| Database version 5 with the migration `SearchInitials`, which fills the table again from the songs in code | Wait for the next scan | A scan writes only songs that changed, so old rows would never get the new words |
| `RecentSearches` in `core:domain`, kept by `DefaultRecentSearches` in the settings store as one text, a line for each search, key `recent_searches`. At most 10, 60 characters each, newest first, the same text in another case once | A table in the database; a string set | An order is needed, and a string set has none. A table is more than ten short lines need |
| A search is kept when the person picks a result or presses the search key, and only when it found something | Keep every pause in typing | Typing "ra", "rag", "raga" would fill the list with the steps of one word |
| The chips All, Songs, Albums and Artists. All shows 8 rows of each group and "Songs · 8+" with a "See all" when there are more; a kind chip shows only that group with up to 100 rows. The place chips of ADR 0066 stay in a second row, only with a cloud storage | One long list of 20 rows of each group | The groups are all in view at once, and a person who wants more has one tap for it. The design has a Folders chip, which is not built because a folder search does not exist yet |
| A tap on a song of the overview reads the songs again with the most rows, so the queue has all the songs found, not only the 8 shown | Queue of the 8 shown | The queue should be what the person searched for |
| The state holds the character ranges of the matched words for each row (`SearchMatches`, `SearchMatch` in `core:domain`) | Mark the words in the rows now | The rows are in `core:ui` and are being rebuilt by other work. The ranges are ready for them |

## Consequences

- A search for "aga" still does not find "Raga". A word must start a word of the name (ADR 0014).
- An album that is split into one row for each artist (the file has no album artist tag) shows once for each artist. That comes from the scan, not from the search.
- A spelling that differs, such as "Kishor" and "Kishore", is not found. A transliteration table is a separate piece of work.
