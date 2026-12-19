# ADR 0077: Cloud scan schedule and fingerprint

- Status: accepted, 6 Dec 2026. Builds on ADR 0064 (songs from a storage source) and ADR 0012 (auto rescan).
- Decision D120.

## Context

Every library scan also walked the whole cloud tree, with one list request per folder. A scan ran at every app start, 2 seconds after any change to the phone's music files, and from `RescanWorker` while the app was closed. A library of 20,000 songs in 2,000 album folders made more than 2,000 requests each time, also when nothing in the cloud had changed. S3 has no change time for a folder, so the app cannot ask one folder whether it changed.

## Decisions

- A source may list all its files in one flat listing (`StorageSource.listAll()`). The S3 source does this with ListObjectsV2 without a delimiter, 1,000 keys per request. A source that cannot gives null, and the walk goes folder by folder as before. Song addresses stay the same either way. The S3 source reads at most 100 pages (100,000 keys); when that cap is hit before 20,000 audio files it gives null, because a cut list would make songs look gone.
- After a complete listing the scan works out a fingerprint of the source: the file count, the newest change time and a hash of every file's id, size and change time. It is kept on the phone with the time of the last cloud scan, per source. When the fingerprint has not changed, the scan stops there: no plan, no writes, no tag reads, no library change and no car notice. The time and the fingerprint are saved only after a good scan: a complete walk of a listing that is not empty, with every tag read. Any other scan clears both, so a locked source (it lists no files), a failed tag read or a cut walk is looked at again at the next start. A forced scan always makes the plan, also when the fingerprint is the same. It also reads again the tags of a file the scan gave up on (three failed reads in a row); a scan that is not forced leaves such a file alone until its change time changes. This way "Rescan now" repairs songs whose tags failed once, for example while the storage was being changed.
- The phone scan runs as before. The cloud part runs at app start only when the last cloud scan of that source is older than 6 hours. Opening the Library tab scans the cloud only when due. The Rescan button, a new source and a change of a source's settings always scan the cloud. A change to the phone's music files scans only the phone.

## Consequences

- Most app starts make no cloud request. A start after 6 hours makes about one request per 1,000 files, and writes nothing when the cloud has not changed.
- A song added to the cloud shows after up to 6 hours, or at once after Rescan.
- A source without a flat listing still pays one request per folder, but only when a cloud scan is due.
