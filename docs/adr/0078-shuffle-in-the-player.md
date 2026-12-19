# ADR 0078: Shuffle in the player, no reload of the same list

- Status: accepted, 6 Dec 2026. Changes ADR 0006 (queue) and ADR 0019 (now playing and the queue). Changed by ADR 0080: shuffle is kept over the whole queue by `QueueWindow`, and `ShuffleFromCurrent` and `CurrentFirstShuffleOrder` are gone. The rest stands.
- Decision D121.

## Context

With a library of 15,957 songs on a Pixel 6a, 13% of frames were late and the slowest 10% took 250 to 450 ms on the main thread. Three things caused it:

- A tap on a song of a list loaded the whole list into the player again, in parts, also when the queue already was that list.
- Shuffle read the whole list, shuffled it in memory and loaded it as a new queue, with the shuffle mode of the player off.
- The phone side rebuilt the whole queue state on every song change, and worked out the shuffle order on every player event.

## Decisions

- When the queue already is the asked list (same ids in the same order, same source) and no load runs, a tap only moves the player to the song. Nothing is loaded.
- Shuffle keeps the list in its own order. It turns on the shuffle mode of the player and starts at a random song (`PlaybackController.playShuffled`). The shuffle mode stays on after that, like the Shuffle key, until it is turned off. A Play button plays the list in its order and turns shuffle off; a tap on one song leaves it as it is.
- The player plays a shuffled queue from the first place of its shuffle order to the last. So the order always starts at the song that plays: `CurrentFirstShuffleOrder` with `ShuffleFromCurrent` in the playback service makes a new order each time shuffle is turned on or a new list starts, and puts songs added later (the rest of a long list, loaded in parts) after the first place, never before it. Each Shuffle press makes a new order.
- The phone side reads the whole queue only after a timeline change. A song change or new tags read only the old and the new current items again. The shuffle order is read again only after a timeline or shuffle change. Up next keeps its count and time left until the queue state changes.

## Consequences

- A tap on a song of a long list and a second Shuffle press cost one seek, not a reload of thousands of items.
- After one Shuffle press, taps on songs in other lists and in the car also play shuffled until shuffle is turned off or a Play button is used. This is the Shuffle key the user sees, and it shows its state by colour (D119).
- Songs added by hand while shuffle is on go to a random place after the first place of the order, so one may come after the song that plays now is far down the order. This is the same as Media3 does on its own.
