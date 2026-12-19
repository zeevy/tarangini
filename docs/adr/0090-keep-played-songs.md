# ADR 0090: Keep a cloud song heard to its end

- Status: accepted, 15 Dec 2026.
- Decision D145.

## Context

A song heard to the end is likely to be played again (#329). Keeping it saves the download, and the song then plays with no network.

## Decisions

- What streaming reads of a cloud song is also written to a second Media3 cache, `noBackupFilesDir/played`, apart from the downloads. The player reads the download first, then this cache, then the storage source.
- A copy stays when both are true at the end of the song or a skip: at least 90% of its length was heard, and the whole file is in the cache. A part that a seek jumped over was not heard, and a part heard twice counts once. A kept copy stays also when the song is skipped later.
- A kept copy has the mark `custom_kept` in the cache metadata. Every other entry is removed after a play ends, except that of the current and the next song and one a load has open. So a crash in the middle of a song leaves nothing for long: the service also removes such entries when it starts.
- The cache key is the media address with the size and the change time of the file from the library. A changed file gets a new key after the next scan, and the old copy is removed. When the storage tells another size than the one in the key, the entry is dropped and nothing more is written under that key.
- A play can end while its load is still open, as after a skip. The copy is then looked at again when the load closes. A skip interrupts the thread of the load, so the interrupt is held back while the rest of the file is read.
- At a cold start the load thread waits for the first value of the setting, at most 2 seconds.
- A failure of the cache, the disk or the database in this work is caught and reported by its class name. The app goes on.
- An MP3 reader stops before the tag at the end of a file. So at close, a rest of at most 256 KB is read into the cache from the request that is already open.
- A write that fails, such as on a full phone, stops the copy. The music goes on.
- The limit is 1 GB. Over it, the songs with the fewest plays go first, and among equals the one played longest ago. The play history gives both. The current and the next song and a copy a load has open are never taken, so the size can be over the limit until the next play ends.
- A download is never counted or removed here. A downloaded song is not copied, and a finished download removes the kept copy.
- Settings has the switch "Keep played songs", on by default and in the backup, and "Remove played songs" with the space used, both in the Downloads group. The kept songs watch the setting, so switching off removes the copies, also when a restored backup switches it off. Removing the S3 connection removes its copies.
- No database change.

| Choice | Not chosen | Why |
|---|---|---|
| Keep what streaming reads | Download the song again after it ended | That pays for the same bytes twice |
| Keep only songs that were heard | Keep all that streams and drop the oldest | Skipped songs would push out songs the person likes |
| A cache of its own | Add the songs to the downloads | The person's downloads are theirs. They must not be removed to make room |
| Heard by places in the song | Count the seconds of sound | A part heard twice would count for a part never heard |

## Limits

- A changed file plays from its old copy until a scan sees the change. A file of the same size that replaces a partly copied one is not seen before that scan.
- A song is not kept when a seek left a part unread, when the player read ahead less than the whole file before a skip, or when the file has more than 256 KB after its sound, such as a large tag with a picture.
- A play ends when another song starts or the queue ends. A song paused near its end and then closed with the app is not kept, and what was heard before is not added to what is heard after.
- A file with less sound than it states (the app moves on after 3 seconds of silence) is not kept when that is under 90% of the stated length.
- Songs are not kept ahead of play, the limit cannot be changed, and songs of the phone are not copied.
