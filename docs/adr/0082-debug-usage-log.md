# ADR 0082: A usage log in the debug build

- Status: accepted, 10 Dec 2026.
- Decision D127.

## Context

Voice play in the car depends on what the Assistant hears and where it sends the request. A desktop head unit run shows some of it, but a real drive shows more: other voices, other names, other apps on the phone. I test the debug build in my own car and need to see afterwards what each request sent, what the app answered and what the player did.

## Decisions

- `UsageLog` in `core:domain/diagnostics` takes an event name and a few named values. Callers get one `UsageLog`; it hands each event to every `UsageLogWriter` of a Hilt set (`UsageLogModule` in `core:data`). The set is empty unless a build adds a writer, and then `isOn` is false and nothing is kept.
- Only the debug build adds a writer: `FileUsageLog` in `app/src/debug`. One JSON line per event in `files/usage-log/usage-<date>.jsonl`, written in order on one background thread. A value is cut to 300 characters, a day stops at 10 MB and files older than 14 days are removed.
- `LoggedSessionCallback` (`core:playback/diagnostics`) wraps the session callback only when the log is on. It logs each caller call and its answer: connect and disconnect, player commands, opened car lists, car searches and their results, queue requests (with the spoken text and focus) and their songs or error, resumption and custom buttons. `UsageListener` logs play and pause with the reason, song changes with the reason, and player errors. `CarSearch` logs the closest name it used.
- The log is read with adb: the debug build lets `run-as` read the app's files.

| Choice | Not chosen | Why |
|---|---|---|
| A file in the app's own storage, read with adb | Upload to a server. Logcat only | No server of ours. Logcat is lost after a restart and has the whole phone in it |
| Debug build only, through an empty writer set in release | A setting in the release app | The log holds the spoken words; the release build keeps nothing of them |
| A wrapper around the session callback | Calls inside `PlaybackSessionCallback` | The callback is at the limit of functions, and the release path stays the same code as before |

## What follows

- The log has the spoken words, song titles and caller package names, and nothing else: no file path, no address of a cloud file, no secret.
- Pull one day: `adb exec-out run-as com.siliconcircuits.tarangini cat files/usage-log/usage-2026-12-10.jsonl > usage.jsonl`. The steps are in `docs/ANDROID-AUTO.md`.
