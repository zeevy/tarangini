# ADR 0083: Read a cloud song to its end once it has played 30 seconds

- Status: accepted, 10 Dec 2026.
- Decision D128.

## Context

The player kept the default buffer of Media3: it read about 50 to 60 seconds ahead and then topped up in bursts of 2 to 4 MB about once a minute. On the Pixel 6a over Wi-Fi each burst came in under a second. My songs live in S3 Glacier Instant Retrieval, where every read is a request with a retrieval fee, and a seek back read the same part of the file again. Mobile data in India is fast enough that a whole song (7 MB on average) comes in a few seconds.

## Decisions

- `WholeSongLoadControl` in `core:playback/player` wraps the default load control of Media3 and is set in `createPlayer`.
- Once the song that plays has played 30 seconds and comes from a storage source, loading goes on to the end of that song in one stream. The default rule decides alone before 30 seconds, for phone files and for the next song in the queue.
- A memory cap of 48 MB for all read sound stops the whole song read. Then the default rule takes over again.
- The last 2 minutes of played sound stay in memory for every song (back buffer, Media3 sets it per player), so a seek back reads nothing again. Time limits go before the size limit, so the kept sound can never stop the reading ahead.

| Choice | Not chosen | Why |
|---|---|---|
| Read the rest after 30 seconds heard | Read every song whole from the start | A song skipped in its first seconds would cost a whole read |
| Memory buffer of the player | A disk cache of played songs | No files to clean up, and downloads stay the only songs kept on the phone |
| Only the song that plays | Larger buffer for every song | A larger buffer would read the next songs whole before they are heard |

## What follows

- A cloud song that plays past 30 seconds is one request to its end, plus one at the start. A seek back within 2 minutes and a seek forward inside the read part need no request.
- The app can hold up to 48 MB of sound in memory while a long cloud song plays.
- A seek forward past the read part, and a song longer than the cap, still read as before.
