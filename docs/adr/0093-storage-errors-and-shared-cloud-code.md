# ADR 0093: Storage errors, the folder of a path and shared cloud code

- Status: accepted, 18 Dec 2026. Builds on ADR 0064 (songs from a storage source), ADR 0087 (keep trying with no network) and ADR 0092 (storage source registry).
- Decision D152.

## Context

A storage source could only say "file gone" or "cannot be read now". A wrong S3 key looked like no network: the player tried again for ever and nothing told the person. The cover lookup cut a path at `/`, though a path is private to its source. The S3 package also held code that every cloud source needs.

## Decisions

| Decision | Options looked at | Reason |
|---|---|---|
| `StorageException(problem, message, cause)` in `core:domain/storage`, an `IOException` with a `StorageProblem`: `SIGN_IN_NEEDED`, `NOT_ALLOWED`, `LIMIT`. A plain `IOException` stays "cannot be read now" | A sealed result type from `list` and `open` | Old code that catches an `IOException` still keeps the songs. `open` gives a stream that can fail later anyway, so a result type would not cover every failure. Offline has no kind, as nothing would read it |
| S3 decides by the `Code` of an error answer only: a wrong or expired key (`InvalidAccessKeyId`, `SignatureDoesNotMatch`, `ExpiredToken`, `InvalidToken`, `TokenRefreshRequired`) is `SIGN_IN_NEEDED`, `AccessDenied`, `AllAccessDisabled` and `AccountProblem` are `NOT_ALLOWED`, `SlowDown` is `LIMIT`. Any other answer, also a bare 401 or 403, is a plain failure that is tried again. The message has only the HTTP status | Decide by the HTTP status | A proxy or the login page of a Wi-Fi can send a 401 or 403 with no S3 code; that is no proof the key is wrong. An answer of S3 can echo the key id or the signed request, so its text is never shown. The setup test still calls a bare 401 or 403 a refused key, as it asks S3 straight after the person typed the key |
| `StorageDataSource` gives the player the codes `ERROR_CODE_SIGN_IN_NEEDED` and `ERROR_CODE_NOT_ALLOWED` (in the custom range of Media3). `StreamRetryPolicy` does not try them again. `LIMIT` and plain failures keep the endless tries of ADR 0087 | Retry every failure of a cloud song | Waiting does not mend a wrong key. The car and the phone show a text of their own (`PlaybackError.SIGN_IN_NEEDED`, `NOT_ALLOWED`). The text goes through `ReadableErrorPlayer`, never `setPlaybackException`, so Next and Previous still work |
| `SkipUnplayableFile` stops on `SIGN_IN_NEEDED` and skips on `NOT_ALLOWED`. With nothing left to skip to, the error stays and the car reads its text | Stop on both, or skip on both | A wrong key fails every song of the source the same way. A key may read one folder and not another, so the next song may play. The skip stops after one round of the queue |
| While premium is locked, the S3 source with a saved connection fails its listing with an `IOException`. It lists nothing only when no connection is saved | List nothing while locked | An empty list marks every song of the bucket as gone. A lapsed subscription must not cost the favourites and playlist places |
| The scan keeps the songs of a refused source as before, and saves its problem with its scan state (`cloud_scan_problem_<id>`). The next good listing clears it. No network leaves it as it is. `SourceStats.problem` carries it to Settings, where `StorageProblemRow` shows "Sign in again", "Access denied" or "Too many requests" on the card of the source | A notification | The person sees it where the connection is fixed. A notification for a scan that runs by itself would nag |
| `StorageSource.parentOf(path)`: the folder that holds a path. The default is the part before the last `/`, or the top. `StorageCovers` uses it | Keep cutting at `/` in the cover lookup | A source whose paths are ids can answer for itself |
| `StorageSourceContract` in `core:testing`, an abstract test run for the fake, the debug folder and S3: folders first then by name, a range read, `FileNotFoundException` for a gone file, a failure and never an empty list when the storage cannot be read, and `parentOf` of a listed file gives a folder that lists it | A test of each rule in each source | A new source gets every rule by extending one class. The debug folder now fails when its folder is not there, and S3 sorts its listing, which both broke a rule before |

## Shared cloud code

| Decision | Options looked at | Reason |
|---|---|---|
| `premium/cloud/` holds what every cloud source needs: `Sealer` and `KeystoreSealer`, `SourceRefresh` (`added()`, `removed(sourceId)`) and `ConnectedCard` with its remove dialog. They take names and ids and never name one kind | Keep them in `premium/s3/` until a second kind comes | The next kind would copy them, or import S3 code for them |
| `KeystoreSealer` takes its Keystore alias. The S3 binding gives `tarangini_s3`, and the file `s3_connection.properties` keeps its name and keys | A new alias under `cloud` | A new alias could not open the secret that is saved, and every person would have to set up S3 again |
| The screens and the view model of S3 move to `premium/s3/setup/`. `PremiumIo` gets its own file | One flat `s3/` package | The client and the source no longer sit next to Compose code |
| No general store of accounts | A store for every kind of account | There is one kind of account today |

## Results

- A wrong key shows a text on the phone and in the car and is not tried again. Settings says "Sign in again" after the next scan.
- The rules for a new source are the contract test. `docs/HOOKS.md` names it.
- A missing debug folder now fails its listing, so its songs are kept as for a cloud with no network.
- An existing S3 connection still opens: the file, its keys and the Keystore alias are the same.
