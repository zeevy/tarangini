# ADR 0065: Downloads of cloud songs

- Status: accepted, 4 Dec 2026. Builds on ADR 0064 (songs from a storage source).
- Rules: H1, H9, H10, S5.
- Decision D98.

## Context

A cloud song plays over the network. In the car, on a trip or on mobile data a person wants some songs on the phone: one song, or a whole playlist. A downloaded song must play with no network and cost no data again, and the player must find it with no change to the queue.

## Decisions

| Decision | Options looked at | Reason |
|---|---|---|
| Downloads use the download manager and the cache of Media3: `DownloadCache` (a `SimpleCache` in the no backup folder, `NoOpCacheEvictor`) and `DownloadHub` with one `DownloadManager` | Write plain files to the music folder and let MediaStore find them | The cache is keyed by the media address, so the player finds a downloaded song with no change to the queue, the library or the car. Plain files would become a second song in the library |
| The player reads cloud songs through `CacheDataSource` with no write sink. It is made at the first read of a cloud song | Fill the cache while playing | Only a download fills the cache, so the space it takes is what the person chose. A player that plays only phone files never opens the cache |
| Nothing is removed from the cache by itself. The no backup folder is not cleared by the system and not copied to a backup | A size limit with the oldest removed first | A song the person downloaded for a trip must be there on the trip. Settings shows the space used and has "Remove all downloads" |
| `TaranginiDownloadService` (a `DownloadService`, not exported, foreground type `dataSync`) runs the downloads with a progress notification. `PlatformScheduler` starts it again when the network it waits for comes back. New permission: `FOREGROUND_SERVICE_DATA_SYNC` | WorkManager jobs | Media3 already ties the manager, the service, the notification and the scheduler together. A service the system can start again is needed for a long playlist |
| Downloads wait for Wi-Fi by default (`Requirements.NETWORK_UNMETERED`). A switch in Settings, key `downloads_wifi_only`, lets them use any network. `DownloadHub` holds the manager paused until the setting is read, so a download service that starts alone after a restart never begins on mobile data | Any network by default | A playlist can be large, and mobile data costs money in India. The person can turn it off |
| The app does not ask for `POST_NOTIFICATIONS` | Ask for it before the first download | The download runs either way. Without the permission Android hides the progress notification but the service still runs. A request at the first tap would get in the way |
| Only cloud songs can be downloaded (`canDownload`). A song of the phone has no download entry, and with no cloud source and no downloaded song there are no download entries and no Settings group at all. Songs downloaded before their source was removed keep the Settings group, so they can still be removed | Show the entries and grey them out | Rule H10 and a clean phone app: a person with only phone songs sees nothing new |
| The song menu has "Download" and "Remove download". A failed download is asked for again. The playlist menu has "Download playlist" and "Remove downloads" for every cloud song in it, read at the moment of the tap. Search rows have the same entries since ADR 0066 | A download button on every row | The menu keeps the row as it is |
| A downloaded song carries a small mark at the start of the line under its title (tick: on the phone, arrow: waiting or coming in, warning: failed). The mark grows with the font size | A mark at the end of the row | The end of a row already holds the time, the heart and the menu. At the largest font the title would have no room |
| The car gets `EXTRAS_KEY_DOWNLOAD_STATUS` on each downloaded song | No mark in the car | The car can show which songs play with no network. A car that does not know the key ignores it |
| Downloads are not a premium feature: they live in the public code with no gate | Gate them | Rule H10. The premium part is the cloud source; once its songs are in the library, keeping them on the phone is part of playing them |

## Results

- `SongDownloadsTest` covers the states, the percent, the Wi-Fi rule and which songs are downloaded. `BrowseItemsTest` covers the car mark, `SongRowDownloadTest` the row marks and the menu, `DownloadsTest` the Settings group, and `PlaylistViewModelsTest` the playlist entries.
- Offline play, the notification and a restart after the network comes back need a phone: manual tests 153 to 156.
