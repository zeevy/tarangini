# ADR 0086: Android's own backup

- Status: accepted, 12 Dec 2026. Replaces ADR 0085, and the line of ADR 0039 that kept Android backup off.
- Decision D133.

## Context

A person wants their playlists and settings kept in their own Google account. The Drive API needs a Google Cloud project, a consent screen and an OAuth client. Android's own backup needs none of them.

## Decisions

| Decision | Options looked at | Why |
|---|---|---|
| Android backup on, and only the file `files/phone-backup/backup.json` is included | The Drive API (ADR 0085); back up the whole database and settings | No setup and no library. The database names songs by numbers of one phone, and it holds cloud storage keys that another phone cannot read |
| The app writes the file after each scan and when a screen is left | A `BackupAgent` that writes it when Android asks | During a backup Android starts the app without its own `Application`, so nothing can be read through it |
| A copy that Android put back is restored once, after the first scan that finds songs, and adds to what is there | Ask the person first | It is their own data, put back by a system they switched on |
| A second file that is never copied says the copy was written by this install | Compare times | A new install must not write an empty backup over the good one before it restored it |
| "Share the backup" next to "Back up to a file" | Only the file picker | Sends the file by mail or to an app that has no folder in the file picker |

## Consequences

- Android decides when to back up, about once a day on Wi-Fi while the phone charges. There is no "back up now" for it; the file backup is for that.
- It restores only when the app is installed again or the phone is new.
- Music can arrive after the app on a new phone. What the copy names and the phone does not have yet waits: it stays in every new copy and is added when the file shows up. A playlist the person deleted meanwhile is not made again.
- Cloud storage keys and downloads are not copied.
