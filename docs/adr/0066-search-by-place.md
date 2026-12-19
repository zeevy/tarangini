# ADR 0066: Search by place: phone, cloud or downloaded

- Status: accepted, 4 Dec 2026. Builds on ADR 0014 (library search), ADR 0064 (songs from a storage source) and ADR 0065 (downloads).
- Rules: H10, P8.
- Decision D99.

## Context

Cloud songs are rows of the library with a row in the search table, so search already finds them. With songs on the phone and in a cloud storage, a person wants to know which songs found can play right now, also with no network, and to look only there. The download state is not in the database: it lives in the download index of Media3.

## Decisions

| Decision | Options looked at | Reason |
|---|---|---|
| `SearchPlace` (`ALL`, `PHONE`, `CLOUD`, `DOWNLOADED`) is a parameter of `SearchRepository.search`, default `ALL` | A second search function; filtering on the screen | One search for every caller (D36). The car and a spoken "play ..." keep `ALL`, so the browse tree and voice do not change |
| `PHONE` and `CLOUD` pass the song source to the three search queries. Albums and artists show only when they have a matching song of that place, and their song count stays the count of all their songs | Hide albums and artists when a place is picked | The album screen lists all its songs, so the count says what the person will see there |
| `DOWNLOADED` reads the ids and source ids of the matching cloud songs in the order of the search (at most 20,000, the most files of one source), keeps those whose download is done, then reads only those rows. It finds no albums and no artists | Copy the download state into the songs table; pass all downloaded addresses into the query | The download index stays the one place of the state. A list of addresses can pass the limit of values in one statement. A download is one song, not an album |
| `SongDownloads` reaches the search through `dagger.Lazy` | A plain parameter | A search from the car never opens the download manager |
| The chips Everywhere, Phone, Cloud and Downloaded sit under the field, only when there is a cloud storage. A new chip searches at once, with no typing pause. With Downloaded, a download that is done or removed searches again | Always show the chips; a menu | Rule H10 and a clean phone app: a person with only phone songs sees nothing new. The first chip is "Everywhere" and not "All": the contrast check measures a three letter word too light |
| Song rows of the results get the download mark and the menu entries "Download" and "Remove download". This replaces the line of ADR 0065 that search has no download entries | Keep search without downloads | With the Downloaded chip, search is a place to look at downloads, so the rows must show and change them. `SongDownloads.pickIn(scope)` in `core:ui` builds the entries for the library and search alike |

## Results

- `DefaultSearchRepositoryTest` covers each place, the order and limit of downloaded songs, and that only a search for downloads opens them. `SearchViewModelTest` covers the place, the search at once and the search again on a download change. `SearchContentTest` and `SearchScreenshotTest` cover the chips, the mark and the menu, the texts for nothing found, the lit chip at the largest font and the accessibility checks.
- A search for downloaded songs in flight mode needs a phone: manual test 157.
