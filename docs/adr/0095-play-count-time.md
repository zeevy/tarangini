# ADR 0095: The person picks when a song counts as played

- Status: accepted, 21 Dec 2026.
- Rules: A9, P1.

## Context

Recent, Most played and Never played are made from the play history. A song counted once 20% of it was heard. People do not agree on what a real listen is, so the time is now a setting.

## Options

| Option | Trade-off |
|---|---|
| A list of fixed times and the full song (picked) | Easy to read and to pick. A share of the length is gone |
| Keep 20% as one more choice | Two kinds of values in one list, harder to explain |
| A free number | A slider or a text field for a value nobody needs to set exactly |

## Decisions

| Decision | Reason |
|---|---|
| 5, 10, 15, 20, 30 or 60 seconds, or the full song. 30 seconds for a new install and after the update | A clear listen that is not a skip |
| A song shorter than the picked time counts near its end | Else a short song could never count |
| "Near its end" is 2 seconds before it, or half of a very short song | The count runs in steps and the next song can start first, so the exact length is never reached |
| Only time with sound counts, in song time: at double speed the song is heard in half the time | A full song must count at every speed |
| The setting is read while the song plays | A change needs no restart |
| It is saved in the settings store and is part of a backup | As every other choice |

## What follows

- A jump forward still adds nothing, so with "Full song" a song that was jumped in does not count.
- A stream of unknown length uses the picked time, or 10 seconds with "Full song".
