# ADR 0067: FLAC files

- Status: accepted, 5 Dec 2026. Builds on ADR 0010 (library scan), ADR 0045 (embedded lyrics), ADR 0050 (volume levelling) and ADR 0064 (songs from a storage source).
- Rules: D7, A12.
- Decision D100.

## Context

The scan took only `.mp3`, `.aac` and `.m4a`, so FLAC files never reached the library. People keep lossless albums as FLAC. The default extractors of Media3 already open FLAC, and Android has a FLAC decoder from API 27, below our minSdk of 31. The only gaps were the format lists and the tag readers, which knew ID3 frames and iTunes atoms but not the Vorbis comments a FLAC file keeps its tags in.

## Decisions

| Decision | Options looked at | Reason |
|---|---|---|
| Add `.flac` to `ScanFilter` and `flac` (`audio/flac`) to `StorageWalk` | Accept every audio file MediaStore knows | Each format we take is one we have tested end to end. Opus, Vorbis, WAV and ALAC can follow the same way when someone needs them |
| `TagReader` tries `FlacExtractor` after the M4A reader and before the MP3 reader | A separate FLAC tag parser | The same reader the player uses, so a tag means the same in both places. The MP3 reader goes last because it searches far into a file for a frame |
| Vorbis comments are read under the name of the matching ID3 frame for cloud song tags (`TITLE` as `TIT2` and so on), as `REPLAYGAIN_*` for volume levelling and as `LYRICS` or `UNSYNCEDLYRICS` for lyrics | A second path per format | One place for each kind of tag. Every text is cleaned and cut as before (D7) |
| `TagReader` runs the FLAC reader only on a file that starts with `fLaC`, also right after an ID3 tag | Run it on every file | Its sniff reads the whole ID3 tag of an MP3 before it gives up, so a cloud MP3 with a big cover would come over the network twice |
| Each reader try may read at most 16 MiB of a file | Trust the step limit | The FLAC reader reads all metadata blocks in one step, so a file whose blocks never end would otherwise be read to its end, over the network for a cloud file. Tags with a cover picture fit well within the budget |
| No gapless change | A FLAC delay correction | FLAC has no encoder delay, so tracks join with no gap as they are |

## Results

- `ScanFilterTest` and `StorageWalkTest` take FLAC files in any case. A test FLAC file (`core/playback/src/test/resources/flac/with-tags.flac`, one second, tags in Vorbis comments) proves the cloud tags and length, the FLAC check after an ID3 tag and the budget (`TagReaderTest`), (`DefaultStorageTagReaderTest`), ReplayGain (`ReplayGainTagsTest`), lyrics (`SongLyricsTest`) and the format line (`SongFormatsTest`).
- Playing a FLAC album on a phone and in the car is manual test 158.
