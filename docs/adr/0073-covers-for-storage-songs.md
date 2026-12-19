# ADR 0073: Covers for songs of a storage source

- Status: accepted, 5 Dec 2026. Builds on ADR 0015 (album art), ADR 0029 (car artwork) and ADR 0064 (songs from a storage source).
- Rules: H1, K3, K13, D7, S2, S5.
- Decision D110.

## Context

A phone picks the cover of a local song from MediaStore. A cloud song has no MediaStore row, so every cloud song showed a letter tile in lists, the player, the mini player, the notification and the car. The owner's bucket has a `cover.jpg` of 600 px in every album folder, and most files also carry a picture inside (ID3 `APIC`, M4A `covr`, FLAC `PICTURE`). A library can hold more than 12,000 cloud songs, so the scan must not read covers.

## Decisions

| Decision | Options looked at | Reason |
|---|---|---|
| The cover address of a cloud song is `content://<authority>/storage/<source id>/<encoded path>`, made by `artworkUriOf` from the storage address. `Song.artworkUri`, the queue item and the car item all use it, and `ArtworkProvider` serves it | A new address scheme and a new Coil fetcher; a field on the song | Every screen already asks `artworkUriOf`, so no feature screen changes. The car and System UI can load a `content://` address of the app only |
| Look in this order: a picture file in the folder of the song, then the picture inside the song file, then nothing (the tile) | Embedded picture first | The folder file is made for this purpose and one read serves a whole album. A tag picture is often large and is read per song |
| The folder file is found with one `list` of the folder and one `open` of the file. The names are `cover.jpg`, `folder.jpg` and `front.jpg`, compared in lower case | A longer list of names, PNG files | Only the names the owner's bucket uses and the common ones. A list can grow later with a test |
| The picture inside a song is read with `TagReader`, the reader used for tags, through `StorageSource.open` with a `ByteRange`. For MP3 and FLAC the tag is at the start. For M4A the reader jumps to the `moov` box, which may be at the end, and fetches only that range. The front cover is taken, else the first picture. A picture over 8 MiB is ignored | A second ID3 and MP4 parser | One reader for tags and pictures, tested with the formats Media3 plays |
| The code is in `core:playback/artwork` (`StorageCovers`, `CoverCache`, `JpegScaler`, `Online`), not in `core:data` | `core:data` | The embedded picture needs the Media3 extractors, and `core:data` and `core:playback` may not depend on each other (A2) |
| Nothing is read during the scan. A cover is looked up when something asks the provider. At most 3 reads run at once, a lock for each folder lets the second ask wait for the first, and the result is saved | Read covers in the scan | The scan of 12,810 songs must stay fast. A lazy read costs one `list` and one file for each folder that is shown |
| A cover is saved as JPEG, 600 px at most, in `cacheDir/storage-covers`, named by a hash of the key (source id plus folder, or plus song). The folder holds at most 100 MB, and the files used longest ago go first. A JPEG of 600 px or less is saved as it came. Anything else is decoded in a reduced size and compressed at quality 85 | A cache in `noBackupFilesDir`; Coil's disk cache alone | The cache folder can be cleared by Android when the phone needs room, and the covers are made again. Coil's cache is keyed by the address, so the car and the notification would read the storage again. A hash keeps every path of the storage out of file names |
| A look with no result is saved as an empty marker file for one day | Look again at every scroll; keep it for ever | A list scrolls past the same row many times. A cover may be added to the bucket, so the marker ends |
| With no network nothing is read and nothing is saved, and a saved cover is still given. A failed read (the storage is down) stops all cover reads for 30 seconds and saves nothing | Try and wait for the time-out on each row | The check uses `ConnectivityManager`. Without the permission to see the network state the answer is "online" and a failed read does the same work. The app does not ask for that permission for this (H9) |
| Covers are read on any network, also when "Downloads on Wi-Fi only" is on | Follow that setting | A cover is some tens of kilobytes for each album |
| The caller checks of `ArtworkProvider` are unchanged: this app, the callers of the car, and system apps with `MEDIA_CONTENT_CONTROL`. The path is checked for form, length and control characters before the source is asked, and a source id that is not known gives no file | Open the provider to every app | S2. A cover says what music a person has |
| No key, no URL with a signature and no path of the storage is logged | | K13. The code logs nothing |

## Results

- `StorageCoversTest` covers the folder file and its name variants, one read for each folder, the picture inside MP3, M4A (with `moov` at the end) and FLAC files, the order, no picture at all, a saved cover and a saved "none", no network, a failing storage and an unknown source. `CoverCacheTest` covers the size limit and the marker time. `JpegScalerTest` covers the 600 px limit. `StorageArtworkProviderTest` covers the address, the caller check and refused addresses. `ArtworkTest` covers the address of a cloud song.
- The test files with a picture are made in the test (`PictureFiles`) from the sound files in the test resources, so no picture file is in the repo.
- Cover reads on a real S3 bucket, with the cache cleared, and the car need a phone and a head unit.

## Known limits

- A cover that is changed in the bucket shows the old picture until the cache is cleared. Only the "none" marker ends by itself.
- A folder that holds songs of more than one album (a flat bucket) gives all of them the one `cover.jpg` of that folder.
