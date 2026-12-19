# ADR 0064: Songs from a storage source

- Status: accepted, 4 Dec 2026. Builds on ADR 0049 (the storage source hook), ADR 0010 (the library scan) and ADR 0004 (who may play what).
- Rules: H1, H2, A1, A3.
- Decision D97.

## Context

ADR 0049 added the `StorageSource` hook but left the scan and the player on their own path for the phone. The premium module now brings a cloud source (S3 first), so its songs must join the library, show in every list and in the car, and play through the one player. A cloud file comes from outside the phone and over the network, so names, sizes and tags cannot be trusted and a list can fail at any time.

## Decisions

| Decision | Options looked at | Reason |
|---|---|---|
| A cloud song is a row of `songs` with the source `STORAGE` and its `StorageAddress` as the source id and the media address: `tarangini-storage://<source id>/<path encoded as one part>` | A table of its own for cloud songs | Every list, the queue, favourites, playlists, history and the car read `songs`. One row kind keeps them all working with no change. The enum is stored as text, so no schema change is needed |
| The address has a strict form: a source id of `[a-z0-9-]{1,32}`, the whole path percent encoded, at most 1,024 characters. `StorageAddress.parse` refuses anything else | A plain `scheme://id/path` | A path with `?`, `#` or `..` would be split by a URI parser. One encoded part comes back exactly as it went in |
| `StorageScan` walks each source folder by folder from the top, after the phone scan, with limits: 10 folders deep, 5,000 folders, 25,000 entries in one folder, 20,000 files, at most 20 sources, names cut to 255 characters, only `.mp3`, `.aac` and `.m4a`, a file listed twice kept once, and a folder seen before is not walked again. A walk that stops at a count limit adds and changes songs but marks none as gone | Ask the source for one flat list | A flat list of a large bucket can be very long. The limits keep a faulty or hostile source from filling the database or looping, and a cut walk must not cost the songs it did not reach their favourites |
| A source that fails to list keeps all its songs as they are. The songs of a source that is gone from the set leave the lists as missing but are never removed for good | Mark the songs of a failed source as missing at once; remove the songs of a gone source after 30 days | No network for a day must not empty the library. A source can be gone for a while (the connection is removed and added again, the subscription lapses), and when it comes back its songs come back with their favourites and playlist places |
| Tags are read only for files that are new or changed (size or change time), 8 at a time, with the readers of the player through the source's own `open` | Read every file at each scan, or read no tags | Reading tags costs a request per file. Most scans change nothing, so most scans read nothing. A file whose tags fail to read keeps its file name as the title and is saved with a change time no file has, so the next scan reads it again. The songs are written in parts of 200 as their tags come in, so a long first scan that is stopped keeps what it read. Control characters and direction marks are taken out of tag text |
| The folder of a cloud song is `storage.<source id>/` and the folders on the way. `StorageNames` shows the top folder with the name of the source | The path of the source as it is | The songs of a source stay under one top folder in the Folders list and never mix with the folders of the phone |
| The player reads a storage address through `StorageDataSource`, which calls `StorageSource.open` with the range Media3 asks for. `StorageRouting` sends storage addresses there and everything else to the old path | A second player for cloud songs | Rule H1: one player. The checks of ADR 0004 stay: `toPlayable` accepts a storage address only in the strict form, and a caller still cannot hand the player anything else |
| Cloud songs get no cover picture and no lyrics in this change | Read the picture and the lyrics over the network | Each would cost more requests per song. The tile with the first letters of the album is shown, as for a phone song with no picture |
| `SettingsExtension` (in `core:ui/extension`) lets another module add rows to Settings, after the library rows. The shared rows (`SettingsSection`, `SettingsRow`, `SettingsSwitchRow`) move to `core:ui/component` | A Settings screen of the premium module only | The setup of a cloud source belongs with the library it fills, and the rows must look the same as the others |
| The debug build has `DebugFolderSource` (id `debug-folder`): the folder `debug-storage` of the app's own files, read as if it were a cloud storage | Test only with the real S3 source | The core build has no cloud source. A folder that `adb push` can fill lets the whole path be checked on a phone with no account and no network |

## Results

- With no cloud source the core build scans and plays as before: the walk skips the source `local`.
- `StorageScanTest`, `StorageWalkTest`, `StorageAddressTest`, `StorageDataSourceTest` and `DefaultStorageTagReaderTest` cover the limits, the failures and the address form.
- When the cloud part of a scan runs, and how an unchanged source is skipped, is in ADR 0077 (cloud scan schedule and fingerprint).
- The S3 setup is 3 steps (Bucket, Key, Test) on the Cloud storage page (#348, D149). The region of an AWS bucket comes from the header `x-amz-bucket-region` of one HEAD request with no key. Nothing is saved until the test passes, and a failure shows one cause and never the answer text of S3.
