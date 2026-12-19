# Play Store listing (draft)

A draft for review. Nothing here is live until it is entered in Play Console. The app on the Play Store is the same free build as the releases on GitHub, signed with my own key.

## Texts

| Field | Limit | Text |
|---|---|---|
| App name | 30 | Tarangini: Music Player |
| Short description | 80 | Play the music on your phone, with Android Auto. No ads, no account. |

Full description (4000 at most):

> Tarangini plays the MP3, AAC, M4A and FLAC files on your phone. It is made for the car first: your whole library is in Android Auto, with search and voice.
>
> - Your songs, albums, artists, genres and folders, with fast search
> - Gapless playback for live albums and mixes
> - A queue you can reorder, shuffle and repeat, with a sleep timer and play speed
> - Favourites, playlists (also as M3U files) and the songs you played last
> - Android Auto: browse your library, pick a playlist, or say "play ... on Tarangini"
> - Songs from your own cloud storage (Amazon S3 or another S3 service), with downloads for offline play
> - Lyrics from the tags of the file, and a home screen widget
> - Picks up where you stopped, also after a restart
> - Hide folders such as voice notes and call recordings
> - A backup file of your favourites, playlists and settings
> - A light and a dark look that follow the phone
>
> No ads. No account. Every feature is free. Your music and your lists stay on your phone. Cloud songs come only from the storage you add yourself.
>
> Tarangini is free software under the GPL-3.0. The source code is at github.com/zeevy/tarangini.

## Console answers

| Topic | Answer |
|---|---|
| Category | Music & Audio |
| Target API level | 37. Play asks for 36 or higher since 31 August 2026 (checked 21 Nov 2026) |
| Foreground service type | `mediaPlayback`. Reason: the app plays audio while the screen is off or another app is open. The video shows: start a song, press Home, the song goes on with the media notification |
| Data safety: data collected | None. The app has no crash report service and no analytics |
| Data safety: everything else | Nothing collected. Audio files are read on the phone and never leave it. With cloud storage added, the app talks only to the storage of the person, with the keys they give; nothing goes to us |
| Ads | No |
| Target audience | 13 and over. Not for children |
| Privacy policy | The text of `docs/PRIVACY.md`, at its public address in this repo, or a web page with the same text |
| Android Auto | Opt in under Advanced settings, Form factors, Android Auto. The review needs the media app to pass the Android Auto quality rules |

## Pictures still to make

| Picture | Size | State |
|---|---|---|
| App icon | 512 x 512 | To export from the launcher icon |
| Feature graphic | 1024 x 500 | Not made |
| Phone screenshots, at least 4 | 1080 x 2400 | Not made: Player, Library, Favourites, a playlist |
| Android Auto screenshots, at least 1 | From the head unit | Not made |
| Short video of the foreground service | Under 30 seconds | Not made |
