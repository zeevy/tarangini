# Tarangini: product and feature plan

Tarangini (Sanskrit: "river", word for word "the one that has waves") is an Android media player for local MP3, AAC and FLAC files and for online radio. It works on the phone and in Android Auto. This document says what the app does. [ARCHITECTURE.md](ARCHITECTURE.md) says how the code is laid out, and [CONTRIBUTING.md](../CONTRIBUTING.md#rules-with-ids) holds the rules for the code.

Status: build started, 19 Nov 2026. 18 decisions made (section 8). The work is tracked in GitHub issues under milestones M1 to M10. Section 9 lists the checks still open; each has an issue or is noted there.

## 1. Overview

### Product vision

Tarangini is one simple, fast player for the music on your phone and the radio stations you love, at home and in the car. It plays local files without ads or sign-in, finds stations from India and the world in a few taps, and gives the same library, favourites and queue on the phone screen and in Android Auto. One playback service runs both, so a song or station started on the phone carries on in the car with no break.

### Target users

| User | What they need |
|---|---|
| Daily listeners | A clean library for their own MP3 and AAC files, playlists, resume where they stopped |
| Commuters and drivers | Safe car controls, voice commands, radio that reconnects on weak mobile data |
| Indian regional radio listeners | Easy search by language (Telugu, Tamil, Hindi, Kannada, Malayalam, Marathi, Bengali and more) and by state or city |

### What sets it apart

- Local files and online radio in one app, with one shared queue and one set of favourites.
- Indian regional radio is a first-class part of the app: search and browse by Indian language, not just by country. This comes with the station directory in v1.1.
- Android Auto from day one, not added later.
- No account, no ads, no usage tracking and no crash reports. Every feature is free. Works offline for local files.
- We publish no station list of our own. Users add stations themselves. From v1.1 they can also pick them from the public Radio Browser directory.
- Data saver that is careful with mobile data during long drives.

## 2. Features by module

Priority tags: **[MVP]** first release, **[v1.1]** next release, **[Future]** later. "Phone" and "Auto" show where the feature appears.

### 2.1 Local library

| Feature | Description | Priority | Phone | Auto |
|---|---|---|---|---|
| Storage scan | Read audio from MediaStore. Formats: `.mp3`, `.aac`, `.m4a`, `.flac` (D100) | [MVP] | Yes | Uses phone data |
| Auto rescan | Watch MediaStore for changes with a content observer, rescan on app start | [MVP] | Yes | - |
| Browse by songs, albums, artists | Lists with artwork, track count and duration | [MVP] | Yes | Yes |
| Browse by folders | Folder tree built from the file path | [MVP] | Yes | Yes |
| Browse by genres | From the genre tag | [v1.1] | Yes | Yes |
| Search | Search title, artist and album as you type; with a cloud storage, only the phone, the cloud or the downloads | [MVP] | Yes | Yes (voice and on screen) |
| Sorting | By name, artist, album, date added, duration | [MVP] | Yes | Fixed order |
| Tag fallback | Use the file name when tags are missing | [MVP] | Yes | Yes |
| Embedded lyrics | Show lyrics stored in the file tags | [Future] | Yes | No |

### 2.2 Playback

| Feature | Description | Priority | Phone | Auto |
|---|---|---|---|---|
| Play, pause, seek, next, previous | Standard controls | [MVP] | Yes | Yes |
| Queue | View, reorder, remove, "play next", "add to queue" | [MVP] | Yes | Queue view |
| Shuffle and repeat | Repeat off, one, all | [MVP] | Yes | Yes |
| Gapless playback | No gap between album tracks (ExoPlayer supports this for MP3 with encoder delay headers and for AAC in MP4) | [MVP] | Yes | Yes |
| Resume where you left off | Save queue, track and position; restore on start and on a "resume" from Auto or the system | [MVP] | Yes | Yes |
| Audio focus | Pause on a call, lower volume for navigation prompts, resume after | [MVP] | Yes | Yes |
| Headset and Bluetooth controls | Media buttons, pause when headphones are unplugged ("becoming noisy") | [MVP] | Yes | - |
| Sleep timer | Stop after N minutes or at the end of the track | [v1.1] | Yes | No |
| Playback speed | 0.5x to 2x, mainly for long recordings | [v1.1] | Yes | No |

### 2.3 Online radio

| Feature | Description | Priority | Phone | Auto |
|---|---|---|---|---|
| Station directory | Radio Browser API (community run, free) | [v1.1] | Yes | Yes |
| Search by country, language, genre (tag) | Filters on top of the directory | [v1.1] | Yes | Browse lists and voice |
| Indian regional stations | A ready "India" section: Radio Browser filtered to India and grouped by language and state. We curate nothing ourselves | [v1.1] | Yes | Yes |
| Station icons | No station logos. Each station shows a letter tile in a colour made from its name. A logo appears only if that station gives permission | [MVP] | Yes | Yes |
| Favourite stations | Save, reorder | [MVP] | Yes | Yes |
| Add your own station | Enter a name and a stream URL: HTTP or HTTPS, Icecast, Shoutcast, HLS (`.m3u8`), playlist files (`.pls`, `.m3u`) | [MVP] | Yes | Plays saved ones |
| Import stations | Load many stations at once from an `.m3u`, `.pls` or OPML file | [v1.1] | Yes | - |
| Now playing metadata | Show song title from ICY metadata when the station sends it | [MVP] | Yes | Yes |
| Buffering and reconnect | Clear "buffering" state, retry with backoff on network loss, switch to another stream URL of the same station if one fails | [MVP] | Yes | Yes |
| Station health | Hide stations that Radio Browser marks as broken (`lastcheckok = 0`) | [v1.1] | Yes | Yes |
| Recently played stations | Last 20 stations | [MVP] | Yes | Yes |
| Record a stream | Save a stream to a file | [Future] | Yes | No |

#### Radio Browser: what its pages allow and ask for

Radio Browser is not part of the MVP (decision D24). In the MVP, radio plays only the stations a user adds by name and URL. This table is kept for v1.1.

Checked on 19 Nov 2026 (check C1) at the [API home](https://api.radio-browser.info/), the [API documentation](https://docs.radio-browser.info/) and the [server source](https://gitlab.com/radiobrowser/radiobrowser-api-rust). We ship no station list of our own (decision D3).

| Topic | What the pages say | What we do |
|---|---|---|
| Use in a paid app | "You may use it in free and non free software." No fee, key or sign up is named | Allowed for an app with a paid tier. Radio search stays in the free core in any case |
| Credit | None is asked for | We give it anyway: "Station directory by Radio Browser (radio-browser.info)" on the About screen in Settings and under the radio search results |
| Licence of the station data | Not stated on the pages read. The home page says "You may install it on your own server and mirror all its data" | We show search results and store only the stations a user saves or plays. We do not copy, bundle or host the list. The missing licence text is part of check C2: ask the Radio Browser project before the paid tier |
| Licence of the server software | GNU AGPL v3 | We only call the API. No code from the server is ever copied into the app |
| Terms of use, privacy statement | None found | Our privacy text names Radio Browser as the one outside service of the core app, and says what is sent to it |
| Promise of service | "Can be used freely but without guarantee to work". One person keeps it online; "downtimes are possible" | Saved stations, favourites and typed in stations work with no directory. A directory error shows a clear message and a retry |
| Picking a server | Look up `all.api.radio-browser.info` in DNS (or the SRV record `_api._tcp.radio-browser.info`), put the list in random order, use the first, go to the next when a request fails. "Never use a direct link to a single" server. `/json/servers` only for a client that cannot do DNS look ups | As asked. No server name is fixed in the code |
| HTTPS | "HTTP and preferably HTTPS" | HTTPS only |
| `User-Agent` | "Send a speaking http agent string", such as `appname/appversion` | `Tarangini/<version>` on every call |
| Click report | Call `/json/url/{stationuuid}` "everytime when a user starts playing a stream". One count per IP address and station in a day | Called when a station from the directory starts to play, never for a typed in station. This tells Radio Browser the phone's IP address and the station; the privacy text says so |
| Rate limits, caching | None stated. The whole list can be asked for (`/json/stations`) | Searches are sent after a short pause in typing, with a limit and an offset. Country, language and tag lists are kept for a day. We never ask for the whole list |
| Votes and new stations | A vote counts once in 10 minutes per IP address and station. `/json/add` adds a station | Not in the app for now |
| Broken stations | `lastcheckok` gives "the current online/offline state" | `hidebroken=true` on every search |
| Station logos (`favicon`) | "URL to an icon or picture that represents the stream". Nothing on who owns the picture | Not shown. Letter tiles only (decision D3) |

The calls the app needs: `/json/stations/search` (`name`, `countrycode`, `language`, `tag`, `order`, `reverse`, `limit`, `offset`, `hidebroken`), `/json/stations/byuuid`, `/json/countries`, `/json/languages`, `/json/tags` and `/json/url/{stationuuid}`. Of a station we keep `stationuuid`, `name`, `url_resolved` (and `url`), `homepage`, `countrycode`, `language`, `tags`, `codec`, `bitrate` and `hls`.

### 2.4 Android Auto

| Feature | Description | Priority | Phone | Auto |
|---|---|---|---|---|
| Browsable media tree | Root tabs: Library, Favourites, Recent. Radio is a tab when radio comes back (D48) | [MVP] | - | Yes |
| Artwork | Album art in lists and now playing. Stations show a letter tile, not a logo | [MVP] | - | Yes |
| Voice play | "Hey Google, play Vividh Bharati on Tarangini", "play songs by Ilaiyaraaja on Tarangini" | [MVP] | Yes | Yes |
| In-car search | Search results through the media library search callback | [MVP] | - | Yes |
| Driver safe limits | Short lists, no long text, no settings or forms in the car | [MVP] | - | Yes |
| Custom actions | Favourite toggle, shuffle, repeat buttons on the now playing screen | [v1.1] | - | Yes |
| Content style hints | Grid for albums and stations, list for songs | [v1.1] | - | Yes |
| Android Automotive OS (built into the car) | A separate build target, not the same as Android Auto. Out of the MVP (decision D2) | [Future] | - | Car |

### 2.5 Phone UI

| Feature | Description | Priority | Phone | Auto |
|---|---|---|---|---|
| Jetpack Compose and Material 3 | All screens in Compose | [MVP] | Yes | - |
| App theme | Auto, Light and Night, in one indigo Material 3 scheme, in the fonts of the phone. Auto follows the dark mode of the phone (decisions D107 and D129) | [MVP] | Yes | - |
| Wallpaper colours | A Dynamic colour switch in Settings, off at first. When on, the colours come from the wallpaper (decisions D107 and D129) | [MVP] | Yes | - |
| Mini player | Bar above the bottom navigation on every screen | [MVP] | Yes | - |
| Accessibility | Every control has a label for a screen reader and a touch target of 48 dp. Text keeps WCAG AA contrast. Screens work at the largest font on a 320 dp wide phone and in landscape (decision D61) | [MVP] | Yes | - |
| Full screen now playing | Large art, seek bar, queue, sleep timer, speed | [MVP] | Yes | - |
| Home screen widget | Art, title, play and pause, next. Built with Jetpack Glance | [v1.1] | Yes | - |
| Tablet and foldable layout | Two pane layout for large screens | [Future] | Yes | - |

### 2.6 System integration

| Feature | Description | Priority | Phone | Auto |
|---|---|---|---|---|
| Media notification | Media3 builds it from the session | [MVP] | Yes | - |
| Lock screen controls | From the media session | [MVP] | Yes | - |
| Media session | One `MediaLibrarySession` for the phone, Auto, Assistant, Bluetooth and the system media controls | [MVP] | Yes | Yes |
| Playback resumption | Show Tarangini in the system media controls after reboot (Android 13+). Built (D65) | [v1.1] | Yes | - |

### 2.7 Audio

| Feature | Description | Priority | Phone | Auto |
|---|---|---|---|---|
| Equalizer and presets | 5 band equalizer built as our own ExoPlayer audio processor, the same on every phone. Presets: Flat, Bass, Vocal, Classical, Carnatic, Bollywood | [v1.1] | Yes | Applies |
| Bass boost | Part of the same audio processor | [v1.1] | Yes | Applies |
| Volume normalization | Use ReplayGain tags when present: off, the same loudness for every song, or for every album (decision D79) | [Future] | Yes | Applies |
| Crossfade | Fade between tracks | [Future] | Yes | Applies |
| Loudness in the car | Normal, Louder or Loudest, with a limiter, only while the car is connected (decision D146) | [v1.1] | Set here | Applies |

> [!WARNING]
> The equalizer is our own ExoPlayer audio processor (decision D12). Its trial build is a go (decision D76); the numbers on real phones are still to be measured. Media3 has no built-in crossfade or ReplayGain; ReplayGain is applied in our own processor (decision D79). Crossfade needs two players or a custom audio processor and may break gapless playback.

### 2.8 Personalization

| Feature | Description | Priority | Phone | Auto |
|---|---|---|---|---|
| Favourites | Songs and stations | [MVP] | Yes | Yes |
| Recently played | Songs and stations | [MVP] | Yes | Yes |
| Playlists | Create, rename, reorder, delete | [MVP] | Yes | Yes (play only) |
| Most played | Based on play counts | [v1.1] | Yes | Yes |
| Never played | A Library list of every song with no play yet, A to Z, shown 100 rows at a time (D115) | [v1.1] | Yes | - |
| Import and export playlists | `.m3u` files | [v1.1] | Yes | - |
| Backup and restore | Favourites, playlists and settings to a file | [Future] | Yes | - |

### 2.9 Settings

| Feature | Description | Priority | Phone | Auto |
|---|---|---|---|---|
| Hide folders | Skip WhatsApp voice notes, call recordings and similar | [MVP] | Yes | - |
| Minimum track length | Hide files shorter than N seconds | [MVP] | Yes | - |
| Stream quality | Prefer low, normal or high bitrate stream when a station has more than one | [v1.1] | Yes | - |
| Data saver on mobile data | Pick the lowest bitrate, smaller buffer, no artwork download on mobile data | [v1.1] | Yes | Applies |
| Cache size | Limit for the artwork cache | [v1.1] | Yes | - |

### 2.10 Later features [Future]

The features below may come after v1.1. They will be free like the rest of the app (decision D153). Play from your own cloud storage is built for S3.

| Feature | Description |
|---|---|
| Stream recording | Record radio to a file. Needs our own check of the copyright rules first (C2) |
| Advanced equalizer | 10 band EQ, custom presets |
| Cloud backup and sync | Favourites, playlists and settings saved as a file in the user's own connected storage (WebDAV, S3, OneDrive). No server of ours. Last change wins, with a simple merge for playlists |
| Extra themes | Extra colour themes and now playing styles |
| Pause and rewind live radio | Keep the last 30 minutes of a station on the phone, to pause for a call or replay a song. No server. Needs a spike: ExoPlayer has no ready buffer for Icecast streams |
| Radio alarm and schedule | Wake up to a station or start one at a set time. Falls back to a local sound with no internet. Needs an exact alarm permission |
| Sound profile per device | Remember equalizer and volume for each output (car Bluetooth, headphones, speaker) and switch when it connects. Built on our own equalizer |
| Smart playlists | Playlists that fill by rules: most played, not played in 30 days, added this month, by genre or folder |
| Cast to speakers and TV | Chromecast and Google Cast through `media3-cast` needs Google Play services, a closed library. Left out unless an open way is found (rule H2) |
| Play from your own cloud storage | Connect your own storage and play songs from it like local files: Nextcloud and other WebDAV servers, S3 and S3 compatible stores (MinIO, Backblaze B2, Wasabi), OneDrive. Google Drive is left out at first (decision D17). The phone talks directly to the storage. We run no server and never see the files |

How cloud storage playback is planned:

| Topic | Plan |
|---|---|
| Design | One `StorageSource` interface in the data layer (list a folder, open a file as a stream with range requests). Local MediaStore and each cloud type sit behind it, so the library, queue and Android Auto do not care where a song lives |
| Playback | ExoPlayer streams over HTTPS with the provider's auth header. A size limited disk cache avoids downloading a song twice. "Keep offline" for chosen folders can come later |
| Library | Browse by folders first. Tags (title, artist, album) are read in the background with small range requests and stored in Room |
| Sign-in | WebDAV: URL, user and app password. S3: endpoint, bucket, access key and secret key. OneDrive: Microsoft sign-in with a read only scope |
| Security | HTTPS only. Tokens and keys are encrypted with the Android Keystore, never logged, never backed up. Read only scopes. Advise a read only S3 key |
| Order | 1. WebDAV and S3 (no outside review needed). 2. OneDrive. Google Drive is not in the first version |
| Data use | Follows the data saver setting. Warn before streaming large files on mobile data |

Google Drive, not sure, check before adding it later: full read access to Google Drive uses a restricted scope, and Google asks for app verification plus a yearly paid security assessment for it. The narrower `drive.file` scope only reaches files the user picks one by one. This is why Google Drive is left out at first.

Looked at and left out for now: song history from radio, synced lyrics, tag editor.

There is no subscription, no Play Billing and no Crashlytics (decision D153). The release build is shrunk with R8.

## 3. Technical architecture (high level)

### 3.1 Stack

| Area | Choice |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose, Material 3, Navigation Compose, Glance for the widget |
| Pattern | MVVM with clean architecture layers: UI, domain (use cases), data (repositories) |
| Playback | AndroidX Media3: ExoPlayer, `MediaLibraryService`, `MediaLibrarySession`. Extra modules: `media3-exoplayer-hls` |
| Local scan | MediaStore (`MediaStore.Audio`) |
| Database | Room for library index, favourites, playlists, play history, saved stations |
| Network | Retrofit with OkHttp and kotlinx.serialization for Radio Browser |
| Crash reports | None. The `CrashReporter` hook does nothing (decision D153) |
| App languages | English only. Every text stays in string resources, so a translation can be added later without code changes |
| Images | Coil for artwork in Compose; bitmaps for Auto through the session artwork |
| DI | Hilt |
| Settings | Jetpack DataStore (Preferences) |
| Background work | WorkManager for rescans and station list refresh |

Versions: use the latest stable versions of Kotlin, the Compose BOM, Media3 and AGP when the build starts. They are not pinned here.

### 3.2 Main idea

One `MediaLibraryService` holds one ExoPlayer and one `MediaLibrarySession`. Every client talks to that session: the phone UI (through a `MediaController`), Android Auto, Google Assistant, Bluetooth, the notification and the lock screen. The service builds the browse tree from the same repositories the phone UI uses, so both always show the same data.

### 3.3 Component diagram

```mermaid
flowchart TD
    UI["Phone UI (Compose)"] --> VM["ViewModels"]
    VM --> MC["MediaController"]
    AUTO["Android Auto"] --> SESSION
    SYS["Notification, lock screen, Bluetooth, Assistant"] --> SESSION
    MC --> SESSION["MediaLibrarySession"]
    SESSION --> PLAYER["ExoPlayer"]
    SESSION --> TREE["Browse tree and search"]
    TREE --> REPO["Repositories"]
    VM --> REPO
    REPO --> ROOM[("Room")]
    REPO --> MS["MediaStore"]
    REPO --> RB["Radio Browser API"]
```

### 3.4 Modules

The full module table, the dependency rules and the folder structure are in [ARCHITECTURE.md](ARCHITECTURE.md) (decision D18). In short:

| Module | Holds |
|---|---|
| `app` | Activity, navigation, Hilt setup, the bindings of the hooks |
| `feature:library`, `feature:radio`, `feature:player`, `feature:search`, `feature:settings` | Screens and ViewModels. Depend only on `core:domain` and `core:ui` |
| `core:domain` | Models, use cases and interfaces, in plain Kotlin |
| `core:data` | Room, MediaStore reader, Radio Browser client, DataStore |
| `source:s3` | Songs from an S3 bucket of the person, through the `StorageSource` hook |
| `core:playback` | `MediaLibraryService`, session callback, browse tree, audio focus |
| `core:ui` | Theme and shared composables |
| `core:testing` | Fakes and test helpers |

## 4. Android Auto requirements and constraints

Checked against Google's pages on 19 Nov 2026 (check C3). Each row names its source page; the links are below the table. "Not stated" means the page gives no number, so the row is our own choice.

| Topic | What Google says | What we do | Source |
|---|---|---|---|
| Root tabs | The car gives the limit in the root hints. "In most cases, expect this number to be four". More tabs may be dropped. With no hint, assume at most four | Tabs: Library, then Favourites and Recent when they are built, and Radio when radio comes back (D48). Read the limit from the root hints and drop from the end if it is lower | [Hierarchy] |
| Tab icons and labels | Monochrome icons, white preferred. Short labels | White vector icons, one word labels | [Hierarchy] |
| Tree depth | Not stated | Our choice: about 3 levels below the root | [Hierarchy] |
| List size | "Strict limits on how many media items can be displayed at each level". No number is given, and it differs by car | A list by name with more than 100 rows is split by first letter, and no node gives more than 500 rows (D50) | [Hierarchy] |
| Paging | Android Auto does not support paging. Do not rely on `page` and `pageSize` | Each node returns its whole, short list | [Hierarchy] |
| Browsable and playable | An item can be browsable, playable, or both. An item that is both works like a playlist | Our choice: each item is one or the other. Simpler to test | [Media] |
| Artwork | A local URI only: `content://` or `android.resource://`, pointing to a bitmap or a vector drawable. No bitmaps in the item itself (1 MB binder limit). No size is stated | A content provider serves album art and letter tiles. Our choice of size: 320 px, checked in the Desktop Head Unit | [Artwork] |
| Text length | No number. The car cuts long text. Text must not scroll by itself (ST-1) | Title and one subtitle, short | [Quality] |
| List or grid | Content style hints for browsable and playable items, and group titles. Items of one group must be next to each other | Grid for albums and stations, list for songs | [Styles] |
| Voice | "All apps must support voice searches". An empty query means "play some music" and must start playback. Do not block while searching. Gemini and Google Assistant commands must work (VC-1) | Search in the session callback and the `MEDIA_PLAY_FROM_SEARCH` filter. An empty query resumes the last queue | [Voice], [Search] |
| Start of playback | The app must not start playing by itself when the car connects (MA-1). It keeps the last state so the user can carry on | No auto play on connect. The saved queue and place are restored, paused | [Playback], [Quality] |
| Response times | A button answers within 2 seconds (DR-1). The app starts within 10 seconds (DR-2) and loads content within 10 seconds (DR-3) | Browse reads only the database. A slow stream shows a buffering state at once | [Quality] |
| Errors | Set the error state with a code and a message in the user's language. If the user must use the phone, the message says so. A message to look at the phone only when it is safe (VI-1) | "No internet", "Allow access to audio files on your phone, when it is safe" and the like, through the session | [Errors], [Quality] |
| Driver safety | No moving pictures or video (SA-1), no text ads (AD-1), no pictures other than art and icons (IU-1), only useful notifications (IN-1, NA-1) | No video, no ads, no sign-in or settings in the car | [Quality] |
| Colours and icons | Contrast, white icon sets and colour rules (VD-1 to VD-3) | White icons, the car's own colours | [Quality] |
| Manifest | An exported service with the `android.media.browse.MediaBrowserService` action. Media3 `MediaLibraryService` is supported. A one colour attribution icon through the `androidx.car.app.TintableAttributionIcon` meta-data | One `MediaLibraryService` with both intent filters. No attribution icon yet: Android Auto shows the app icon (checked 10 Dec 2026) | [Manifest] |
| Car app descriptor | Not on the pages read on this date | `res/xml/automotive_app_desc.xml` with `<uses name="media"/>`, linked by the `com.google.android.gms.car.application` meta-data. Confirmed when the app shows in the Desktop Head Unit | - |
| Custom actions | No fixed number. Extra playback actions go to an overflow menu. For actions on browse items the car gives the limit in the root hints; 0 means not supported | Favourite, shuffle and repeat on the now playing screen. Browse actions only when the car allows them | [Actions] |
| Play Store review | An extra review against the car app quality rules. For a media app: PC-1, EP-1, EP-2, SA-1, AD-1, IU-1, VI-1, ST-1, VC-1, DR-1 to DR-3, VD-1 to VD-3, GB-1, MA-1, NA-1, IN-1 | The quality pass records a result for each of these in `docs/AUTO-QUALITY.md` (first run 10 Dec 2026, #44) | [Quality] |
| Testing | Desktop Head Unit 2.x from the SDK Manager. Turn on Android Auto developer mode on the phone. Over USB: `desktop-head-unit --usb`. Over ADB: start "head unit server" on the phone, `adb forward tcp:5277 tcp:5277`, then `desktop-head-unit` | The same, plus the "Media Controller Test" app, plus a real car before release | [Testing] |

[Media]: https://developer.android.com/training/cars/media
[Hierarchy]: https://developer.android.com/training/cars/media/create-media-browser/content-hierarchy
[Styles]: https://developer.android.com/training/cars/media/create-media-browser/content-styles
[Artwork]: https://developer.android.com/training/cars/media/create-media-browser/media-artwork
[Search]: https://developer.android.com/training/cars/media/create-media-browser/browsable-search
[Actions]: https://developer.android.com/training/cars/media/create-media-browser/custom-browse-actions
[Voice]: https://developer.android.com/training/cars/media/voice-actions
[Errors]: https://developer.android.com/training/cars/media/errors
[Manifest]: https://developer.android.com/training/cars/media/configure-manifest
[Playback]: https://developer.android.com/training/cars/media/enable-playback
[Quality]: https://developer.android.com/docs/quality-guidelines/car-app-quality
[Testing]: https://developer.android.com/training/cars/testing/dhu

> [!NOTE]
> The rules that apply only to Android Automotive OS (the car's own system) are left out; that build is not part of the MVP. Check this table again before the Play release, because Google changes these pages.

## 5. Permissions and policies

### 5.1 Permissions

| Permission | Why | Notes |
|---|---|---|
| `READ_MEDIA_AUDIO` | Read audio files on Android 13+ | Runtime permission |
| `READ_EXTERNAL_STORAGE` | Read audio files on Android 12 and 12L (API 31, 32) | Set `android:maxSdkVersion="32"` |
| `FOREGROUND_SERVICE` | Keep playing in the background | Normal permission |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Needed on Android 14+ | Service declares `android:foregroundServiceType="mediaPlayback"` |
| `FOREGROUND_SERVICE_DATA_SYNC` | The download service runs in front while songs from a cloud storage download (D98) | Service declares `android:foregroundServiceType="dataSync"` and is not exported |
| `POST_NOTIFICATIONS` | Android 13+ | Media session notifications are exempt, so we only need it if we add other notifications |
| `INTERNET` | Radio and the station directory | Normal permission |
| `ACCESS_NETWORK_STATE` | Know Wi-Fi vs mobile data for data saver, and when to reconnect | Normal permission |
| `WAKE_LOCK` | Keep the CPU awake during playback | ExoPlayer wake mode: `WAKE_MODE_LOCAL` for a file, `WAKE_MODE_NETWORK` for a stream |
| `RECEIVE_BOOT_COMPLETED` | WorkManager puts the rescan job back after the phone restarts, and the download scheduler keeps a download that waits for Wi-Fi | Normal permission. Comes from the manifest of WorkManager and is also named by `core:playback` (D98) |
| `SCHEDULE_EXACT_ALARM` or `USE_EXACT_ALARM` | Radio alarm (Future) | Not sure which one Play allows for a player with an alarm. `USE_EXACT_ALARM` is only for alarm clock and calendar apps. Check the policy before building |

We do not need `MANAGE_EXTERNAL_STORAGE`. Play rejects it for media players.

### 5.2 Play Store policy notes

- **Target API level.** Checked on 21 Nov 2026 (check C6): since 31 August 2026 a new app or an update must target Android 16 (API 36) or higher, and API 37 is asked from August 2027. The app targets 37. Source: https://support.google.com/googleplay/android-developer/answer/11926878
- **Foreground service declaration.** For target SDK 34+, declare the `mediaPlayback` service type in Play Console with a short video of how it is used. The text of the declaration is in `docs/play/LISTING.md`.
- **Data safety form.** No data collected: no crash logs, no usage analytics and no personal data.
- **Content and copyright.** We play streams that stations make public. We do not host or record content in the free app. Station names and logos belong to the stations. We show no logo without permission and publish no station list of our own. Recording needs our own check of the copyright rules before it ships (C2).
- **Families policy.** Do not target children, so we avoid the stricter rules.
- **Android Auto review.** Extra review, see section 4.

## 6. Source code and releases

The repo is public and the app is free software under the GPL-3.0-only (decision D153, [ADR 0094](adr/0094-open-source-under-gpl3.md)). Everything is in one repo and one build.

| Topic | Plan |
|---|---|
| One build | The app is made from this repo alone, with no closed source library and no `google-services.json`. Every feature is in it and free |
| Modules | A storage source is its own module under `source/` (today `source:s3`). It plugs in through the hooks in [HOOKS.md](HOOKS.md), and only `app` depends on it |
| Licence | GPL-3.0-only for all code. `LICENSE` holds the text, and every source file starts with a short header that `checkLicenceHeaders` checks |
| Third party code | Libraries whose licence can be combined with the GPL-3.0: Apache-2.0, MIT, BSD and MPL-2.0 are allowed by the licence check. No AGPL, GPL-2.0 only or closed library |
| Contributions | Welcome, under the GPL-3.0-only. There is no contributor agreement |
| Name and logo | Not covered by the GPL. A fork uses its own name and icon ([TRADEMARKS.md](../TRADEMARKS.md)) |
| Licence notices | An "Open source licences" screen in Settings lists every library and its licence text |
| Secrets | None in the repo and none in GitHub. Releases are unsigned |
| CI | On GitHub hosted Linux runners: build, unit tests, lint and an end to end test on an emulator for every pull request, also from a fork, with a read only token |
| Releases | A tag `v<version>` builds the unsigned release APK and attaches it with its checksum to a GitHub release |
| Station list | None of our own. Stations come from the user or from Radio Browser |

## 7. Milestone roadmap

| Milestone | Goal | Main items |
|---|---|---|
| MVP | A stable player for local files and radio that passes the Android Auto review | Library scan and browse, core playback, queue, resume, radio stations the user adds by name and URL, favourites, ICY metadata, reconnect, Auto browse tree, voice play, search, notification, Material 3 UI with mini player |
| v1.1 | Daily use comfort and data care | The radio directory (Radio Browser) with the India section, genres, sleep timer, speed, equalizer and bass boost, widget, most played, playlist import and export, station import, stream quality, data saver, cache size, Auto custom actions, playback resumption |
| Future | Grow reach | Android Automotive OS build, tablet layout, crossfade, normalization, lyrics, stream recording, backup and sync |

## 8. Decisions made

| # | Decision | Date | Effect |
|---|---|---|---|
| D1 | minSdk 31 (Android 12) | 19 Nov 2026 | Less old code. `READ_EXTERNAL_STORAGE` is still needed for API 31 and 32 only |
| D2 | Android Auto only for MVP | 19 Nov 2026 | One APK for phone and car. Android Automotive OS stays in Future |
| D3 | Users add stations (name and URL) or pick them from Radio Browser. We ship no station list of our own. Replaces the earlier "our own checked India list" choice | 19 Nov 2026 | Lower legal risk. The India section is only a Radio Browser filter |
| D4 | Free core app with no ads | 19 Nov 2026 | No Play Billing in MVP or v1.1 |
| D5 | (Replaced by D153.) Open core: public core, premium module private. The licence of the core was MPL-2.0 at first and GPL-3.0 under D31. Replaced by D108: one private repo, same two builds | 19 Nov 2026 | Two builds (`core`, `play`). No GPL or AGPL libraries |
| D6 | Publish on the Play Store only for now | 19 Nov 2026 | The `play` build may use Google libraries. The `core` build could go to GitHub Releases or F-Droid later |
| D7 | (Replaced by D153.) Premium subscription after v1.1 with ten features: stream recording, advanced equalizer, cloud backup and sync, extra themes, pause and rewind live radio, radio alarm and schedule, sound profile per device, smart playlists, cast, play from your own cloud storage | 19 Nov 2026 | Play Billing in the one build. Sync needs a backend. Core features never move behind the paywall |
| D8 | Copy the local library into Room and keep it in sync with MediaStore | 19 Nov 2026 | Fast search and Auto lists. Cloud songs fit the same tables |
| D9 | Retrofit with OkHttp | 19 Nov 2026 | One HTTP client shared with Media3 streams |
| D10 | (Replaced by D153.) Crash reports only, with Firebase Crashlytics | 19 Nov 2026 | No usage analytics. Data safety form declares crash logs |
| D11 | English first, strings ready for translation | 19 Nov 2026 | Other languages from v1.1. Replaced by D81: English only |
| D12 | Equalizer as our own ExoPlayer audio processor | 19 Nov 2026 | Same sound on every phone. Needs a trial build first |
| D13 | No station logos unless the station gives permission | 19 Nov 2026 | Letter tiles for stations in lists, now playing and Android Auto |
| D14 | (Replaced by D153.) Subscription with monthly and yearly plans | 19 Nov 2026 | Prices set closer to launch |
| D15 | Backup and sync stored in the user's own cloud storage | 19 Nov 2026 | No server of ours and no user data held by us |
| D16 | (Replaced by D153.) Subscription checked on the phone through Play Billing | 19 Nov 2026 | No server. Purchase signature verified, R8 obfuscation |
| D17 | Google Drive left out of cloud storage at first | 19 Nov 2026 | Launch with WebDAV, S3 and OneDrive. Revisit after reading Google's rules |
| D18 | Module structure: `app`, `feature:*` and `core:*` modules, with features depending only on `core:domain` and `core:ui`. Options and reasons are in section 10 of [ARCHITECTURE.md](ARCHITECTURE.md) | 19 Nov 2026 | The compiler enforces the layers. `CONTRIBUTING.md` holds the rules with ids |
| D19 | Navigation Compose with typed routes. Four tabs as in the approved design (Home, Library, Radio, Favourites). Back from the first screen of a tab leaves the app. See [ADR 0001](adr/0001-navigation-and-tabs.md) | 19 Nov 2026 | Each feature offers its routes in its `navigation/` package. Settings opens from the Home top bar |
| D20 | Screenshot tests with Robolectric and Roborazzi, run by `./gradlew test`. See [ADR 0002](adr/0002-screenshot-tests.md) | 19 Nov 2026 | Saved pictures are committed in `src/test/screenshots/` |
| D21 | Database version 1: Room 3 on the phone's own SQLite, a song whose file is gone is marked and not removed, play counts and not a play log. See [DATABASE.md](DATABASE.md) and [ADR 0003](adr/0003-database.md) | 19 Nov 2026 | A rescan or a memory card that is taken out never costs favourites, playlists or play counts |
| D22 | Android Auto limits checked at the source (check C3). No paging in the car, artwork only as local URIs, no auto play on connect, tab limit read from the root hints. Tree depth and "browsable or playable, never both" stay as our own choices | 19 Nov 2026 | Section 4 has the limits and their source pages; the Auto issues were updated |
| D23 | Radio Browser checked at the source (check C1): it may be used in paid software and asks for no credit. We credit it anyway, send click reports only for directory stations, use HTTPS only and never ask for the whole list. | 19 Nov 2026 | Section 2.3 has the rules; the privacy text must name Radio Browser and the click report |
| D24 | Radio Browser stays out of the MVP. Radio in the MVP plays only stations the user adds by name and URL. The station directory, its search and the India section move to v1.1 | 19 Nov 2026 | Issues #25 and #26 moved to v1.1. In the MVP the core app makes one kind of outside call: the stream the user picked |
| D25 | The playback service: Media3 1.11.1, one player and one session. This app may do everything; callers the system trusts for media control may connect with the transport controls only; every other app is refused. A caller can play only MediaStore audio items. See [ADR 0004](adr/0004-playback-service-and-session-access.md) | 19 Nov 2026 | Android Auto and Assistant are let in by signing certificate with the Auto setup |
| D26 | Screens reach the player only through `PlaybackController` in the domain. One connection for the whole app, open while a screen is open. See [ADR 0005](adr/0005-playback-connection.md) | 19 Nov 2026 | Commands for shuffle and repeat come with the screen that needs them |
| D27 | Audio focus, the pause when headphones are unplugged and the media buttons are left to ExoPlayer and the Media3 session; no audio focus code of ours. See ADR 0004 | 19 Nov 2026 | The checks a person must do on a real phone are in [MANUAL-TESTS.md](MANUAL-TESTS.md) |
| D28 | The queue lives only in the player. Screens change it through `PlaybackQueue` in the domain; there are no use cases that only pass a call on. A long list starts with 20 items and gets the rest in parts of 5,000 once sound is out. See [ADR 0006](adr/0006-queue.md) | 19 Nov 2026 | Open: a very long queue makes the system (Bluetooth) work on every item; see the ADR |
| D29 | Gapless playback is proven with test albums. The audio renderer corrects the start and end silence of MP3 files for the MP3 decoder of Android, because Media3 and that decoder both cut the decoder delay. See [ADR 0007](adr/0007-gapless-playback.md) | 19 Nov 2026 | Files with no delay header keep a gap of about 40 ms: a known limit |
| D30 | Only the Library tab asks for the audio permission, after a reason screen. Four states; "denied for good" is worked out from the answers of Android, with no saved flag. See [ADR 0008](adr/0008-audio-permission.md) | 19 Nov 2026 | Open: a run on the API 31 and 33 emulator images |
| D31 | (Replaced by D108.) The public core is under GPL-3.0 (version 3 only) with a contributor agreement. I keep the right to relicense and ships the Play build with the closed premium module (dual licensing). Replaces MPL-2.0 from D5 | 19 Nov 2026 | `LICENSE`, the header of every source file and the header check changed. No outside contribution is merged without the agreement. GPL and AGPL libraries of others stay forbidden. See `docs/adr/0009-licence-gpl3.md` |
| D32 | A scan writes only the difference between MediaStore and the library, 500 songs in a transaction. A song whose file is gone is kept for 30 days. A file that comes back under a new id is matched by folder, name and size. A song the settings hide is never removed. See [ADR 0010](adr/0010-library-scan.md) | 20 Nov 2026 | A scan with no change writes nothing, and favourites and playlists survive a memory card that is taken out |
| D33 | The playback service saves the queue and the place in it to Room, and brings them back paused when it starts. A play request with an empty player gets the saved queue. An item whose file is gone is skipped. See [ADR 0011](adr/0011-resume.md) | 20 Nov 2026 | The app opens with the last queue, item and position, and a headset button starts it when the app is not running |
| D34 | The library rescans by itself: at every start of the app, 2 seconds after the audio files changed while the app runs, and through one WorkManager job that the system starts only after a change while the app is closed. See [ADR 0012](adr/0012-auto-rescan.md) | 20 Nov 2026 | New and deleted songs show with no action of the user. No job runs on a timer |
| D35 | The library is read through one `LibraryRepository`: long lists in pages of at most 500 rows, one signal when the library changed. The saved order of the songs list is in `SettingsRepository`. The phone screens and the playback service use the same interface. See [ADR 0013](adr/0013-library-repository.md) | 20 Nov 2026 | No list loads a whole table. The car and the phone always show the same data |
| D36 | Search goes through one `SearchRepository` for the phone, the car and voice. It gives songs, albums and artists in three groups, a name that starts with the text first. See [ADR 0014](adr/0014-library-search.md) | 20 Nov 2026 | Every place that searches finds the same things |
| D37 | Cover pictures come from the phone at the address of the song plus `/albumart`, loaded with Coil through `AlbumArt`; the same address goes to the player for the notification. See [ADR 0015](adr/0015-album-art.md) | 20 Nov 2026 | No picture is stored by the app, and every place shows the same one |
| D38 | The Library tab is one screen with four lists (songs, albums, artists, folders) and opens an album, an artist or a folder as its own screen inside the tab. Lists are read 100 rows at a time. Only the songs list has a choice of order. See [ADR 0016](adr/0016-library-screens.md) | 20 Nov 2026 | A list of 10,000 songs opens at once and scrolls well, and the tab stays marked on every screen that belongs to it |
| D39 | The search opens from a button in the top bar of the Library tab, as its own screen. It searches 200 ms after the last key, and a tap on a song plays it with the found songs as the queue. See [ADR 0017](adr/0017-search-screen.md) | 20 Nov 2026 | Results are there within 300 ms of the last key, and no search runs for a text that is typed over |
| D40 | The mini player sits above the bottom bar on every screen but now playing, and is hidden while nothing is loaded. Its button shows "pause" from the tap on play. See [ADR 0018](adr/0018-mini-player.md) | 20 Nov 2026 | No list row is covered, and a tap during loading pauses |
| D41 | Now playing is a full screen with a seek bar that seeks when the finger lifts. The queue is its own screen, with drag to another place, swipe to remove and the same as actions for a screen reader. An item with no length is shown as live. See [ADR 0019](adr/0019-now-playing-and-queue.md) | 20 Nov 2026 | No jump back of the seek bar, and the queue can be changed without a gesture |
| D42 | Radio streams play through the one player: Icecast, Shoutcast, HLS and playlist files (`.pls`, `.m3u`) with limits on size, redirects and depth. Only `http` and `https` are followed. Plain `http` is allowed because many stations have nothing else. See [ADR 0020](adr/0020-radio-streams.md) | 20 Nov 2026 | A playlist file from an unknown server can never make the app loop or open a file of the phone |
| D43 | The song title a station sends is cleaned and written into the item that plays, so every screen, the notification and the car show it. With no title the name of the station shows. See [ADR 0021](adr/0021-station-song-titles.md) | 20 Nov 2026 | A text from an unknown server is never shown as it comes, and is at most 200 characters |
| D44 | A stream that drops is tried again for 2 minutes, with waits of at most 5 seconds, then the next address of the station is tried, then the error shows with a retry button. Nothing watches the network. See [ADR 0022](adr/0022-stream-reconnect.md) | 20 Nov 2026 | The player keeps the loading state while it tries, so no screen shows a failure that mends itself |
| D45 | A station is added with a name and a stream address. The address is checked in the form, in the store and by the player; a Test button tries it without playing. See [ADR 0023](adr/0023-user-stations.md) | 20 Nov 2026 | Only complete `http` and `https` addresses with no login are stored |
| D46 | A file with less sound than its header states gives way to the next item about 3 seconds after its last sound, and so does a start inside that silence. The file is not changed. See [ADR 0024](adr/0024-file-shorter-than-stated.md) | 20 Nov 2026 | The player believes the header and would stay silent in the playing state until the stated end |
| D47 | The seek bar on now playing has no handle. The end of the filled part shows the place, and the whole bar can be dragged | 20 Nov 2026 | The tall handle of Material 3 looked too heavy next to the cover and the buttons, and a dot on the bar did not look right either. The area that takes a touch stays 48 dp |
| D48 | Radio is out of the first release. The first release is the player for local files, on the phone and in Android Auto. The Radio tab is not shown and the radio screens are not part of the app; the radio code (streams, song titles, reconnect, stations of the user) stays in the repo for later | 20 Nov 2026 | The bottom bar has three tabs: Home, Library, Favourites. Favourites, recently played and Home cover songs only. The open radio issues are closed until radio work starts again |
| D49 | The app shows in Android Auto. Android Auto and the Google app may browse and play; they are known by package name, the user id the system gives and the SHA-256 of their signing certificate. See [ADR 0025](adr/0025-android-auto-setup.md) | 20 Nov 2026 | The steps for the Desktop Head Unit are in [ANDROID-AUTO.md](ANDROID-AUTO.md). A new signing key of Google needs a new value in the list |
| D50 | The car shows one tab, Library, with Songs, Albums, Artists and Folders. A list by name with more than 100 rows is shown by first letter, and no node gives more than 500 rows. A tap on a song plays the list it was shown in, from that song on. Favourites and Recent become tabs when they are built. See [ADR 0026](adr/0026-car-browse-tree.md) | 20 Nov 2026 | The car has no paging and a driver cannot scroll a long list |
| D51 | Replaced by D83 on 23 Nov 2026. The app has one look, and it is dark: glass panels on a near black background, white main buttons, one cyan accent, the Manrope font. The light theme, the indigo brand theme and the wallpaper colours are removed | 20 Nov 2026 | The main place of the app is the car, where a dark screen with large clear text is the safe choice by day and by night. One look means every screen is drawn and checked once, and the phone matches the car. See `docs/adr/0027-one-dark-look.md` |
| D52 | A spoken "play ..." plays the first that fits, in this order: a song whose title has every word, then an artist, then an album, then the songs the search found by another text. When the assistant says an artist or an album was named, that kind is tried first. With no words the last queue goes on, and with no last queue 500 songs from the whole library play in a mixed order. Words that match nothing start nothing and the caller gets an error text | 20 Nov 2026 | A song title is what people name most, and an exact kind from the assistant is better than a guess. The car search and the spoken request use the search of the phone, so both find the same things. See `docs/adr/0028-car-search-and-voice.md` |
| D53 | The app serves cover pictures to the car itself, as JPEG of 320 pixels at most, from `content://com.siliconcircuits.tarangini.artwork/song/<id>` and `/album/<id>`. Only this app, Android Auto, the Google app and the media panel of the system may read them. Without the audio permission every car list is an error with the text "Allow access to audio files on your phone, when it is safe"; an empty library gives an empty tab and a note | 20 Nov 2026 | The car loads a picture only from an address of the app and cannot read the audio files of the phone. A cover tells what music a person has, so other apps get none. See `docs/adr/0029-car-artwork-and-errors.md` |
| D54 | Favourites are songs only for now. A song is marked from the menu of its row, from the heart on now playing, and from a heart button of the media session, which the notification, the lock screen and the car show. The car has a Favourites tab next to Library. The press of the session button names no song: it always means the song that plays | 21 Nov 2026 | One set for the phone and the car, read from the same table. A button that names no song cannot be used by another app to mark anything else. Stations come back with radio. See `docs/adr/0030-favourites.md` |
| D55 | A song is written into the play history once it was heard for 10 seconds; time in pause does not count, and a song on repeat counts each time it starts. The history is one row per song (last time and count), so it needs no trim. The car has a Recent tab with the 50 songs heard last. The phone shows recent songs on Home when Home is built | 21 Nov 2026 | A skip in the first seconds is not a play. One row per song gives "recent with no repeats" and "most played" and cannot grow past the library. See `docs/adr/0031-play-history.md` |
| D56 | Playlists are a fifth list of the Library tab. A playlist can be made, named again and deleted (the delete asks first); a song is added from the menu of its row or from now playing, and a place is moved or removed from its menu. A song whose file is gone keeps its place and is left out until the file is back. The car shows the playlists under Library and only plays them | 21 Nov 2026 | A playlist is a part of the library like an album. A memory card that is put back brings a playlist back whole. The driver only plays. See `docs/adr/0032-playlists.md` |
| D57 | Home has three sections: "Continue listening" (the loaded item while it does not play), "Recently played" (10 songs) and "Playlists" (10). An empty section is not shown. A new install shows a welcome text with a button to the Library | 21 Nov 2026 | Home is a way back to what was heard last. While music plays the mini player shows the item. The station sections come back with radio. See `docs/adr/0033-home.md` |
| D58 | Settings has hidden folders, the shortest track (Off, 15 s, 30 s, 1 min, 2 min), "Rescan now", "Clear history" (asks first), the version and a link to the source code. A change of what is left out scans at once. There is no theme choice and no "scan only these folders" list | 21 Nov 2026 | The app has one look. One list of hidden folders is enough to keep voice notes and call recordings out. See `docs/adr/0034-settings.md` |
| D59 | The "Open source licences" screen in Settings lists every library of the build with its version and licence, and the font. The list is the one the licence check of the build writes, shipped as an asset. The licence texts ship as assets too, one file per licence. The screen starts with the notice of the app itself (GPL-3.0, no warranty, where the source is) | 21 Nov 2026 | The check that fails the build for an unknown licence and the screen read the same list, so they cannot differ, and a new library needs no manual step. See `docs/adr/0035-open-source-licences.md` |
| D60 | Caught errors worth knowing about go to `CrashReporter`, which takes only a problem from a fixed list and a fixed name from the code, and no exception. The public build binds a version that does nothing. Reported today: a scan that got no file list from the phone, and a player error other than a file that is gone | 21 Nov 2026 | The message of an exception often holds a file path or an address. An interface that cannot take one cannot leak one. See `docs/adr/0036-crash-reporter.md` |
| D61 | Accessibility is checked in the tests: the Compose test of each main screen runs the checks of the Accessibility Test Framework (labels, touch targets, contrast), and each main screen has a saved picture at the largest font on a 320 dp wide phone and one in landscape. With a large font the texts of a list row take two lines | 21 Nov 2026 | A fault then fails CI and does not wait for a manual run. See `docs/adr/0037-accessibility-checks.md` |
| D62 | A debug build runs with StrictMode (log only) and with LeakCanary. A release build has neither | 21 Nov 2026 | A slow read on the main thread or a leak shows while the app is built and used, not after a release. See `docs/adr/0038-debug-checks.md` |
| D63 | The release build is shrunk with R8 (code and resources). The version has one place, `appVersion` in the app build file; the version code is worked out from it (1.4.2 gives 1004002). A tag `v<version>` builds the unsigned release in a workflow and attaches it to a GitHub release. The app has an adaptive icon with a one colour layer | 21 Nov 2026 | The release app is 5.7 MB against 50 MB unshrunk. A tag that does not match the version fails. See `docs/adr/0039-release-build.md` |
| D64 | The privacy policy is `docs/PRIVACY.md` in this repository, and Settings links to it. The draft of the Play listing is `docs/play/LISTING.md` | 21 Nov 2026 | The policy changes with the code and its history is public. No web site is needed for it |
| D65 | The session shows three buttons of its own next to the player buttons: the heart, shuffle and repeat. The Albums list of the car asks for a grid. The media panel of the phone may ask for the item played last, and for nothing else of the library | 21 Nov 2026 | The driver switches shuffle and repeat without the phone. After a restart of the phone the panel shows the last song with a play button. See `docs/adr/0040-session-buttons-and-last-item.md` |
| D66 | "Most played" is a section of Home (5 songs, shown once it differs from the recent songs) and the fourth tab of the car (50 songs). The order is by play count, then by the last play. There is no own list in the Library tab | 21 Nov 2026 | Home and the car are where a way back to a favourite song is needed. The counts are the ones the play history already keeps, so a rescan does not touch them |
| D67 | Sleep timer: 15, 30, 45 or 60 minutes with a fade out over the last 5 seconds, or at the end of the song. Speed: 0.5x to 2x with the pitch kept, and a new queue starts at 1x again. Both are in the menu of the now playing screen, with "Add to playlist" | 21 Nov 2026 | The timer lives with the player, so it runs while the app is closed. See `docs/adr/0041-sleep-timer-and-speed.md` |
| D68 | Database version 2: the search table keeps a word of an Indian script whole. The table is made again from the songs by a migration | 21 Nov 2026 | A search for the start of a Telugu or Hindi word found words with another vowel. See [ADR 0014](adr/0014-library-search.md) and [DATABASE.md](DATABASE.md) |
| D69 | Playlists go in and out as `.m3u` files through the file picker of the system. A line is matched to a library song by the end of its path, or by its file name when only one song has it. A file over 1 MB is refused | 21 Nov 2026 | The app needs no new permission, and a file from anywhere cannot name anything but songs of the library. See `docs/adr/0042-playlist-files.md` |
| D70 | Plain `http` is off for the whole app while it has no radio | 21 Nov 2026 | Nothing in the first release needs it. It comes back with radio, for media streams. See [ADR 0039](adr/0039-release-build.md) |
| D71 | Genres: read from the genre tag by the scan into two new tables (database version 3). A tag can name several genres, divided by ";" or ","; a song with no genre is under "Unknown". Genres is a list of the Library tab on the phone and in the car | 21 Nov 2026 | A song is under each of its genres with one join table, and the lists stay one query each. See `docs/adr/0043-genres.md` |
| D72 | The `NOTICE` files of the libraries are collected by the build into one asset and shown on the licences screen above the licence text of their library | 21 Nov 2026 | Section 4(d) of the Apache licence asks that the content of such a file goes with the app. Read from the downloaded libraries at build time, a new library needs no step by hand. See `docs/adr/0035-open-source-licences.md` |
| D73 | Backup and restore to a file: favourites, playlists and settings in one JSON file through the file picker. Songs are named by the path of their file. Restore asks "Add" or "Replace". The file is not trusted: size limit, list limits, version check | 21 Nov 2026 | No server of ours, so the copy is a file the person keeps. A path means the same on the next phone, an id does not. See `docs/adr/0044-backup-file.md` |
| D74 | Lyrics from the tags of the file (`USLT` of MP3, the lyrics item of M4A), read while now playing shows the song and shown from its menu. No synced lyrics, nothing from the network, not in the car | 21 Nov 2026 | The readers of Media3 are there already, so no new library. See `docs/adr/0045-embedded-lyrics.md` |
| D75 | Home screen widget with Glance in `feature:widget`: fed by the playback service through `NowPlayingCards`, play and pause through the media button receiver, next to the service, the look of the phone (Material You) | 21 Nov 2026 | Works when the app is not running, adds no second way into the player. See `docs/adr/0046-home-screen-widget.md` |
| D76 | Our own equalizer: five bell filters and a low shelf for the bass in an audio processor of the player, turned down first so a full boost does not clip, with a fade of 20 ms on each change. Presets are curves, so they fit any number of bands. The trial numbers are a go | 21 Nov 2026 | The same sound on every phone and in the car. See `docs/adr/0047-equalizer.md` |
| D77 | Equalizer preset per genre: a preset for each genre, picked when the first sound of a song of that genre reaches the equalizer, with the same 20 ms fade. Genres are known by their sort key; the bass boost stays the same; songs with no genre and radio use the main setting | 21 Nov 2026 | The renderer knows the exact sample where a song starts; the player knows it only when it is heard. See `docs/adr/0048-equalizer-preset-per-genre.md` |
| D78 | `StorageSource` hook: one folder at a time and a file from an offset, the sources as a Hilt set with the phone always in it. The scan and the player keep their own path for the phone until the first cloud source | 21 Nov 2026 | The premium module needs the interface first; the tested local paths stay as they are. See `docs/adr/0049-storage-source.md` and `docs/PREMIUM-HOOKS.md` |
| D79 | Volume levelling from ReplayGain tags, read by the player from each file, applied in the equalizer processor with a 20 ms fade. Modes off, per song, per album; a lift never passes the peak; works also with the equalizer off | 21 Nov 2026 | No new database version and no extra scan; one processor keeps gapless playback. See `docs/adr/0050-volume-levelling.md` |
| D80 | Large screens: from 600 dp wide the tabs move to a rail at the left, and from 840 dp wide and 480 dp high the now playing screen stands as a pane at the right of the tab screens in place of the mini player. Read from the window width, with no new library | 22 Nov 2026 | A wide window uses its width and keeps the look of the app; folding keeps the screen and the playback. See `docs/adr/0051-large-screens.md` |
| D81 | The app ships in English only. The Hindi and Telugu translations (#63) are dropped for now | 23 Nov 2026 | One language to write, check and keep right. The texts stay in string resources, so a language can still be added later |
| D82 | Crossfade is built as a wrapper in front of the audio sink of the one player: it holds the end of a song and mixes it into the start of the next with equal power curves. Not as a Media3 audio processor and not with two players | 23 Nov 2026 | The trial (#68) showed the processor way loses the held end at every song change in Media3 1.11.1, and two players break rule H1. The wrapper fades evenly, keeps the time on the screen right and leaves gapless playback unchanged when it is off |
| D83 | The app has a light look (Daylight) and a dark look (Night) and follows the dark mode of the phone, with Light and Dark as choices under Settings, Colours. It replaces the one dark look of D51 | 23 Nov 2026 | Android Auto draws its own screens, so the colours of the app never reach the car. A dark only app is hard to read in daylight, and most apps follow the phone. See `docs/adr/0053-light-and-dark-look.md` |
| D84 | The now playing screen shows the format of the song as one line ("MP3 · 320 kbps · 44.1 kHz · Stereo"), read from the sound track the player picked. The bit rate is the average one, cut to whole kbit; a part the file does not state is left out, and there is no "VBR" mark | 23 Nov 2026 | Media3 already reads the format for playback, so nothing new opens the file. Media3 gives no sign of a varying rate, so a mark would be a guess |
| D85 | The left and right level meters of now playing read the sound the player sends, after the equalizer and before the player volume, through our own audio processor: peaks in 40 ms windows, -60 to 0 dB, a fall of 20 dB a second, measured only while a screen shows them | 23 Nov 2026 | The meter shows the real sound with no record audio permission and costs nothing while it is not shown. See `docs/adr/0054-level-meter.md` |
| D86 | The now playing screen starts with one card: format line and place in the queue, left and right level meter beside a large time, title, artist and heart, the plain seek bar with time played and time left, and five square keys under a thin line. The cover is not on this screen, and the top bar shows the album of the song | 23 Nov 2026 | It leaves room for the equalizer and the next songs on the same screen. The queue does not keep where it came from yet. See `docs/adr/0055-now-playing-card.md` |
| D87 | The equalizer is one panel under the now playing card and at the top of the equalizer screen: title row with the preset, Reset and the switch, a vertical fader per band in steps of 1 dB, and the presets. Strips are at least 48 dp wide and scroll sideways when the bands do not fit | 23 Nov 2026 | One panel for both places, and a fader a finger and TalkBack can both use. See `docs/adr/0056-equalizer-faders.md` |
| D88 | Now playing is one list: the card, the equalizer and the next songs, from the song that plays to the end of the queue, one line each with place, title, artist and length. A tap plays the song; Edit opens the queue screen | 23 Nov 2026 | One scroll for the whole screen, and a long queue drawn only as it comes into view. See `docs/adr/0057-up-next.md` |
| D89 | The queue keeps the list it was started from (album, artist, playlist, genre, folder or the favourites) with its name, and the now playing top bar says "Playing from album" and the name. Only the phone screens of this app set it. A queue from Home, search, the car, a spoken request or another app has none, and adding songs by hand takes it away. It is saved with the queue (database version 4) | 24 Nov 2026 | The person sees where the songs come from. A list started somewhere else is not that list, so an old name must not stay. See `docs/adr/0058-queue-source.md` |
| D90 | The look of a hardware player in both looks: screens lie on a warm grey ground (Night: near black), cards have a frame colour, a thin edge and 8 dp corners, lists sit on their own plain card with a top bar, and the player has a dark display (LCD) with glowing green text, dark in both looks. Chips and switches have a small lamp that lights while they are on. The bottom bar and the rail are flat bars on the frame colour with a pill behind the current tab. Replaced by D129 for the look. | 24 Nov 2026 | One clear style for every screen, and a display that reads the same by day and by night. Adds to D83. See `docs/adr/0059-hardware-player-look.md` |
| D91 | The player is the first tab and the screen the app opens on: a display with the play mark, the time, Shuffle and Repeat, status tags, a visual of the sound (bars, wave or off) and the song, then Previous, the seek bar with a grip and Next (hold for 10 seconds), and Up next on its own card with Save, Clear, swipe to remove with Undo and drag to move. Home, the queue screen and the equalizer screen are gone; the equalizer bands are not applied, volume levelling is a switch in Settings. Replaced by D129 for the look | 24 Nov 2026 | One screen for everything while music plays, as on a hardware player. Replaces D57, D86, D87 and D88, and the no-handle part of D47. See `docs/adr/0060-player-tab.md` |
| D92 | The mini player is the compact display card of the player: small moving bars, title, artist, time, play or pause, next and a progress line along the bottom. It shows on every screen but the player tab and Settings, and a tap opens the player tab. Replaced by D129 for the look | 24 Nov 2026 | The same card in both places, and Settings stays quiet. See the change of 24 Nov 2026 in `docs/adr/0018-mini-player.md` |
| D93 | The library, Favourites, search, Settings and the screens of an album, an artist, a folder, a genre and a playlist take the look of D90: a plain header, chips with lamps for the lists, every list on its own card with its size and tools, rows with a colour tile with the first letters of the album when there is no picture, an album grid, and an album card with Play and Shuffle. Replaced by D129 for the look | 24 Nov 2026 | One look for every screen. See `docs/adr/0061-library-look.md` |
| D94 | Wide screens in the new look: the rail with the app mark and a Settings button, the player card and Up next side by side on a wide and low window, a larger time and visual on a tablet held upright, and the library songs as a table with Title, Artist, Album and Time on a wide card | 24 Nov 2026 | Use the room of a wide screen. See `docs/adr/0062-wide-screens-in-the-new-look.md` |
| D95 | The crossfade hook: `CrossfadeLength` in `core:domain/hook` gives the fade length (0 for now). `CrossfadeSink` is always in front of the audio sink and `FadeMixer` mixes on equal power curves; `CrossfadePlan` follows the order the player plays. No fade between songs of one album, for a station, at another speed, with repeat one or at the end of the queue; at most half of each song and 12 seconds | The premium module only sets the length, and the core build plays byte for byte as before. `docs/adr/0063-crossfade-hook.md` |
| D96 | No Wear OS support: no watch app, no watch module and no watch check. Issue #67 is closed | 24 Nov 2026 | The work goes to Android Auto and the phone. A watch paired with the phone can still show the media notification, because Android does that by itself |
| D97 | Songs of a storage source join the library as `songs` rows with the source `STORAGE` and a strict `StorageAddress`; `StorageScan` walks each source with limits, reads tags only for new and changed files, keeps the songs of a source that cannot be listed or a walk cut at a limit, and never removes the songs of a gone source for good; the one player reads them through `StorageDataSource`. No covers or lyrics for cloud songs yet. `SettingsExtension` lets another module add Settings rows | 4 Dec 2026 | Every list, the queue and the car work with cloud songs with no change, and the player stays one. See `docs/adr/0064-songs-from-a-storage-source.md` |
| D98 | Cloud songs can be downloaded, one song or a whole playlist, with the download manager and cache of Media3 in the no backup folder. Only a download fills the cache, nothing is removed by itself, downloads wait for Wi-Fi by default, no `POST_NOTIFICATIONS` request, a mark on the row and in the car, and no gate | 4 Dec 2026 | Songs for a trip play with no network and cost no data again. See `docs/adr/0065-downloads.md` |
| D99 | Search can be narrowed to songs on the phone, cloud songs or downloaded songs: `SearchPlace` on `SearchRepository.search` (default all, so the car and voice do not change), chips under the search field only when there is a cloud storage, and the download mark and menu on found songs | 4 Dec 2026 | A person with songs in two places finds what plays right now, also with no network. See `docs/adr/0066-search-by-place.md` |
| D100 | FLAC files join the library and play, on the phone and from a storage source: `.flac` in the scan filter and the storage walk, `FlacExtractor` in the tag reader, and the Vorbis comments of FLAC read for tags, ReplayGain and lyrics. No new library: Media3 and Android already play FLAC. Other lossless and open formats (Opus, Vorbis, WAV, ALAC) are not added yet | 5 Dec 2026 | Lossless albums play like the rest of the library. See `docs/adr/0067-flac-files.md` |
| D101 | A song counts as played once 20% of its length was heard (10 seconds when the length is not known); a seek forward does not add heard time, and pause does not count. Replaces the 10 second rule of D55 | 5 Dec 2026 | Recent and Most played list songs a person really listened to, not songs skipped past. See `docs/adr/0068-library-lists-and-marks.md` |
| D102 | Every list of songs in the Library (album, artist, folder, genre, Recent, Most played) has Play all, Shuffle and Add to queue at its top. Add to queue puts the whole list after the current queue and says how many songs it added. A folder plays every song below it, also when it holds only folders | 5 Dec 2026 | One tap plays or appends what is on the screen. See `docs/adr/0068-library-lists-and-marks.md` |
| D103 | The Library tab has two more lists after Playlists: Recent (the 50 songs heard last) and Most played (the 50 heard most), read from the play history | 5 Dec 2026 | The phone shows what the car already has, now that Home is gone (D91). See `docs/adr/0068-library-lists-and-marks.md` |
| D104 | A playlist song row has the heart and the favourite entry in its menu, as every other song row | 5 Dec 2026 | A person can like a song where they hear it. See `docs/adr/0068-library-lists-and-marks.md` |
| D105 | Every cloud song row shows a cloud mark: grey while the song is only in the cloud, a cloud with a tick in the accent colour once it is on the phone, the arrow while it downloads. Songs of the phone have no mark | 5 Dec 2026 | A person sees which songs need the network before a drive. See `docs/adr/0068-library-lists-and-marks.md` |
| D106 | The sound fades out before a pause or a stop and fades in on play, over the fade time in Settings (Off, 0.5, 1, 2, 3 or 5 seconds; 2 seconds at first). Next, Previous and a tap in Up next fade out over half the time and in over the other half; a new list starts at once and fades in. A song that ends by itself goes on with no fade. It is part of the free app, apart from crossfade, which mixes two songs and stays a premium feature | 5 Dec 2026 | A pause or a skip no longer cuts the sound off hard. See `docs/adr/0069-fade-on-pause-and-skip.md` |
| D107 | The new look: app themes Auto, Night, Day and Mono in the `theme_mode` setting, 8 display colours and wallpaper colours in `ThemeSettings`, one palette for every screen, a darker ink of each colour for text in Day, and the fonts Doto and Space Grotesk. Replaces the looks of D51, D83 and the colours of D90; reverses D83 on wallpaper colours (ADR 0070). Replaced by D129 for the look. | 5 Dec 2026 |
| D108 | (Replaced by D153.) The repo is private and closed source. `LICENSE` is an all rights reserved notice, every source file has the closed source header, and the contributor agreement is removed. The premium module is in this repo as `premium/` and is the `play` flavour; the `core` flavour is the app without the paid features. The boundary check stays. CI runs on the self hosted Mac runner. Replaces D31 and ADR 0009 | 5 Dec 2026 | See `docs/adr/0071-closed-source.md`. Libraries of others keep their licences and the licences screen stays. GPL and AGPL libraries stay forbidden |
| D109 | Search finds names with initials ("spb", "sp balasubrahmanyam", "kj yesudas", "arr"), shows its results in groups with a count and a "See all", has chips for All, Songs, Albums and Artists, keeps the last 10 searches on the phone, and shows tips and recent searches when nothing matches. The rows do not mark the matched words yet; the screen state holds the ranges | 5 Dec 2026 | Database version 5. See `docs/adr/0072-search-redesign.md` |
| D110 | A song of a cloud storage source gets its cover from a picture file in its folder (`cover.jpg`, `folder.jpg`, `front.jpg`, any case), else from the picture inside the file (MP3, M4A, FLAC), else the letter tile. Covers are read when a screen asks, never during the scan, kept as JPEG of 600 px at most in a cache of 100 MB, and not read with no network. Every screen, the notification and the car load them from the artwork provider | 5 Dec 2026 | No database change. See `docs/adr/0073-covers-for-storage-songs.md` |
| D111 | Car mode is a full screen route of the phone app, opened from Settings and from the More menu of the full player. The Player, Library and Favourites headers have no car button (12 Dec 2026). Previous, Play or Pause and Next are at least 96 dp, the title and the artist are big, Like and Shuffle are the only other buttons. It keeps the screen on and hides the system bars while it shows. Back or the Exit button leaves it. It is not Android Auto, which does not change | 5 Dec 2026 | `feature:player/carmode`, `CarModeRoute`. The player is reached only through `PlaybackController`. See `docs/adr/0074-car-mode-and-full-screen.md` |
| D112 | A Full screen switch in Settings (App theme card, off at first) hides the status bar and the navigation bar in the whole app. A swipe from an edge shows them for a moment | 5 Dec 2026 | Key `full_screen`, `ThemeSettings.fullScreen()`. `MainActivity` applies it through `FullScreenBars`. See `docs/adr/0074-car-mode-and-full-screen.md` |
| D113 | The app asks for the normal permission ACCESS_NETWORK_STATE, so the offline strip of the Library and the cover reads of cloud songs know if a network is up. It is given at install with no prompt and reads no data. One source, `NetworkState`, serves both; if Android refuses the call the answer is online | 5 Dec 2026 | `NetworkState` in `core:domain`, `ConnectivityNetworkState` in `core:playback/network`, `OfflineViewModel` in `feature:library`. See `docs/adr/0075-network-state.md` |
| D114 | Player and screen polish after the new look. The display uses Space Grotesk bold, not the Doto dot font, as the design file does. The visualiser is the Winamp spectrum: segmented bars from green to red with falling peak caps. The heart of the song that plays sits on its Up next row, not in the header. "More from" in the full player shows up to 20 other songs of the artist (A to Z) to scroll sideways, a tap plays that list from the song, and "View all" opens the artist. Screen changes use Material 3 motion (shared axis for deeper screens and Back, fade through between tabs, the leaving screen shrinks during a back gesture). Every dialog takes the phone width less 16 dp, at most 560 dp. An album shows the cover of its first song. The display, visualiser and glass parts are gone. Replaced by D129 for the look. | 5 Dec 2026 | `SpectrumVisualiser` in `core:ui`, `ScreenMotion` in `app/navigation`, `WideDialog` and `dialogWidth()` in `core:ui`, `SongDetails.more`, `Album.artworkUri` (`cover_source` and `cover_source_id` in the album queries) |
| D115 | The Library tab has a ninth list after Most played: Never played, every song that is in the library, not missing, and has no row in the play history, A to Z by title. It is read 100 rows at a time and read again after a library or history change. A song counts as played once 20% of its length was heard (was 30% in D101); the 10 second rule for an unknown length stays | 5 Dec 2026 | A person can find songs they never listened to. 20% is still a real listen and counts a little earlier. See `docs/adr/0068-library-lists-and-marks.md` |
| D116 | Up next shows the whole queue. Songs before the one that plays stay in the list, dimmed, above it; the list scrolls to the song that plays and keeps it at the top. On Next the list slides one row on. Before, a tap on a song of a playlist or album made the songs above it look gone, though they were still in the queue. With shuffle on the list follows the whole shuffled order. The display title is JetBrains Mono, medium, 17 sp with a soft glow, as the design file has it; list rows are 68 dp with 46 dp covers, roomier than the design; the albums grid has no letter headings; Shuffle and Repeat get a lit pill and dot when on (since D119 an accent fill with no dot). The full player has a second "More from" row for the album: up to 20 other songs of the album in track order, a tap plays them as the album's list, View all opens the album | 5 Dec 2026 | `queuePlaces` and `OtherRow` in `feature:player/queue/UpNext.kt`, `Timeline.shuffledOrder()` in `core:playback/controller`, `letterSlices(headings)` in `feature:library/list`, `MoreFromCard` and `SongDetails.albumMore` in `feature:player/nowplaying` |
| D117 | The same kind of part looks and acts the same on every screen, in Night and Day, at any font size and screen size. Sizes, shades and the shared parts each have one source, and a test keeps numbers out of the screens (`docs/adr/0076-one-look-for-each-part.md`). The display, visualiser and glass parts are gone: replaced by D129 for the look. | 5 Dec 2026 | Sizes from `Radii` (panel 16, list card 14, button 10, row 8), `Spacing`, `AppText`, `IconSize` in `core:ui/theme`; `LiteralScanTest` fails on a radius or font size written as a number outside the theme. Shades in `LookColors` (`selectedFill`, `selectedEdge`, `glass*`, `mutedText`, `faintText`, `offIcon`), glass through `Modifier.glass`. One main button (`AccentAction`, `QuietAction`, 48 dp), one icon button (`IconKey`: plain, wash, glass), one header (`ScreenHeader`), one list play header (`ListPlayHeader`), `ThemedAlertDialog` (Cancel left, red for an action that removes) and `ChoiceDialog` (radio per line), one snackbar in the shell (`LocalAppMessages`). `PillSwitch` replaces `LedSwitch`. Library tabs: short labels. A row puts its time on its own line with a large font; car mode caps the font at 1.3. |
| D118 | An Up next row opens the same song sheet as the Library, with the queue lines added. Favourites can be sorted by Recently liked or A to Z. The full player shows where a cloud song is played from and can remove its download. Album and Favourites get the header menu. There is no like for a whole album, because favourites are songs only (D54). | 6 Dec 2026 | `QueueSongMenu` looks the song up by its address when the menu opens. `FavouriteSort` on `FavouriteRepository.songs`, kept in the view model only. `SourceCard` and `SourceCardViewModel` in the full player. Points left out are in section 11.5 of `docs/design/DESIGN.md` |
| D119 | Shuffle and Repeat show that they are on by colour: a pill filled with the accent gradient of the play circle and the icon in the on-accent colour. The dot under the icon is gone. The Shuffle button of car mode, which showed no state before, gets the same fill. Replaced by D129 for the look. | 6 Dec 2026 | `ModeKey` in `PlayerControls.kt` and `OptionButton(fillWhenOn)` in `CarModeParts.kt` |
| D120 | The cloud is scanned only when it may have changed and with few requests: a flat listing where the source has one, a fingerprint of the listing kept on the phone, and a cloud scan at app start at most every 6 hours. Rescan, a new source and changed source settings always scan the cloud; a phone file change scans only the phone (`docs/adr/0077-cloud-scan-schedule-and-fingerprint.md`). | 6 Dec 2026 | `StorageSource.listAll()`, `StorageWalk` flat path, fingerprint and last scan time per source in the settings DataStore, `ScanReason` on `LibraryScanner` |
| D121 | Shuffle keeps the list in its order and lets the player pick the songs: it turns on the shuffle mode and starts at a random song, and a new shuffle order always starts at the song that plays. A tap on a song of the list that already is the queue only moves to it, with no reload. A Play button plays in order and turns shuffle off (`docs/adr/0078-shuffle-in-the-player.md`). | 6 Dec 2026 | `PlaybackController.playShuffled`, `play(..., shuffle)`, same list check in `QueueLoader`, `ShuffleFromCurrent` and `CurrentFirstShuffleOrder` in `core:playback/player`, queue state read only after a timeline change |
| D122 | A song can be liked in the car without looking: go back to its start, then make it quiet and let the sound come back, all within 10 seconds of going back. Quiet is a pause, or the car or another app taking the sound for a moment, as the phone often cannot see the mute key of a car. The gesture only adds a favourite, and only while Android Auto is connected (`docs/adr/0079-car-like-gesture.md`). | 7 Dec 2026 | `LikeGesture` and `LikeGesturePlayer` (the session player, around `FadingPlayer`) in `core:playback/session`; `FavouriteButton.add` |
| D123 | The player holds only a window of a long queue: at most 500 songs around the one that plays, 200 before and up to 299 after, moved when the song that plays comes within 50 of an edge. The whole queue, shuffle over it and repeat all past its end are kept by the service; Up next still shows the whole queue, the car sees the window (`docs/adr/0080-queue-window.md`). | 7 Dec 2026 | `QueueEntries`, `QueueWindow` (the session player around `FadingPlayer`), `QueueCommands` and `QueueWindowLink` in `core:playback/queue`; `QueueReader` in `core:playback/controller`; `QueueLoader`, `ShuffleFromCurrent` and `CurrentFirstShuffleOrder` removed |
| D124 | An artist is each single name of an artist tag (divided at ",", ";", "feat.", "ft.", and "/" when every part has 3 letters or more; "&" never divides). A song of "A, B" is under A and under B; the song still shows its whole tag. The Artists tab is a list of full width cards with the first letters, no picture. Table `song_artists`, database version 6 | `artistNames` (`core:data/mediastore`), `SongArtistEntity`, migration `SingleArtists`, `SongArtistDao.setArtists`; `ArtistCard` in `core:ui`; ADR 0081 |
| D125 | A spoken request that ends in "on" and a spelling of the app name, as the assistant may leave it, is searched without it. When it finds nothing and nothing plays, the car is told as a player error of its own for 6 seconds, as Android Auto does not show a plain session error on its playback screen (`docs/adr/0028-car-search-and-voice.md`, #282). | 10 Dec 2026 | `withoutAppName` in `core:playback/browse/CarSearch.kt`; `NothingToPlayText` in `core:playback/session` |
| D126 | A spoken request or car search whose words find nothing plays the closest song title, artist name or album title, when one is close enough, as the assistant spells names the way it heard them. Too far, and nothing is found as before (`docs/adr/0028-car-search-and-voice.md`, #288). | 10 Dec 2026 | `ClosestName` in `core:domain/search`; `SearchRepository.closestName`, `SearchDao.names`; `CarSearch.find` |
| D127 | The debug build keeps a usage log on the phone: car and voice requests with their answers, caller commands and player events, one JSON line each, 14 days. The release build keeps nothing (`docs/adr/0082-debug-usage-log.md`, #290). | 10 Dec 2026 | `UsageLog`, `UsageLogWriter` in `core:domain/diagnostics`; `DefaultUsageLog`, `UsageLogModule` in `core:data`; `FileUsageLog` in `app/src/debug`; `LoggedSessionCallback`, `UsageListener` in `core:playback/diagnostics` |
| D128 | A cloud song is read to its end in one stream once it has played 30 seconds, up to 48 MB of sound in memory, and the last 2 minutes of played sound stay in memory for a seek back (every song). Phone files, the first 30 seconds and the next song keep the default read ahead of Media3 (`docs/adr/0083-whole-song-read.md`, #297). | 10 Dec 2026 | `WholeSongLoadControl` in `core:playback/player`, set in `createPlayer` |
| D129 | The app is plain Material 3 in indigo, in light and dark: one colour scheme, a Dynamic colour switch for wallpaper colours, the theme choices Auto, Light and Night (Mono is gone; a saved Mono reads as Night), and the fonts of the phone. The display, display colours, visualiser, level meter, glass and lamp parts are removed. Replaces the looks of D107 and D90 (`docs/adr/0084-material-3-design.md`, #300). | 11 Dec 2026 | `taranginiColorScheme` and standard Material parts in `core:ui`; `Look.MONO` reads as `DARK`; `DisplayColour` and the sound visual code are deleted |
| D130 | (Replaced by D153.) No link in the app points at the repository, because it is private. The "Source code" row is gone, the privacy policy is shown inside the app (the same text as `docs/PRIVACY.md`), and the licences screen says the app is closed source | 12 Dec 2026 | A link to a private repository fails for everyone who uses the app. The Play listing still needs the policy on a public page |
| D131 | A backup holds every setting, not only those of the library: the look, wallpaper colours, full screen, fade time, "download on Wi-Fi only" and the equalizer. The file version stays 1. Keys of a cloud storage are never in it | 12 Dec 2026 | A backup that loses the equalizer and the look is not what a person expects on a new phone |
| D132 | (Not built, and on hold under D153: `play-services-auth` is a closed library.) Backup to the person's own Google Drive: one file in the app data folder (`drive.appdata` scope), "Back up now" and "Restore" by hand, sign in through `play-services-auth` in the premium module. Google Drive stays out of playing songs (D17) | 12 Dec 2026 | The person's own storage, no server of ours. This scope is not restricted, so it needs no yearly security assessment |
| D133 | Android's own backup replaces the Drive screen of D132: a copy of the backup file goes into the person's Google backup by itself and is restored after a new install. A "Share the backup" row is added. Free, in both builds | 12 Dec 2026 | No Google Cloud setup and no closed library. Only the one file is copied, so song numbers of the old phone and cloud storage keys never move |
| D134 | A cloud song with no network keeps loading until the network is back, and no player error takes Next, Previous or Play away | 14 Dec 2026 | A road has places with no network, and the driver must be able to go to another song. See `docs/adr/0087-keep-trying-with-no-network.md` |
| D135 | Search also finds a word of 3 letters or more in the middle of a word. Those results come after the word start results | 14 Dec 2026 | Names are often written as one word ("Balamuralikrishna") and typed as two or from the middle. See `docs/adr/0014-library-search.md` |
| D136 | The A to Z bar at the side of Songs, Albums and Artists is gone. The letter headings stay. The letter folders in the car stay | 14 Dec 2026 | The rows get the full width. Search finds a name faster than the bar did |
| D137 | A swipe to the side in the Library opens the next or the previous list | 14 Dec 2026 | The tabs are far from the thumb |
| D138 | The Artists list shows each artist as a full width card with the number of songs and albums. A song with several singers counts for each of them | 14 Dec 2026 | Easier to read, and the counts say what is inside |
| D139 | A folder in the car starts with "Play all" and "Shuffle all". They include the folders inside it, at most 500 songs | 14 Dec 2026 | A driver should not have to open a folder and pick a song |
| D140 | A change of song slides and fades on the player card, and Up next glides to the new song. It stays off when the phone has animations off | 14 Dec 2026 | The jump between songs looked like a fault |
| D141 | A playlist is changed on its own screen: hold and drag to move, tick and Remove, and nothing is written before Save. The Move lines of the song menu are gone. Replaces the move from the menu of D56 | 15 Dec 2026 | Removing or ordering many songs one menu at a time was slow. See `docs/adr/0088-playlist-edit-screen.md` |
| D142 | The song menu shows the title and the artist only, and "Go to album" and "Go to artist" have one line | 15 Dec 2026 | The menu said the album and the artist twice and was longer than the screen |
| D143 | In Up next a song can also be held and moved while shuffle is on. The move changes the order of play only | 15 Dec 2026 | The person can choose what comes next without turning shuffle off. See `docs/adr/0088-playlist-edit-screen.md` |
| D144 | An artist can have a photo. The person keeps it as `<artist name>.jpg` in the folder `Artists` of the cloud storage, and the app copies it to the phone. It shows on the artist card, in search and on the artist screen | 15 Dec 2026 | A photo is found faster than letters, and no name leaves the phone. See `docs/adr/0089-artist-photos.md` |
| D145 | A cloud song heard to its end (90% of it) stays on the phone, apart from the downloads, up to 1 GB. The songs with the fewest plays leave first. A switch in Settings, on by default, and a row that removes them | 15 Dec 2026 | A song heard to the end is often played again, so it then costs no data and needs no network. See `docs/adr/0090-keep-played-songs.md` |
| D146 | Loudness in the car: Normal (the default), Louder (+4 dB) or Loudest (+8 dB), with a limiter, in the audio chain of the player. It applies only while Android Auto is connected or the app runs on the car itself, which Android Auto is asked, not the media session. It is part of the free app | 15 Dec 2026 | The car has one volume for the radio and the phone, so louder sound from the app lets that volume stay low. The session cannot say when Android Auto leaves. See `docs/superpowers/specs/2026-12-15-car-loudness-design.md` |
| D147 | An album and an artist in the car start with "Play all" and "Shuffle all", like a folder (D139). Playlists, genres and the other lists do not have them yet | 15 Dec 2026 | A driver should not have to pick a song to play an album or an artist. See [ADR 0026](adr/0026-car-browse-tree.md) |
| D148 | Settings is a home with 7 rows in 3 groups, and each row opens a page of its own: Cloud storage, Library, Downloads (Your music), Playback, Appearance (The app), Backup and history, About (Your data). Cloud storage and Downloads show only when a cloud storage is added. No setting is added or removed | 16 Dec 2026 | One long list of 8 groups made a row hard to find. Each page is a route, so Back works with no extra code. See `docs/superpowers/specs/2026-12-16-settings-pages-design.md` |
| D149 | The Cloud storage page shows Amazon S3 and Other S3 service when no storage is added, and a card with the bucket and folder and the buttons Rescan now, Edit and Remove when one is. The S3 setup has 3 steps (Bucket, Key, Test). The region of an AWS bucket is found by one HEAD request without a key. A failed test names one cause (no such bucket, key refused, no answer) and saves nothing | 16 Dec 2026 | The old form had 7 fields and asked for the region. Only the bucket name goes to Amazon, and the answer text of S3 is never shown. See `docs/superpowers/specs/2026-12-16-s3-setup-steps-design.md` and [ADR 0064](adr/0064-songs-from-a-storage-source.md) |
| D150 | Settings has a page "Your stats" with the time played (lifetime and this month), plays, the longest streak, car and phone time, the bytes read from a cloud storage (Wi-Fi and mobile data, streamed and downloaded, lifetime and this month), the space of downloads and kept songs, library counts and the five most played songs, artists, albums and genres. Bytes that a cache answers are not counted. "Clear history" also clears the time played; "Reset data counters" clears the bytes. Most played of the month is not built yet | 17 Dec 2026 | The person can see how much they listen and how much mobile data and space the app uses. The numbers stay on the phone. See [ADR 0091](adr/0091-your-stats.md) |
| D151 | Storage sources come from a `StorageProvider` for each kind, and `StorageSources` is the one list of them. The source of the phone is removed. The first screens show a button for each cloud storage that can be connected | 18 Dec 2026 | A kind of storage can have several accounts, added while the app runs. See [ADR 0092](adr/0092-storage-source-registry.md) |
| D152 | A storage source says why it refused a request with a `StorageException` (sign-in needed, not allowed, limit). A refused key is not tried again, shows a text on the phone and in the car, and shows on the card of the source in Settings. `StorageSource.parentOf` gives the folder of a path, and every source passes `StorageSourceContract` | 18 Dec 2026 | A wrong key no longer looks like no network. See [ADR 0093](adr/0093-storage-errors-and-shared-cloud-code.md) |
| D153 | The app is free software under the GPL-3.0-only, in one public repo with one build. Every feature is free: there is no premium tier, no subscription and no lock. The premium module becomes `source:s3`, the CLA is removed, and CI and releases run on GitHub hosted runners. The name and the logo are not covered by the GPL | 19 Dec 2026 | I want others to be able to read, build and improve the app, and nothing is sold. Replaces D5, D7, D14, D16 and D108. See [ADR 0094](adr/0094-open-source-under-gpl3.md) |
| D154 | The person picks when a song counts as played: after 5, 10, 15, 20, 30 or 60 seconds, or the full song. 30 seconds at first. A shorter song counts near its end. Replaces the 20% rule of D101 and D115 | 21 Dec 2026 | People do not agree on what a real listen is. See `docs/adr/0095-play-count-time.md` |

## 9. Checks before building

All open questions are answered. These points still need a check at the source or a short trial build.

| # | Check | Why |
|---|---|---|
| C2 | Our own check of the rules before stream recording | Linking to public streams, showing station names, stream recording, and use of the Radio Browser data, whose licence its pages do not state. Read the Play policy and the terms of each source again, and ask the Radio Browser project about its data |
| C4 | Exact alarm permission for the radio alarm | Play allows `USE_EXACT_ALARM` only for some app types |
| C5 | Trial builds | The pause and rewind buffer for live radio. Crossfade was tried on 23 Nov 2026 and is a go as a wrapper in front of the audio sink (D82, `docs/adr/0052-crossfade-trial.md`); the hook is built (D95, `docs/adr/0063-crossfade-hook.md`) and a person must still listen on a real phone (row 152 of `docs/MANUAL-TESTS.md`). The equalizer processor was tried on 21 Nov 2026 and is a go (D76); its numbers on real phones are rows 136 and 137 of `docs/MANUAL-TESTS.md` |
| C8 | Google Drive rules, if it is added later | Verification and yearly assessment cost |
