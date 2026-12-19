# ADR 0081: Each artist once, with every song they are part of

- Status: accepted, 9 Dec 2026. Changes ADR 0013 (library repository) and ADR 0016 (library screens).
- Decision D124.

## Context

An artist was the whole artist tag of a song. "Hariprasad Chaurasia, Ravi Shankar" was an artist of its own, apart from "Ravi Shankar". In a library of about 4,400 songs, 2,514 of 3,763 artists were such joined names. The Artists list was long, and the page of an artist missed every song they sang with someone else.

## Decisions

- A song keeps its whole artist tag (`songs.artist_id`) for its rows, the player, the car and search texts. Nothing a person sees on a song changes.
- A new table `song_artists (song_id, artist_id)` links each song to the single artists of its tag, as `song_genres` does for genres. The key is both columns; the index `artist_id, song_id` finds the songs of an artist. Rows go with the song or the artist.
- `artistNames(tag)` divides a tag at ",", ";", the zero character of the newer tag format, and "feat.", "ft." and "featuring". "/" divides only when every part has at least 3 letters, so "AC/DC" stays one name. "&" and "and" never divide, as band names use them. At most 10 names per song, each cut to 100 characters, kept once by sort key. A tag with no name gives the empty artist ("Unknown artist").
- The scan writes the links with each song. Database version 6 adds the table and fills it from the artist name each song already has, so no file is read again. New single artists are added to `artists`; nothing that exists is changed.
- The Artists list, its letters, the songs and addresses of an artist and the artist search read through `song_artists`. The albums of an artist are the albums with a song of theirs, or whose album artist is them. The artist search keeps, of a tag with several artists, only those whose own name holds the words typed; a song with one artist keeps it, so a search by initials still finds it.
- The Artists tab is a list of full width cards (`ArtistCard`). A card shows a square tile with the first letters on the left and the name, the song count and the album count on the right. It has no picture: the cover of a film album shows the actors, not the singer. The tab has no letter rail, so the cards get the whole width; lists over 100 artists keep the letter headings.
- The car reads the same repository, so its Artists list divides the names too.
- "Go to artist" on a song and "More by" in the player use the song's whole tag. The songs and albums of an artist therefore also take the songs whose whole tag is that artist, so a duet opens a page with the songs of that pair.

## Consequences

- A tag written as "Shankar, Ravi" (family name first) is read as two artists. Such tags are rare in this library; a person can fix the tag.
- A word after a comma that is not a name ("Anoushka Shankar, sitar") becomes an artist of its own.
- A search for two names of a duet ("shaan sunidhi") finds the songs but no artist, as each single name must hold the words typed.
- Artist pictures, from a file in the folder or picked by the person, are left for later.
