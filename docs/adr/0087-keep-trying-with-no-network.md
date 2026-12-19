# ADR 0087: Keep trying with no network, and never lock the controls

- Status: accepted, 14 Dec 2026.
- Decision D134.

## Context

On a road with no network a cloud song ended in "Cannot reach this song. Check the network". Next, Previous and Play then did nothing, on the car and on the phone. A cloud song got only the three quick tries Media3 gives a file. The error text was set on the media session with `setPlaybackException`, and Media3 then removes every play, pause and seek command from every caller (#321).

## Decisions

- A cloud file is tried with no time limit, after 1, 2, 4 and then 5 seconds (`StreamRetryPolicy`). The player shows loading, and Next and Previous work. A file that is gone or past the size limit is not tried again.
- Long loading is not reported as a stuck player (`createPlayer`).
- The readable error text comes from `ReadableErrorPlayer.getPlayerError`, a wrapper around the session player. The session never gets an error for a failed song.
- After any error, a seek also prepares the player (`SkipUnplayableFile`).

| Choice | Not chosen | Why |
|---|---|---|
| Keep loading the same song | Skip to the next song when the network drops | With no network it would walk through the whole queue |
| No time limit | A limit of some minutes, as for a stream | A stretch of road with no network has no known length |
| Text from the player | `setPlaybackException`, then give the commands back | The car keeps its own list of commands for that state |

A source that refuses a request for another reason than the network, such as a wrong key, also keeps loading. Next and Previous work during it.
