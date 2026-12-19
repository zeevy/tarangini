# ADR 0069: Fade on pause and skip

- Status: accepted, 5 Dec 2026. Builds on ADR 0004 (playback service and session access) and ADR 0063 (crossfade hook).
- Decision D106.

## Context

A pause, a stop, Next and Previous cut the sound off at once. A short fade sounds much better, on the phone and in the car. Crossfade, which mixes the end of one song into the start of the next, is a premium feature with its own hook; this is a different and simpler thing: the volume goes down, the command runs, and the volume comes back.

## Decisions

| Decision | Options looked at | Why |
|---|---|---|
| `FadingPlayer` (`core:playback/player`), a `ForwardingPlayer` around the one ExoPlayer, is the player of the session, so every controller (phone, car, notification, Bluetooth) gets the fade. It moves the player volume in steps of 20 ms on a square curve | An audio processor. A fade in each controller | The volume of the player is applied at the sink at once and needs no new audio code; one place covers every caller |
| Pause and stop wait for the fade out; play fades in from silence; play during a fade out cancels the pause | Pause at once and fade only on play | A pause that fades is what was asked for |
| Next, Previous, a seek to another item: out over half the time, change, in over the other half | The whole time out and the whole time in | A skip then takes the fade time, not twice it |
| A new list (`setMediaItems`) starts at once and fades in; any other command during a fade runs the waiting command first | Defer the new list too | The queue loader adds the rest of a long list right after the first part, and that order must stay |
| A song that ends by itself goes on with no fade; headphones pulled or another app taking the sound pause at once | Fade every change | Gapless albums stay gapless, and the system asks the inner player for those pauses |
| `FadeSettings` (`core:domain`, `DefaultFadeSettings` on the settings DataStore, key `fade_ms`, 0 to 10,000 ms, default 2,000); Settings row "Fade time" with Off, 0.5, 1, 2, 3 and 5 seconds | A part of `SettingsRepository` | It has its own small interface, as the download setting has |

## Consequences

- During a fade out before a pause the play button still shows pause, because the player still plays; it changes when the pause happens.
- The fading player owns the volume: the sleep timer sets its volume through it (`DefaultSleepTimer.attach(player, volume)`), so the two fades never undo each other.
- Play during the fade of a stop keeps playing, as during the fade of a pause.
- A waiting song change is dropped when the song moved on by itself in the meantime (end of a song, `SkipSilentEnd`, `SkipUnplayableFile`), so it never skips two songs.
- A release stops any fade, and a waiting command does not run.
