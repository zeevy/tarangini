# S3 storage source

The module `:source:s3` plays songs from the person's own S3 bucket: Amazon S3, or another S3 service over HTTPS. It plugs into the app only through the hooks in [docs/HOOKS.md](../../docs/HOOKS.md). Only `app` depends on it, and it uses only `:core:domain` and `:core:ui`.

## What is here

| Part | What it does |
|---|---|
| `S3Module` | Adds the S3 source to the `StorageProvider` set, the Cloud storage rows to Settings and the "Connect Amazon S3" button to the first screens |
| `S3Io` | The dispatcher for network and file work |
| `cloud/` | What every cloud storage needs, with no name of one kind in it: `Sealer` and `KeystoreSealer` (AES-GCM under an Android Keystore key; each kind gives its own alias, which never changes), `SourceRefresh` (scan after a connection is added; drop the kept songs and scan after one is removed) and `ConnectedCard` (the Settings rows of a connected storage) |
| `S3StorageSource` and the files next to it | `S3StorageSource` lists one folder at a time with ListObjectsV2 and reads a file with a range GET, signed by `SigV4Signer`. `S3Client` turns an error answer into a `StorageException` by its `Code` only. `S3Connections` keeps the one connection in `s3_connection.properties` of the no backup folder, with the secret key sealed under the Keystore alias `tarangini_s3`. `S3RegionFinder` finds the region of an AWS bucket with one HEAD request |
| `setup/` | The screens: `S3SettingsActivity` is the 3 step setup (Bucket, Key, Test), opened from the Cloud storage page of Settings; `S3SettingsExtension` gives the rows of that page; `S3CloudSetup` is the button of the first screens |

The file name, its keys and the Keystore alias never change, or an installed app loses its saved connection.

## Build and test

From the root of the repo:

| Task | Command |
|---|---|
| The tests of this module | `./gradlew :source:s3:testDebugUnitTest` |
| Style and code rules | `./gradlew :source:s3:ktlintCheck :source:s3:detekt` |

## Rules

- HTTPS only. No secret in a log line, an error text or a crash report. A key for S3 should be able to read one bucket and nothing else.
- Use the one OkHttp client of the app; never build another.
- A new source has a test that extends `StorageSourceContract` from `core:testing`, as `S3StorageSourceContractTest` does.
