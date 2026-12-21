# ADR 0068: Library lists, played songs and cloud marks

- Status: accepted, 5 Dec 2026. Builds on ADR 0016 (library screens), ADR 0030 (favourites), ADR 0031 (play history) and ADR 0065 (downloads).
- Decisions D101 to D105.

## Context

A song counted as played after 10 seconds, so a song skipped after a short listen still went into Recent and Most played. The phone had no Recent or Most played list since Home was removed (D91). An album had Play and Shuffle, but an artist, a folder and a genre had no way to play or append all their songs. A playlist row had no heart. A cloud song showed a mark only while it downloaded or once it was downloaded, so a person could not see which songs need the network.

## Decisions

| Decision | Options looked at | Why |
|---|---|---|
| `CountPlays` takes the length of the item and needs 20% of it heard, rounded up to a whole millisecond; 10 seconds when the length is not known. Heard time grows only while the player plays, so a seek forward adds nothing | A fixed time. Half of the length. Count at the end | 20% is a real listen for a 3 minute song (36 s) and for a long raga, and a seek does not fake it |
| `ListPlay` (`feature:library/list`) holds Play all, Shuffle and Add to queue; `SongActions.listPlay(scope, source, read)` reads the whole list and plays it through `PlaybackController.play` or appends it through `PlaybackQueue.addToEnd`. `ListPlayBar` shows it, with a short toast of how many songs were added | A menu entry. A button per screen with its own code | One part for every list keeps the screens the same and is tested once |
| `HistoryViewModel` gives two parts, Recent and Most played (50 songs each), and since D115 a third, Never played, read in pages with `onLoadMore`, read again on a library or history change; `HistoryContent` shows them on a list card as two more Library chips | A new tab. A section on the player tab | The Library already holds every list; the bottom bar keeps three tabs |
| `PlaylistViewModel` gets the favourites through `PlaylistSongServices` (downloads and favourites), so it stays at the detekt limit of constructor parameters; `PlaylistSongRow` uses the same `FavouriteHeart` as `SongRow` | A second view model | The heart looks and works the same on every song row |
| `DownloadMark` takes a null download: a cloud song (`canDownload`) that was never downloaded gets `ic_cloud` in the grey of the second line; a done download gets `ic_cloud_done` in the accent colour | A mark only after a download | A person sees at once what plays with no network |
| A folder's Play all, Shuffle and Add to queue read `songsInFolder(id, page, withSubfolders = true)`: the songs of the folder and every folder below it, folder by folder in path order (a recursive query over `folders.parent_id`). The bar shows when the folder has songs or folders. The rows of the screen still list only its own songs | A new repository function (the interface is at the detekt limit of 10). Only the own songs | A top folder that holds only folders is where a person wants to play everything |

## Consequences

- A song shorter than about 3 seconds still counts once fully heard, because 20% of it is under the 10 second rule that no longer applies when the length is known.
- Add to queue reads the whole list, at most what `PagedList` reads for the screen; a very long folder appends through `QueueLoader` in parts (since ADR 0080 through `QueueCommands`).
- Since 21 Dec 2026 (D154) the 20% rule is gone: the person picks a time; see `0095-play-count-time.md`.
