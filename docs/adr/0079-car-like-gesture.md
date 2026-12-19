# ADR 0079: Like a song in the car without looking

- Status: accepted, 7 Dec 2026. Builds on ADR 0030 (favourites) and ADR 0040 (session buttons).
- Decision D122.

## Context

The car shows a heart next to the player buttons, but a driver should not look for it on the screen. The keys a driver can find without looking are the ones on the wheel and the dash: Previous, pause and play, and mute. I want a short press pattern on those keys that likes the song that plays.

The phone does not see every key. Previous and pause reach the session. The mute key of many cars mutes only the car's own amplifier and the phone plays on, so nothing reaches the app. Other cars send a pause, or take the sound for a moment as a phone call does.

## Decisions

- The gesture is: a seek back to the start of the song that plays (under 1 second, the same song), then quiet, then sound again, all within 10 seconds of the seek. Previous does that seek when the song has played for more than 3 seconds.
- Quiet is what the phone sees: a pause, or the sound taken for a moment (playback suppressed), as by a call or a car that takes the sound when its mute key is pressed. Waiting for data is not quiet, because the player waits for a moment after every seek. The volume of the player is not used, because the fades of `FadingPlayer` move it. The phone volume is not used either: the player does not report it, and a car does not change it.
- Pause and play are taken from the commands that reach the session player, not from the events of the inner player. `FadingPlayer` waits for its fade before it pauses, and a play during the fade cancels the pause, so a quick pause and play never shows in the events. `LikeGesturePlayer` wraps `FadingPlayer` and is the player of the session.
- A song that is already quiet at the seek does not start the gesture. A song change ends it. One gesture adds one favourite.
- The gesture only adds. A song that is already a favourite stays one, with its first date. It never removes a favourite: a gesture done by mistake costs nothing more than a heart to take off.
- It counts only while Android Auto (package `com.google.android.projection.gearhead`, proven as a `CallerAccess.CAR` caller) is connected to the session, checked at the seek and again when the sound comes back. The Google app is a car caller too, but it also connects on the phone alone, so it does not count. On the phone the same keys keep their plain meaning.
- `LikeGesture` holds the rule with no Android in it, so it is tested with a clock of its own. `LikeGesturePlayer` feeds it, and `FavouriteButton.add` saves the song. There is no setting for it.

## Consequences

- A driver likes a song with Previous, pause, play. The heart of the car fills, which says it worked.
- In a car whose mute key the phone cannot see, mute and unmute do nothing; pause and play always work.
- Restarting a song and pausing it for a short moment in the car adds it to the favourites. So does a call of under 10 seconds right after Previous, or a seek to the start on the phone while the car is connected. These are rare, and the result is easy to undo.
- The head unit check is row 163 of `docs/MANUAL-TESTS.md`.
