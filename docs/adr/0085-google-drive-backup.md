# ADR 0085: Backup to the person's own Google Drive

- Status: replaced by [ADR 0086](0086-android-backup.md) on 12 Dec 2026. The Drive screen and its library are removed.
- Decision D132.

## Context

A person wants their playlists and settings in their own Google Drive. The file backup (ADR 0044) can already be saved there through the file picker, by hand.

## Decisions

| Decision | Options looked at | Why |
|---|---|---|
| The Drive API with the `drive.appdata` scope, one file `tarangini-backup.json` | Android Auto Backup; only the file picker | One tap to back up and to restore. The person cannot lose or damage the file by hand, and the app cannot read any other file. The scope is not restricted |
| `play-services-auth` in the premium module, each library named in the licence check of the build | A sign in through the browser | Google no longer allows the browser redirect for Android apps. The core build stays free of closed libraries |
| "Back up now" and "Restore" by hand | A backup that runs by itself | Simple first. A backup by itself needs a worker and a way to tell a failure |
| The token is asked for each time and never saved | Keep a refresh token | Play services keeps the sign in. The app holds no long lived key |

## Setup in the Google Cloud console

Without this the sign in is refused.

1. Make a project and switch on the Google Drive API.
2. Set up the consent screen: external, with the app name and a contact address, and the scope `.../auth/drive.appdata`.
3. Make an OAuth client of type Android for each signing key: package `com.siliconcircuits.tarangini` and the SHA-1 of the key (the debug key for test builds, the Play app signing key for the store build).
4. While the consent screen is in testing, add each Google account that may sign in as a test user.

## Consequences

- The Play build now holds Google's sign in library and its parts. They are not open source, so the open source licences screen does not list them.
- A new version of the library fails the licence check until its new versions are named.
