# ADR 0088: Edit a playlist on its own screen, and move songs with shuffle on

- Status: accepted, 15 Dec 2026.
- Decisions D141, D142 and D143.

## Context

A saved playlist could only move one song at a time, from its menu, and removing many songs was slow (#331). The song menu said the album and the artist twice and was longer than the screen (#332). In Up next, rows could not be moved while shuffle was on.

## Decisions

- The playlist screen has an Edit button. The edit screen holds its own copy of the list and writes nothing before Save. Back with changes asks first.
- Save is one call, `PlaylistRepository.edit`, and one transaction. It takes the new order and the removed places. A place it does not name stays where it is, so a song added meanwhile stays at the end and a song whose file is gone keeps its place.
- Up next and the edit screen share one drag code in `core:ui` (`ReorderState`). A row held at the top or bottom edge scrolls the list.
- With shuffle on, a move in Up next changes the order of play only (`QueueEntries.move`). The app keeps the shuffle order itself, over the whole queue, so no shuffle order is set on ExoPlayer.
- The song menu shows the title and the artist only. "Go to album" and "Go to artist" have one line. The four Move lines are gone from the playlist song menu.

| Choice | Not chosen | Why |
|---|---|---|
| A screen with its own copy and Save | Edit mode inside the playlist screen | The paged list, the ticks and the drag would share one screen and one state |
| Save at the end | Save every move at once | A slip of the finger would change the playlist |

Not done: editing other lists, such as albums or favourites, and undo after Save.

The edits live in memory only. If Android ends the app before Save, they are lost.
