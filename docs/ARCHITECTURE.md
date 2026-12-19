# Tarangini: architecture and folder structure

This page says how the code is laid out and why. [CONTRIBUTING.md](../CONTRIBUTING.md#rules-with-ids) turns it into rules with ids. [FEATURES.md](FEATURES.md) says what the app does.

Status: agreed for the start of the build, 19 Nov 2026. Version numbers are not on this page. They live only in `gradle/libs.versions.toml`.

## 1. The shape in one minute

- Google's recommended app architecture: a UI layer, a domain layer and a data layer, with data flowing one way.
- Many small Gradle modules, so the compiler enforces the layers. A feature cannot reach Room, Retrofit or ExoPlayer, because it has no dependency on them.
- One playback service for everything. One ExoPlayer and one `MediaLibrarySession` serve the phone UI, Android Auto, Assistant, Bluetooth, the notification and the lock screen.
- Room is the single source of truth for the library, favourites, playlists, history and stations. The phone and the car read the same repositories.
- One build, all free, under the GPL-3.0-only. The domain and the shared UI define a few hooks (`docs/HOOKS.md`). A storage source module, such as `source:s3`, fills them in through Hilt, and only `app` depends on it.

## 2. Layers

```mermaid
flowchart TD
    APP["app: wires all with Hilt"] --> UI["UI: feature modules and core ui"]
    APP --> PLAYBACK["Playback: core playback"]
    APP --> DATA["Data: core data"]
    UI --> DOMAIN["Domain: core domain"]
    PLAYBACK --> DOMAIN
    DATA --> DOMAIN
    SOURCE["source modules: S3"] --> DOMAIN
    APP --> SOURCE
    DATA --> ROOM[("Room")]
    DATA --> STORE["MediaStore"]
    PLAYBACK --> EXO["ExoPlayer and session"]
```

| Layer | Holds | Knows about | Never knows about |
|---|---|---|---|
| UI (`feature:*`, `core:ui`) | Screens, ViewModels, UI state, shared composables | Domain models, repository and service interfaces | Room, DataStore, MediaStore, ExoPlayer, OkHttp, Media3 (but for the widget, below) |
| Domain (`core:domain`) | Models, interfaces of repositories and services, a few rules in plain Kotlin | Kotlin and coroutines only | Android, any library of the other layers |
| Data (`core:data`) | Repository implementations, Room, the MediaStore reader, the library scan, DataStore | Domain | UI, playback |
| Playback (`core:playback`) | The service, the session callback, the browse tree, the player, downloads and kept songs | Domain, Media3, OkHttp | UI, Room, `core:data` |

The dependency rule: every module points to the domain. The domain depends on no other module.

## 3. Modules

| Module | Type | Holds | May depend on |
|---|---|---|---|
| `app` | Android app | `Application`, the activity, the navigation graph, Hilt wiring, the bindings of the hooks | Every module |
| `feature:library` | Android library | Songs, albums, artists, folders, genres, playlists, favourites, history | `core:domain`, `core:ui` |
| `feature:radio` | Android library | Stations and the add station form. The app does not use it now | `core:domain`, `core:ui` |
| `feature:player` | Android library | The player tab, Up next, the full player, lyrics, car mode, the mini player | `core:domain`, `core:ui` |
| `feature:search` | Android library | Search screen | `core:domain`, `core:ui` |
| `feature:settings` | Android library | Settings, backup, downloads, statistics, sleep, open source licences | `core:domain`, `core:ui` |
| `feature:widget` | Android library | The home screen widget (Glance). Its buttons go to the playback session | `core:domain`, `core:ui`, and of Media3 only `media3-session` |
| `core:domain` | Kotlin JVM library | Models and interfaces | Nothing but Kotlin, coroutines and `javax.inject` |
| `core:data` | Android library | Repository implementations and every data source | `core:domain` |
| `core:playback` | Android library | `MediaLibraryService`, session callback, browse tree, audio processors, `PlaybackController` implementation | `core:domain` |
| `core:ui` | Android library | Theme, shared composables and the one builder of song row actions | `core:domain` |
| `core:testing` | Android library | Fakes of the domain interfaces, test rules, sample data | `core:domain` |
| `baselineprofile` | Android test module | Drives the shrunk release app from outside on a device: records its baseline profile, measures the cold start and a list scroll, and runs the release flow test | `app` (the app it installs) |
| `build-logic` | Included build | Convention plugins, so module build files stay a few lines long | - |
| `source:s3` | Android library | Songs from an S3 bucket: the S3 storage source, its saved connection and its setup screens. Only `app` depends on it | `core:domain`, `core:ui` |

Rules that follow from the table:

- A feature module never depends on another feature module. Features meet only in the navigation graph in `app`.
- A feature module never depends on `core:data` or `core:playback`. It gets its data through the interfaces and controls playback through `PlaybackController`, both from `core:domain`.
- A feature module does not declare Media3, Room or OkHttp. The widget is the one exception, for `media3-session`.
- `core:data` and `core:playback` never depend on each other. The playback service reads the library through the same domain interfaces as the UI.
- A build check fails when a module breaks this table, or when a module is not in it (rule A2 in `CONTRIBUTING.md`).

## 4. Folder structure

`<base>` is the base package: `com.siliconcircuits.tarangini`. A module keeps its code in `src/main/kotlin/<base>/` plus its path, and its tests in `src/test` under the same packages.

```text
app/src/
├── main/            TaranginiApp, MainActivity, navigation/, di/ (with HookModule, the bindings of the hooks)
└── debug/, release/ what differs by build type

core/domain/          <base>/core/domain/
├── model/           Song, Album, Artist, Playlist, PlaybackState and the other models
├── repository/      the repositories: library, settings, favourites, history, playlists, search, genres, stations, equalizer
├── library/         scan and watch of the library, lookups, addresses, letters, photos, lyrics
├── playback/        PlaybackController, PlaybackQueue, SleepTimer
├── storage/         StorageSource, StorageProvider, StorageSources, StorageAddress
├── hook/            CrashReporter, EqualizerBands, CrossfadeLength: hooks the app binds once
└── audio/, backup/, diagnostics/, download/, licence/, network/, playlist/, search/, station/, stats/, text/, theme/

core/data/            <base>/core/data/
├── local/           Room: database, entity/, dao/, migration/
├── mediastore/      what reads the phone only: the MediaStore query, the audio permission, folder names
├── scan/            the library scan: scanner, watcher, plan, filter, the audio file model, the song writer
├── storage/         the scan of the storage sources, artist photos
├── repository/      implementations of the domain interfaces
├── common/          small things several packages share
└── backup/, di/, diagnostics/, licence/, mapper/, playlist/, resume/, settings/, stats/, work/

core/playback/        <base>/core/playback/
├── service/         PlaybackService. It makes the parts and wires them
├── session/         session callback, caller check, session buttons, car play
├── browse/          browse tree, MediaId codec, car search
├── player/          ExoPlayer setup and the listeners that follow the player
├── source/          where every song is read from: the data source, playlist files, the address checks
├── storage/         reading a storage source
├── stream/          radio streams: titles, retry, next address, the tester
├── queue/           the whole queue and the window of it the player holds
├── controller/      PlaybackController implementation (MediaController)
├── mapper/          between domain models, player state and MediaItem
└── artwork/, audio/, card/, di/, diagnostics/, download/, kept/, lyrics/, network/, resume/, sleep/

core/ui/              <base>/core/ui/           theme/, component/, extension/, image/
core/testing/         <base>/core/testing/      fakes by topic, StorageSourceContract in storage/
feature/<name>/       <base>/feature/<name>/    one package per screen, navigation/ for the routes
source/s3/            <base>/source/s3/         the S3 source; cloud/ (code every cloud storage needs), setup/ (screens)
build-logic/convention/   the convention plugins and the build checks
```

Inside a feature, code is grouped by screen, not by type. There is no `viewmodels/` or `screens/` folder.

`SingleArtists`, a database migration, calls `artistNames` in `mediastore/`. That function only calls the parser in `scan/`. A migration is never edited, so it stays.

### Where a new storage source goes

A storage source is a place songs come from besides the phone, such as an S3 bucket.

1. Write it in a new module under `source/`, such as `source/webdav`, and add it to the module table above and to `ModuleRules.kt`. The code every cloud storage needs is in `source/s3/cloud`; move it to a module of its own when a second source needs it.
2. Implement `StorageSource` and `StorageProvider` from `core:domain/storage`, and add the provider to the Hilt set with `@IntoSet`.
3. Run it against `StorageSourceContract` in `core:testing`.
4. Put its setup screens in its own module and reach them through `core:ui/extension`. Add the module to the dependencies of `app`.

The scan (`core:data/storage`), the player (`core:playback/source` and `storage`) and downloads pick it up from the set. None of them changes.

## 5. How one screen works

```mermaid
flowchart LR
    SCREEN["Screen (composable)"] -->|"user action"| VM["ViewModel"]
    VM -->|"UI state (StateFlow)"| SCREEN
    VM --> UC["Use case"]
    UC --> REPO["Repository interface"]
    REPO --> IMPL["Repository in core data"]
    IMPL --> DB[("Room")]
    DB -->|"Flow"| IMPL
```

- Each screen has one immutable `UiState` and one ViewModel. The ViewModel exposes one `StateFlow<UiState>`.
- User actions go up as function calls on the ViewModel. One-off events (navigation, a snackbar) come down through a `Channel`.
- A screen file has a stateful entry composable that gets the ViewModel, and a stateless content composable that takes the state and callbacks. Previews and tests use the stateless one.
- A use case is one class with one public `operator fun invoke`. A ViewModel may call a repository interface directly when the use case would only pass the call through.
- Lists come from Room as `Flow` or as paged data. A screen never loads a whole table.

## 6. Playback

```mermaid
flowchart TD
    VM["ViewModels"] --> PC["PlaybackController (domain interface)"]
    PC --> MC["MediaController"]
    MC --> SESSION["MediaLibrarySession"]
    AUTO["Android Auto, Assistant"] --> SESSION
    SYS["Notification, lock screen, Bluetooth"] --> SESSION
    SESSION --> PLAYER["ExoPlayer"]
    SESSION --> TREE["Browse tree and search"]
    TREE --> REPO["Domain repository interfaces"]
    PLAYER --> HTTP["Shared OkHttp client"]
```

- `PlaybackService` owns the only ExoPlayer and the only `MediaLibrarySession` in the app.
- The phone UI is one more client of the session. A ViewModel sees `PlaybackController`: a `StateFlow` of the playback state and a few commands. It never sees Media3 types.
- The browse tree and the in-car search are built from the same repository interfaces as the phone screens, so both always show the same data.
- A media id is made and read only by the `MediaId` codec in `core:playback/browse`. An id that does not parse is refused.
- The session callback checks who is calling. Only this app, Android Auto, Assistant and the system may connect.
- Radio and local files use the same player. Streams use the Media3 OkHttp data source on the one shared OkHttp client.

## 7. Data

| Store | Used for | Rule |
|---|---|---|
| Room | Library index, favourites, playlists, history, saved stations, saved queue | The single source of truth. Schema JSON is exported and every version bump has a tested migration |
| MediaStore | Finding audio files | Read only by the scanner, which writes to Room. Nothing else queries MediaStore |
| Radio Browser API | Station directory (planned for v1.1, not built) | Will be called only from one place in `core:data`. Responses are untrusted input |
| DataStore | Settings | One instance per file, typed keys, key names never change |
| Memory cache of the picture loader | Artwork | At most 15% of the memory of the app. Nothing on disk while every picture comes from the phone (ADR 0015) |

Entities, DAOs and DTOs are `internal` to `core:data`. Mappers turn them into domain models at the repository edge.

## 8. Dependency injection

- Hilt everywhere. Constructor injection for all our own classes.
- Each `core` module has its own Hilt modules in its `di/` package. Bindings from interface to implementation live next to the implementation.
- Dispatchers are injected with qualifiers (`@IoDispatcher`), so tests control them.
- `HookModule` in the app binds `CrashReporter`, `EqualizerBands` and `CrossfadeLength` once each. A storage source module adds itself to the Hilt sets of `StorageProvider`, `SettingsExtension` and `CloudSetup`.

## 9. Testing

| What | How | Where |
|---|---|---|
| Use cases, mappers, parsers, codecs | Plain JVM unit tests with fakes from `core:testing` | `src/test` of the module |
| ViewModels | JVM tests with Turbine and the coroutine test dispatcher | `feature:*` `src/test` |
| DAOs and migrations | Robolectric or instrumented tests on an in-memory database | `core:data` |
| Radio Browser client | Recorded responses on a mock web server | `core:data` |
| Screens | Screenshot tests of the stateless content composable, 320dp wide | `feature:*` `src/test` |
| Playback and the browse tree | Media3 test utilities and fake repositories | `core:playback` |
| Main flows end to end | Instrumented test on an emulator in CI | `app` `src/androidTest` |
| Main flow on the shrunk release app | UI Automator test from outside, on an emulator in CI | `baselineprofile` (`ReleaseFlowTest`) |
| Cold start and list scroll | Macrobenchmark on the test phone; the baseline profile is recorded the same way | `baselineprofile` |

Fakes are preferred over mocks. A fake of each repository interface lives in `core:testing` and is shared by every module.

## 10. Why this shape

| Choice | Options looked at | Reason |
|---|---|---|
| `core:*` and `feature:*` modules | One module with packages; the first idea in the plan (`app`, `feature-*`, `playback`, `data`, `domain`) | It is the first idea with a `core/` and `feature/` folder split and three more modules (`core:ui`, `core:testing`, `feature:search`). The compiler enforces the layers, builds run in parallel, and a storage source module has a clean seam to plug into |
| Features depend only on `core:domain` and `core:ui` | Features depend on `core:data` | A screen cannot leak a Room entity or call Retrofit when it cannot see them |
| One `core:data` module | Separate `database`, `network`, `datastore` modules | No feature depends on `core:data`, so the extra split would protect nothing. Packages and `internal` are enough. Split it later if build time asks for it |
| `PlaybackController` interface in the domain | ViewModels hold a `MediaController` | ViewModels stay plain JVM classes with fast tests, and Media3 stays in one module |
| Domain as a plain Kotlin module | Domain as an Android library | It cannot import Android by accident, and its tests need no Android runtime |
