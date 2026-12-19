# ADR 0089: Artist photos from a folder of the cloud storage

- Status: accepted, 15 Dec 2026.
- Decision D144.

## Context

The artist cards showed only the first letters. A photo is found faster (#328). The cover of an album is no help, because it often shows the actors of a film, not the singer.

## Decisions

- The person keeps the photos in the folder `Artists` at the top of the connected folder: `<artist name>.jpg`, and optionally `credits.json`, `{"<artist name>": {"author": "", "licence": "", "source": ""}}`.
- After a scan of a cloud storage, a job of its own copies them to `files/artist-photos/<source id>/`, so a slow copy holds up no scan. It reads a file again only when its size or time changed, and drops a copy that is gone. A storage that cannot be listed, or lists nothing at all (as a locked one does), keeps its copies. A failed photo never fails the scan.
- The index is saved after every 20 photos, and old copies are removed only after a full pass. A scan marks a listed storage as due and the mark goes after a full pass with no failed file. So a failed or stopped copy is tried again after the next scan, also when the storage is still fresh and its songs are not listed.
- A photo is used only when its file name, without `.jpg`, is exactly the artist name. It shows on the artist card, in the artist row of the search and on the artist screen, which also names the author and licence.
- The files are read only through `StorageSource`. The S3 source needed no change. The UI gets the photos from `ArtistPhotos` in `core:domain`, through `LocalArtistPhotos`.
- The name of a copy is made of a hash of the artist name, the size and the time. So a name from the storage is never a path on the phone, and a changed photo is not shown from the picture cache.
- Limits, since the files come from outside: a photo over 1 MB is left out, one storage gets at most 50 MB and 2,000 photos, `credits.json` over 1 MB is not read, and an author or licence is cut to 200 characters. A name with `/` or `\` is refused. Of two files for one artist, such as `Ravi.jpg` and `Ravi.JPG`, only the one with `.jpg` is read.
- The artist screen names the author and the licence on lines of their own. On a low screen (under 480 dp at the normal text size) its header scrolls away with the list.
- No database change. The copies are not part of the Android backup.

| Choice | Not chosen | Why |
|---|---|---|
| Photos from the person's own storage, copied to the phone | Look them up on the internet | That sends every artist name out and needs a picture service with its licence rules |
| Copies on the phone | Read a photo from the cloud when it is shown | The photos then work with no network |
| Copies in the app's files | Photos inside the app | The app would grow, and they would not be the person's own |

Not done: photos for songs of the phone alone, picking a photo inside the app, and the car screen. An artist whose name has a `/`, such as "AC/DC", cannot have a photo. A source that is no longer part of the app, or is disconnected, keeps its copies until the app is removed or another storage is connected in its place.
