# ADR 0080: Only a window of a long queue in the player

- Status: accepted, 7 Dec 2026. Changes ADR 0006 (queue) and ADR 0078 (shuffle in the player).
- Decision D123.

## Context

Every song of the queue was a full item inside ExoPlayer: a media source, a masking source, two event dispatchers and a timeline window. A heap dump with 2,021 songs queued showed about 2 KB per song in the player, so a queue of a library of 16,000 songs held 30 to 40 MB for as long as the service ran. The media session also sent that whole timeline to every controller, so the phone UI and the car each held another copy.

The phone UI and the playback service run in the same process.

## Decisions

- `QueueWindow` (`core:playback/queue`) holds the whole queue: one `QueueEntry` per place, with its item, in list order. The player holds a window of at most 500 entries around the song that plays: up to 200 before it and up to 300 after it, in the order they play.
- When the song that plays comes within 50 places of an edge of the window, the window is moved. The far end is removed and the near end is filled, in one step on the main thread. The places before the current song and those after it are compared apart: what the old and the new window have at the start and at the end stays, and only the part between is changed, so the song that plays is never touched. Items that stay in the window are not touched, so the next song keeps its buffer and gapless playback and the crossfade are not cut. A queue of 500 songs or fewer is in the player whole, as before.
- These window steps go to ExoPlayer directly, under `FadingPlayer`, so they never start or end a fade.
- `QueueWindow` is a `ForwardingPlayer` and the player of the session sits on it (`LikeGesturePlayer` wraps it, and it wraps `FadingPlayer`). The car, the notification, a Bluetooth device and Media3 itself see the window as the queue. Their queue changes (a new list from the car, a resumption, items set, added, removed or moved) arrive at `QueueWindow` in places of the window, and it changes the whole queue from them.
- The phone UI does not change the queue through the media controller any more. `SessionPlaybackQueue` and `SessionPlaybackController` reach the queue through `QueueWindowLink` (a singleton the service fills and empties), after the controller is connected, and use places of the whole queue. `QueueCommands` holds these commands: a new list, play next, add to end, move, remove, play a place, clear and keep only the current song. A new list gives up the loads that still run; songs added wait for the loads asked for before them. `PlaybackState.queue`, `currentIndex` and `playOrder` come from the whole queue (`QueueReader` reads it again only after it changed); everything else, the source too, still comes from the media controller.
- Shuffle is kept by `QueueWindow`, over the whole queue: with shuffle on it holds a play order that starts at the song that played when shuffle was turned on or the list started, with the others in a random order after it. New songs go to random places after the first one. The window holds the songs in that order and ExoPlayer gets an unshuffled shuffle order, so its shuffle flag (which the car and the notification show) changes nothing it plays. `ShuffleFromCurrent` and `CurrentFirstShuffleOrder` are gone.
- Repeat all with a queue longer than the window: the window goes on past the last song with the first ones, so the player never meets its own end. Repeat one and no repeat are left to the player.
- A list from the phone comes with media addresses only. The texts (title, artist, album) of the first window are read before it goes into the player, the rest is read in parts of 500 after the first song plays. An entry that comes into the window before its texts were read gets them when they arrive.
- The resume store keeps the whole queue and the place in it, as before. The saved place is the place in the whole queue.

## Consequences

- The player and every controller hold at most 500 items for any length of queue. Up next still shows the whole queue.
- A tap in Up next on a song outside the window first reads its texts when they are missing, then puts it into the player right after the current one, so the change fades as any other; the window then moves around it. A second such tap during the fade swaps the waiting song.
- A controller that takes out the whole window takes out only those songs: the queue goes on from the next song in the play order.
- With shuffle on, play next puts the songs right after the current one in the play order, and add to end gives them random places after it.
- The radio code (`StreamFailover`, `StationTitles`) changes the current item of ExoPlayer straight away, so the whole queue keeps the item it had. Radio is out of development (D48); this has to be looked at when it comes back.
- The car's queue view shows the 500 songs around the current one, not the whole list.
- Queue changes from the phone no longer travel through the session as Media3 commands. A change of how the phone UI reaches the queue must go through `QueueWindowLink`.
- A song that is removed from the queue while it is far outside the window costs no player work at all.
- The head unit check of rule P8 (a long list from the car, Next, Previous, shuffle and repeat in the car) is my run on a head unit.
