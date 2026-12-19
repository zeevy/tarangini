# Hooks

The domain and the shared UI define a few interfaces that another module fills in through Hilt. The code that uses a hook knows only the interface, so a new kind of storage or a new setting can be added in its own module with no change to the screens or the player.

| Hook | Package | Version in the app | How a module adds or changes it |
|---|---|---|---|
| `CrashReporter` | `core.domain.hook` | `NoCrashReporter` (`app/.../di`): sends nothing | Change the `@Binds` in `HookModule`. A reporter takes only the fixed names the interface allows |
| `EqualizerBands` | `core.domain.hook` | `FiveEqualizerBands` (`app/.../di`): 60 Hz to 14 kHz | Change the `@Binds` in `HookModule`, for example to ten bands. The presets follow any band count |
| `CrossfadeLength` | `core.domain.hook` | `NoCrossfade` (`app/.../di`): 0, no crossfade | Change the `@Binds` in `HookModule`. It gives the fade length in milliseconds and again on each change; the player does the fade (ADR 0063) |
| `StorageProvider` | `core.domain.storage` | `:source:s3` gives the S3 source. The set may be empty (`StorageModule` in `core:data`) | `@Provides @IntoSet`: the provider gives the `StorageSource` of each account of its kind. The app reads them through `StorageSources` |
| `SettingsExtension` | `core.ui.extension` | `:source:s3` gives the Cloud storage rows. The set may be empty (`ExtensionModule` in the app) | `@Binds @IntoSet`. Its `Rows()` are shown in Settings after the library rows, sorted by `order`. Use the shared rows of `core.ui.component` so they look like the others |
| `CloudSetup` | `core.ui.extension` | `:source:s3` gives the "Connect Amazon S3" button of the first screens | `@Binds @IntoSet` |

## One binding each

`CrashReporter`, `EqualizerBands` and `CrossfadeLength` each have one binding, in `HookModule` under `app/src/main/kotlin/.../di`. To change one, change that binding. Two bindings of one hook fail the Hilt step of the build, never at run time.

## A new storage source module

A new kind of storage goes in a module of its own under `source/`, such as `source/s3`. It depends only on `core:domain` and `core:ui`, like a feature, and only `app` depends on it. Add the module to `settings.gradle.kts`, to the list `sources` in `build-logic/convention/src/main/kotlin/ModuleRules.kt` and to the table in `docs/ARCHITECTURE.md`, then add `implementation(project(":source:<name>"))` to `app/build.gradle.kts`.

## A storage source

A source has an `id` that never changes (`[a-z0-9-]`, at most 32 characters) and a `name` to show. It lists one folder at a time with `list(folder)`, with the size and change time of each file, and opens a file from an offset with `open(path, ByteRange)`. `open` gives a `StorageFile` with the size of the whole file when the source knows it. A path is the source's own text; only the source that gave it reads it again. `list` throws an `IOException` when the folder cannot be read: the scan then keeps every song of the source as it is. A refusal for a known reason is a `StorageException` with a `StorageProblem`: `SIGN_IN_NEEDED` (wrong or expired key), `NOT_ALLOWED` (the key may not read this) or `LIMIT` (too many requests). Only a sure answer of the storage may give a problem: a bare refusal from a proxy is a plain `IOException`. The player does not try the first two again and shows a text; it skips a `NOT_ALLOWED` file and stops on `SIGN_IN_NEEDED`. A source that holds songs but cannot read them now throws and never lists nothing. Settings shows the problem on the card of the source until the next good listing. Plain no network stays a plain `IOException`. `parentOf(path)` gives the folder that holds a path; the default cuts at the last `/`, so a source whose paths are ids must give its own. The app gets sources from a `StorageProvider`, one for each kind of storage. Its `sources()` gives the sources as they are now, so an account added while the app runs is found. It is asked often and must not block. A source with the id `local` or an id of the wrong form is left out, and of two with one id the first is kept. Add the provider to the set:

```kotlin
@Module
@InstallIn(SingletonComponent::class)
internal object CloudStorageModule {
    @Provides
    @IntoSet
    fun webDavStorage(source: WebDavStorageSource): StorageProvider = StorageProvider { listOf(source) }
}
```

Rules for a source: HTTPS only, credentials encrypted with the Android Keystore and never logged, read only scopes. A source must not put keys or signed addresses in the message of an exception, because the player may log it. `open` blocks and is called on a background thread; `list` must not block the caller. Once a provider gives a source its songs join the library at the next scan, play through the one player and can be downloaded, with nothing more from the source module. A source may also give `listAll()`: every file under the top in one flat read, with the same paths `list` gives. The scan then makes few requests instead of one per folder. Return null when the list would be partial, and the scan walks folder by folder. Every source has a test that extends `StorageSourceContract` from `core:testing`, which checks these rules. `S3StorageSource` in `source/s3` is the one source today. See ADR 0049, ADR 0064, ADR 0065, ADR 0092 and ADR 0093.

## Rules for every hook

- A hook takes and gives only types of `core:domain`, so the code that uses it never sees a class of the module that fills it in.
- Every hook has a test of the version the app ships.
- Every feature is free. No hook may lock a feature behind a payment.
