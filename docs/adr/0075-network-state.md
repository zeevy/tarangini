# ADR 0075: Network state

- Status: accepted, 5 Dec 2026. Builds on ADR 0073 (covers for storage songs) and ADR 0064 (songs from a storage source).
- Decision D113.

## Context

The Library has an offline strip: a cloud song that is not downloaded cannot play without a network. The cover reads of cloud songs also skip the network when the phone is offline. Both need to know if a network is up.

The cover code had its own check (`ConnectivityOnline`). Without the permission ACCESS_NETWORK_STATE, Android refuses the call and the check answered "online" every time, so the strip could never show.

## Decisions

| Decision | Options looked at | Reason |
|---|---|---|
| The app asks for ACCESS_NETWORK_STATE, in the manifest of `core:playback`, where the network code is | Leave it out and treat the phone as always online | It is a normal permission. Android gives it at install with no prompt. It reads no data of the person, only whether a network is up |
| `NetworkState` in `core:domain` has `isOnline()` and `changes()` (a `Flow<Boolean>` that gives the state now, then each change, with no duplicates). `ConnectivityNetworkState` in `core:playback/network` implements it with a default network callback and is bound by `NetworkModule`. `FakeNetworkState` is in `core:testing` | A check inside each screen | One source for the strip and the cover reads, and a fake for tests |
| `Online` of the cover code stays as a small interface and is now made from `NetworkState::isOnline`. `ConnectivityOnline` is removed | Keep two checks | One place that reads the connectivity service |
| `OfflineViewModel` in `feature:library` gives `offline` to `LibraryContent`, which shows `OfflineBanner` | Add a parameter to `LibraryViewModel` | `LibraryViewModel` is at the limit of constructor parameters |
| If Android still refuses the call, the answer is "online" | Answer "offline" | A false offline notice is worse than no notice. A read that fails shows its own error |

## Consequences

- `ManifestPermissionsTest` guards file access only. It also checks that the network state permission is asked, because the strip depends on it.
- The notice says only that cloud songs that are not downloaded cannot play. The dimmed rows and the "5 of 8 songs can play" line of the design are not built, because the Library does not yet know which songs are downloaded.
