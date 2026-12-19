# Tarangini

Tarangini is a music player for Android. It plays the MP3, AAC and FLAC files on your phone, on the phone screen and in Android Auto. It has no ads, no account and no tracking.

It is built for listening in the car first. The same library, favourites, recent songs and voice play work in Android Auto, and a car mode gives the phone big keys when it sits in a holder.

## Screens

All pictures are from the screenshot tests of the app, with made up sample songs. The app follows the dark mode of the phone, or you pick Light or Night in Settings. A Dynamic colour switch takes the colours of your wallpaper.

| Screen | Dark | Light |
|---|---|---|
| Player, with Up next | <img src="docs/screens/player_night.png" width="240" alt="Player tab in the dark look"> | <img src="docs/screens/player_day.png" width="240" alt="Player tab in the light look"> |
| Library | <img src="docs/screens/library_night.png" width="240" alt="Library tab in the dark look"> | <img src="docs/screens/library_day.png" width="240" alt="Library tab in the light look"> |
| Full player | <img src="docs/screens/full_player_night.png" width="240" alt="Full player in the dark look"> | <img src="docs/screens/full_player_day.png" width="240" alt="Full player in the light look"> |
| Song menu | <img src="docs/screens/song_menu_night.png" width="240" alt="Song menu in the dark look"> | <img src="docs/screens/song_menu_day.png" width="240" alt="Song menu in the light look"> |
| Settings | <img src="docs/screens/settings_night.png" width="240" alt="Settings in the dark look"> | <img src="docs/screens/settings_day.png" width="240" alt="Settings in the light look"> |
| Car mode | <img src="docs/screens/car_mode_night.png" width="240" alt="Car mode in the dark look"> | <img src="docs/screens/car_mode_day.png" width="240" alt="Car mode in the light look"> |

## What it does

| Area | What you get |
|---|---|
| Local music | Plays `.mp3`, `.aac`, `.m4a` and `.flac` files. Browse by song, album, artist, folder and genre. Gapless playback, and the library rescans by itself when files change |
| Player | One screen with the cover, the song, the seek line and the whole queue below it. Drag to reorder, swipe to remove, save the queue as a playlist. Sleep timer, speed, lyrics from the file tags and volume levelling |
| Android Auto | Library, Favourites, Recent and Most played in the car, with album covers, search and voice play ("play Bhairavi on Tarangini") |
| Car mode | A full screen player with big keys for a phone in a holder |
| Your lists | Favourites, playlists (with M3U import and export), play history and a backup file of all of them |
| Search | Songs, albums and artists, also in Indian scripts |
| Home screen | A widget with the song and play and next keys |
| Cloud songs | Plays songs from your own S3 bucket (Amazon S3 or another S3 service over HTTPS) and can download them for offline use |
| Privacy | No ads, no account, no usage analytics and no crash reports. The app talks only to the cloud storage you add, and to nothing when you add none |

[docs/FEATURES.md](docs/FEATURES.md) has the full list and the decisions behind it.

## Install

Each release on the [Releases page](../../releases) has an unsigned APK and its SHA-256 checksum. Android installs only a signed APK, so sign it with your own key first, for example with `apksigner` from the Android SDK build tools. Or build the app yourself as below.

An app signed with one key cannot be updated by an app signed with another key. Keep your key for later updates.

## Build

You need JDK 21 and the Android SDK with platform 37. Android 12 (API 31) is the lowest version the app runs on.

1. Clone the repo.
2. Tell Gradle where the SDK is: set `ANDROID_HOME`, or write `sdk.dir=/path/to/Android/Sdk` in a file named `local.properties` at the root of the repo.
3. Build the debug app:

```bash
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/`. No key, secret or `google-services.json` is needed. Install it on a connected phone with `./gradlew :app:installDebug`.

| Task | Command |
|---|---|
| All unit tests, the screenshot tests and the build checks | `./gradlew test` |
| Save new pictures for the screenshot tests | `./gradlew test -PrecordScreenshots` |
| Android lint | `./gradlew lint` |
| Style and code rules | `./gradlew ktlintCheck detekt` |
| Licences of the shipped libraries | `./gradlew :app:licenseeAndroidRelease` |
| Licence header check alone | `./gradlew checkLicenceHeaders` |
| The release app, unsigned | `./gradlew assembleRelease` |
| End to end test of the main flows, on a running emulator | `./gradlew :app:connectedDebugAndroidTest` |
| Everything CI runs | `./gradlew test ktlintCheck detekt lint :app:licenseeAndroidRelease assembleDebug assembleRelease` |

## Docs

- [docs/FEATURES.md](docs/FEATURES.md): what the app does and the decisions made.
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md): layers, modules and the folder structure.
- [docs/DATABASE.md](docs/DATABASE.md): the tables on the phone, with the ER diagram.
- [docs/design/DESIGN.md](docs/design/DESIGN.md): the Material 3 design: the screens and the colour roles.
- [docs/ANDROID-AUTO.md](docs/ANDROID-AUTO.md): how to try the app on a head unit.
- [docs/HOOKS.md](docs/HOOKS.md): the interfaces another module plugs into, such as a storage source.
- [docs/adr/](docs/adr/): one short record per design decision.
- [CONTRIBUTING.md](CONTRIBUTING.md#rules-with-ids): the rules for every change, each with an id.

## Contributing

Bug reports, ideas and pull requests are welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) first: it has the build steps and the rules for every change. To report a security problem, follow [SECURITY.md](SECURITY.md).

## Licence

Tarangini is free software under the GNU General Public License, version 3 only (GPL-3.0-only). See [LICENSE](LICENSE). Every source file starts with a short licence header. The libraries of others keep their own licences, which the app lists in Settings, Open source licences.

The name "Tarangini" and the app logo are not covered by the GPL. A fork must use its own name and icon. See [TRADEMARKS.md](TRADEMARKS.md).
