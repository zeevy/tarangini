# ADR 0091: Your stats

- Status: accepted, 17 Dec 2026.
- Decision D150.

## Context

The person wants to see how much they listen, how big the library is, and how much mobile data and space the app uses (#292). Play counts alone give no time and no bytes.

## Decisions

- Time heard is counted by `ListenedTime` (`core:playback/player`) while sound plays. One play adds at most the length of its song. It is written in pieces every 30 seconds, when sound stops and when the song changes. Time in a pause never counts.
- Car time is the part heard while Android Auto shows the phone (`CarWithController.projecting`, the same state as the car loudness setting).
- `listening_days` has one row per local day. Months, averages and streaks are sums and runs over these rows. `song_plays.listened_ms` keeps the time of each song.
- Bytes are counted in `StorageDataSource`, which sits behind the caches, so a cache hit adds nothing. The download manager counts its own bytes as `download`. `DefaultDataCounter` keeps the sums in memory and writes them every 30 seconds and when playback stops. The network (Wi-Fi or mobile data) is read when a read adds bytes. `data_days` has one row per day, kind and network.
- `AppStats` gives one report. Library counts and the tops come from `ReportDao`, which only reads.
- "Clear history" clears `listening_days` with the plays. "Reset data counters" clears `data_days` only.
- The page is a Settings page (`SettingsPage.STATS`) like the others, with its own view model.

## Consequences

- Plays counted before database version 7 have no time. The lifetime song count uses the play counts, so it still includes them.
- The most played of one month is not built: it needs a record of each play with its month. It can be added later with a table of plays per month.
- Nothing leaves the phone. The privacy policy says so.
