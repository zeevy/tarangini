# Manual tests

Checks that need a real phone, a real accessory or a person listening. Automated tests cannot do them. Run the list of an area before a release, and after a change to that area.

For every check: start a song first, unless the steps say something else. "Pass" means what the "Expected" column says, with no crash.

## Playback: audio focus, headphones and media buttons

Run on a real phone with a SIM. The emulator can do checks 1, 8 and 9 only, with a simulated call and media keys sent by the system.

| No. | Steps | Expected |
|---|---|---|
| 1 | Play a song. Get a phone call and answer it. End the call | The song pauses when the call is answered, or already when the phone rings. It goes on by itself after the call, from the same place |
| 2 | Play a song. Get a phone call and reject it | The song goes on after the ringing stops |
| 3 | Play a song. Start navigation in a maps app and wait for a spoken turn | The song gets quieter while the voice speaks and comes back to full volume after it. It does not pause |
| 4 | Play a song. Start a video or music in another app | The song pauses. It does not start again by itself when the other app stops |
| 5 | Play a song. Let an alarm or a timer ring and dismiss it | The song pauses or gets quieter while it rings and goes on after it |
| 6 | Play a song with wired headphones. Pull the plug out | The song pauses at once. No sound comes from the speaker. It stays paused until play is pressed |
| 7 | Play a song on a Bluetooth headset or speaker. Switch the Bluetooth device off | Same as check 6 |
| 8 | With the screen off, press the button on a wired headset: once, then twice quickly, then three times quickly | Once: pause, and play again on the next press. Twice: next song. Three times: previous song or the start of this one |
| 9 | With the screen off, press play, pause, next and previous on a Bluetooth headset or a car stereo | Each button does what it says |
| 10 | Play a song, switch the screen off and leave the phone for 10 minutes | The song and the songs after it keep playing with no gap or stop |
| 11 | Pause a song. Plug headphones in, or connect a Bluetooth device | Nothing starts to play by itself |

## Playback: queue

Run on a real phone with a large library. Until the library is built, the list is made by a trial build that repeats the same files.

| No. | Steps | Expected |
|---|---|---|
| 12 | Play all songs of a library of 20,000 songs, starting in the middle. Measure the time from the tap to the first sound | Under 1 second |
| 13 | While a song plays, move items in the queue, also the current one, and remove items that are not the current one | The song goes on with no gap |
| 14 | With 20,000 songs in the queue, use the app for a minute: scroll, open the queue, press next | No freeze of more than a moment. The phone does not get warm |
| 15 | With 20,000 songs in the queue, connect a Bluetooth headset or a car stereo | Play, pause, next and previous work. The title shows |

## Playback: gapless

Copy the folder `core/playback/src/test/resources/gapless` to the Music folder of the phone. Each album is one tone cut into three tracks, so any gap is heard as a tick or a break.

| No. | Steps | Expected |
|---|---|---|
| 16 | Play `with-delay-header-1.mp3`, `-2` and `-3` in order | One even tone for 6 seconds. No tick and no break at 2 and 4 seconds |
| 17 | Play `with-edit-list-skip-1.m4a`, `-2` and `-3` in order | The same |
| 18 | Play a real album that runs on without a pause (a live recording or a mix), as MP3 from LAME and as M4A | No gap between the tracks |

## Library: scan

Run on a mid range phone. A scan is started from the library screen.

| No. | Steps | Expected |
|---|---|---|
| 19 | Put 10,000 songs on the phone. Install the app new, allow access and time the first scan. Scroll a list while it runs | The scan ends in under 10 seconds and the list scrolls with no stutter |
| 20 | Mark a song on a memory card as a favourite. Take the card out, scan, put the card back and scan | The song leaves the lists and comes back, and it is still a favourite. It is in the lists once |
| 25 | Open the app with the library showing. Copy a song to the phone from a computer | The song is in the library within a few seconds, with no tap |
| 26 | Swipe the app away. Copy a song to the phone and delete another one. Wait 10 minutes and open the app | The new song is there and the deleted one is gone when the library shows |
| 27 | With about 20,000 songs on the phone, open the search from the Library tab. Type one letter, then a word | The results change with no delay that is felt (under a tenth of a second) |
| 28 | Play a song that has a cover picture, then one that has none. Pull down the notifications and look at the lock screen | The first shows its picture in the notification and on the lock screen. The second shows none, and nothing crashes |
| 29 | When the library lists are there: with about 5,000 songs, scroll the songs list fast up and down | The list scrolls with no stutter. Pictures come in after a moment, and a song with no picture shows the music note |

## Library: screens

Run with about 10,000 songs on a mid range phone.

| No. | Steps | Expected |
|---|---|---|
| 30 | Open the Library tab. Scroll the songs list to its end, fast, then do the same in Albums and Artists | Each list opens at once and scrolls with no stutter. New rows come in before the end is reached |
| 31 | Tap a song in the middle of the songs list. Then open an album and tap its third song | The song plays. Next and Previous follow the order of the list that was on screen |
| 32 | Choose "Shortest first" in the sort menu. Swipe the app away and open it again | The songs list is still in that order |
| 33 | Open an artist, then one of its albums. Tap the Library tab in the bottom bar, go to Radio and come back | The Library tab is marked on all three screens. Coming back shows the screen that was open |
| 34 | Switch TalkBack on. Swipe through the songs list, the menu of a song, the tabs and the sort menu | Every row says its title and artist, every button says what it does, and the sort menu says which order is on |
| 35 | Install the app new. Open Library and allow the access | The songs show after a moment, with no restart of the app |

## Search

| No. | Steps | Expected |
|---|---|---|
| 36 | Open the search and type a word that finds many songs. Scroll the results | The keyboard closes when the scroll starts. The text stays in the field |
| 37 | Tap an album in the results, go back, then tap an artist, go back | Each opens its screen. Back returns to the search with the same text and results, and the keyboard stays closed |
| 38 | Tap the second song of the results. Press Next in the notification | The second song plays, then the third one of the results |
| 39 | Play a song. Open each tab, the search, an album and Settings. Scroll each list to its end | The mini player shows on each screen. The last row of every list is above it |
| 40 | With a song playing, pause in the notification, then press play on the mini player, then pause on the lock screen | The button of the mini player and the notification always show the same state |
| 41 | Play a song and watch the mini player for a minute | The thin line grows evenly, and the picture, title and artist are those of the song |
| 42 | Tap the mini player on Settings (gesture navigation on) | The now playing screen opens with no mini player. Back returns to Settings. The bar does not sit under the gesture bar |
| 43 | Play the last song of a short list to its end, with repeat off. Then press play on the mini player | At the end the mini player and the notification both offer play. The press starts the last song again |
| 44 | On now playing, drag the seek bar to the middle of a long song and let go | The sound goes on from that place at once. The thumb stays where it was let go and does not jump back |
| 45 | Open the queue. Drag the third row to the top by its handle, then press Next | The row follows the finger and the others make room. Next plays the song that is now after the current one |
| 46 | In the queue, swipe a row that is not playing to the side. Then swipe the row that plays | The first row goes and the music does not change. After the second swipe the next song plays |
| 47 | Turn the phone on its side on now playing and on the queue, then back | The cover is beside the controls, every button can be reached, and the place of the seek bar and of the list is kept |
| 48 | With TalkBack on, open the queue and use the actions of a row | "Move up", "Move down" and "Remove from the queue" are offered and work. The row that plays is read as "Playing now" |
| 49 | Tap shuffle and repeat on now playing and look at the notification of a car or watch that shows them | The buttons show their state, repeat goes off, all, one, and the order of play follows |
| 50 | Needs a station added in the app. Play one station of each kind: Icecast MP3, Shoutcast, AAC, HLS (`.m3u8`), a `.pls` address and a `.m3u` address | Each one plays within a few seconds. Now playing shows "Live" and no seek bar |
| 51 | Play a song, then a station, then a song again | Each change works with one tap. The notification follows, and the song has its seek bar again |
| 52 | Play a station that has only an `http` address, on mobile data and on Wi-Fi | It plays on both |
| 53 | Play a station for 10 minutes with the screen off, on Wi-Fi | The sound does not stop |
| 54 | Needs a station added in the app. Play a station that sends song titles and wait for the next song | The mini player, now playing, the notification and the lock screen show the new title within a few seconds, with the station under it |
| 55 | Play a station that sends no titles | Its name is the title, and the line under it says "Live" in the mini player. Nothing says "Unknown artist" |
| 56 | Needs a station added in the app. Play a station, turn the network off for 30 seconds, turn it on | The screens show that it loads. The station plays again with no tap, a few seconds after the network is back |
| 57 | Play a station and leave the network off for more than 2 minutes | Now playing shows "No connection to the station" with "Try again", and the notification shows an error. With the network back, "Try again" plays |
| 58 | Store a station with a dead first address and a good second one, and play it | The station plays from the second address after a short wait |
| 59 | Radio tab, add a station with a real Icecast address. Tap Test, then Save, then the station | Test says that a stream answers. The station is in the list and plays, with its name in the mini player and the notification |
| 60 | Add one station each with an HLS (`.m3u8`), a `.pls` and a `.m3u` address and play them | Each one plays |
| 61 | Edit a station, then remove it | The new name shows in the list. Remove asks first, and the station is gone after "Remove" |
| 62 | Play a saved station, then press Next on a headset or in the car | The next saved station plays |
| 63 | Play an MP3 that was cut short and still states the length of the whole song, with another song after it | About 3 seconds after its last sound the next song plays. The screen can be off |
| 64 | Play a song that has a silent passage of more than 5 seconds in it | The song plays through the passage to its end |

## Playback: resume

| No. | Steps | Expected |
|---|---|---|
| 21 | Play a queue of a few songs to the middle of the third song. Force stop the app in the settings of the phone. Open the app | The same queue, the third song and the position, at most 5 seconds back. Nothing plays and no media notification shows until play is pressed |
| 22 | Play a song, pause it, and swipe the app away. Press play on a Bluetooth headset or in the car | The song goes on from where it was |
| 23 | Put three songs in the queue and play the first. Delete the file of the second song with a file manager. Let the first song end | The third song plays |
| 24 | Force stop the app. From a computer, send a media play key to the app's `MediaButtonReceiver` with `adb shell am broadcast` | The app does not crash. If it starts, it plays only the last queue |

## Android Auto

These need the Desktop Head Unit or a car. The steps are in [ANDROID-AUTO.md](ANDROID-AUTO.md).

| No. | Steps | Expected |
|---|---|---|
| 65 | Start the head unit and open the app list | Tarangini is in the list with its icon |
| 66 | Play a song on the phone, then open Tarangini in the head unit | The car shows the song with its title, artist and cover |
| 67 | Press pause, play, next and previous in the head unit | The phone does the same, and the car shows the new state |
| 68 | Install the Media Controller Test app and pick Tarangini in it | The test app lists Tarangini and cannot connect |
| 69 | Open Tarangini in the head unit and open Library, then Songs, Albums, Artists and Folders, down to a song in each | Every list opens within 2 seconds and shows the same names as the phone. No list is empty that has rows on the phone |
| 70 | With more than 100 songs on the phone, open Songs | The car shows letters, with "#" first when a title starts with a digit or a sign. Each letter opens its songs |
| 71 | Tap a song in an album, then press next in the car | The song plays, and next plays the song after it in that album |
| 72 | With a list open in the car, copy a new song onto the phone and wait a few seconds | The song shows in the car after leaving and opening the list again, without a restart of the app or the car |
| 73 | In the settings of the phone take away the audio permission of Tarangini, then open Library in the car | The car shows the text of row 85. The app does not crash and the car shows no endless loading |
| 74 | Press next, previous and play or pause on the steering wheel, once over Android Auto and once over Bluetooth alone | The phone does the same. The volume buttons change the volume of the car |
| 75 | Play a song in Tarangini, disconnect the phone from the car, then connect it again | Tarangini is still the player the car shows, with the same song at the same place. It does not start to play by itself unless the car is set to resume |
| 76 | With nothing playing, press play on the steering wheel after Tarangini was the last player | The last queue goes on from where it stopped |
| 77 | In the car open the search of Tarangini and type or say a part of a song title | Songs, then artists, then albums are listed. A tap on a song plays it |
| 78 | Say "play (a song title) on Tarangini" | That song plays |
| 79 | Say "play songs by (an artist) on Tarangini" | The songs of the artist play |
| 80 | Say "play (words that match nothing) on Tarangini" | Nothing plays, and the car shows that nothing matches. No silence with a playing state |
| 81 | Say "play music on Tarangini" once with a queue from before and once after the app data was cleared | The last queue goes on. With no queue, songs of the library play in a mixed order |
| 82 | On the phone alone, with the app closed, say "play (a song title) on Tarangini" to the assistant | The app opens and the song plays |
| 83 | Open Albums and a list of songs in the car, with albums that have a cover and some that have none | Covers show in the lists. A row with no cover shows the placeholder of the car, and no row loads for ever |
| 84 | Play a song with a cover and open the now playing screen of the car | The cover shows there, and on the lock screen and the notification of the phone |
| 85 | Take away the audio permission of Tarangini in the settings of the phone, then open Library in the car | The car shows "Allow access to audio files on your phone, when it is safe" and no endless loading |
| 86 | Give the permission back on the phone and open the app once | The lists come back in the car without a reconnect |
| 87 | Use a phone with no music (or hide all folders), then open Library in the car | The tab is empty and the car shows that there are no songs yet |
| 88 | On the phone open the menu of a song and choose "Add to favourites", then open the Favourites tab | The row shows a small heart at once, in every list. The Favourites tab lists the song, the one marked last first |
| 89 | Play a song and press the heart on the now playing screen, then look at the notification and the lock screen | The heart is filled in all three places. A press on the heart of the notification takes the mark away again |
| 90 | Open Favourites in the car and tap a song | The tab lists the favourites, the one marked last first, and the song plays with the favourites as the queue |
| 91 | Play a song in the car and press the heart on the player screen of the car | The heart changes, and the song shows in the Favourites tab of the car and of the phone |
| 92 | Play three songs for more than 30 seconds each and skip a fourth after 3 seconds, then open Recent in the car | The tab lists the three songs, the one heard last first. The skipped song is not there |
| 93 | Tap a song in Recent in the car | The song plays with the recent songs as the queue |
| 94 | Make a playlist, add three songs from the Library and one from now playing, then close the app from the recent apps and open it again | The playlist is there with its four songs in the order they were added |
| 95 | Open a playlist and remove a song from its menu, then tap Play and after that Shuffle | The removed song is gone, Play starts with the first song, and Shuffle starts in another order |
| 96 | Delete a playlist: answer Cancel first, then Delete | Cancel keeps it. Delete removes it and goes back to the list of playlists. The songs are still in the Library |
| 97 | Open Library, then Playlists in the car, open a playlist and tap its second song | The car lists the playlists and the songs in their order, and the song plays with the playlist as the queue |
| 98 | Install the app new and open it | Home shows the welcome text and "Open library", and no empty section. The button opens the Library tab |
| 99 | Play a song for more than 30 seconds (the default in Settings, Playback), pause it, and go to Home. Then close the app from the recent apps and open it again | Home shows "Continue listening" with the song and "Recently played" with it. After the restart both are still there, and the button goes on with the song |
| 100 | With 10,000 songs in the library, open the app from the launcher | Home is on screen in under 1 second |
| 101 | In Settings hide a folder that holds songs. Look at the Library, at search and at the car list | The songs of the folder are gone from every list and from the car. Showing the folder again brings them back, with their favourites and playlist places |
| 102 | Set the shortest track to 1 minute, then close the app from the recent apps and open it again | Files shorter than a minute are gone from the lists. After the restart Settings still says 1 minute |
| 103 | Tap "Clear history" and answer Clear. Open Home and the Recent tab of the car | "Recently played" is gone from Home and the Recent tab is empty |
| 104 | In Settings open "Open source licences". Scroll the list, open the licence of two libraries, scroll each text to its end, press Back | The list holds the libraries by name with version and licence. Each text opens and scrolls to its end. Back returns to the list, and Back again to Settings |
| 105 | Switch TalkBack on. Go through Home, Favourites, a playlist, now playing, the mini player, Settings with its three dialogs and the licences screen by swipes | Every control is reached in a sensible order and says what it is and what it does. A row offers its menu entries as actions. Nothing is read twice and nothing is silent |
| 106 | Set the font size and the display size of the phone to the largest. Open every screen, in portrait and in landscape | No text is cut in the middle of a letter or lies over another text. Every control can still be reached, by scrolling where needed |
| 107 | Charge the phone to 100 percent. Play a queue of files for 4 hours with the screen off, on the phone speaker or headphones | Playback never stops by itself. Write down the battery percent used. No crash line and no ANR in the log |
| 108 | While a song plays, take the audio permission away in the system settings. Then give it back | The app does not crash. The library shows the reason screen, and after the permission is back the songs are there with their favourites and playlists |
| 109 | Play a song from a memory card or a USB drive, and remove the storage while it plays | The app does not crash. Playback goes to the next item that can be played or stops. The songs of that storage leave the lists and come back with it |
| 110 | Open ten other large apps so the system ends this one in the background while it is paused. Open it again | The queue and the place are back, paused. Nothing is lost |
| 111 | Install a debug build, use every screen for ten minutes and play a few songs. Read the log for "StrictMode" and watch for a LeakCanary notice | No LeakCanary notice. Every StrictMode line is from a library, or has its own issue |
| 112 | Close the app from the recent apps. Tap its icon and time until the first screen can be used. Do it five times | Under 1.5 seconds each time on the test phone. Write the times down |
| 113 | Build the release app (`assembleRelease`), sign it with a test key and install it. Scan, play a song, use search, a playlist, favourites, Settings with the licences screen, and connect to Android Auto | Everything works as in the debug build. No crash from a class or resource that R8 removed |
| 114 | Look at the app icon in the launcher, as a round and a square shape, and with themed icons switched on | The five bars are whole in every shape, and the themed icon takes the colours of the wallpaper |
| 115 | In Settings tap "Privacy policy" | A sheet shows the policy inside the app. It scrolls to the contact line, and Done closes it. It works with no network |
| 116 | In Android Auto play a song and press the shuffle and the repeat button on the now playing screen. Then change both on the phone | Each button shows its state and changes the playback. A change on the phone shows in the car |
| 117 | In Android Auto open Library, Albums | The albums show as a grid of covers (a head unit may still choose a list) |
| 118 | Play a song, pause it, and restart the phone. Pull down the quick settings without opening the app | The media panel shows the last song. Play starts it at the saved place, with the queue as it was |
| 119 | Play one song three times and two others once, each for more than 30 seconds (the default in Settings, Playback). Open Home, then the Most played tab in Android Auto. Run "Rescan" in Settings and look again | Both lists start with the song played three times. After the rescan the lists are the same |
| 120 | Play a queue. In the menu of now playing set the sleep timer to 15 minutes, switch the screen off and wait. Then set "At the end of this song" and wait for the song to end | After 15 minutes the sound fades for a few seconds and stops; the next play is at full volume. With the second choice the song plays to its end and the next one does not start. A timer that is turned off stops nothing |
| 121 | Play a long recording and set the speed to 0.5x, 1.5x and 2x. Then play another album from the Library | Each speed plays with the natural pitch of the voice. The new album starts at 1x |
| 122 | With songs on the phone and on a memory card, open Library, Folders | The built-in storage shows as "Phone storage". The card shows with the name Android gives it, or as "Memory card" |
| 123 | On a phone with a build of database version 1 and a scanned library with favourites and a playlist, install the new build over it and search for a Telugu or Hindi word | The app opens with the library, the favourites and the playlist as before. The search finds the word by its start and not by the same consonant with another vowel |
| 124 | Open a playlist with songs, choose "Export to a file" in its menu and save it in Downloads. Open the file in a file app. Then in Library, Playlists choose "Import a playlist file" and pick that file | The file picker of the system opens both times. The file has one path per song. The import makes a new playlist with the name of the file and the same songs in the same order, and says how many were found |
| 125 | Import a playlist file made on a computer (Windows paths or relative paths) with some songs that are not on the phone, and then a large file that is no playlist (a video) | The songs that are on the phone are found, the others are listed as not found. The large file is refused with a clear text and no playlist is made |
| 126 | With the release build on a phone, read the log while the app runs through the main flows | No line about cleartext traffic that was refused: the app itself asks for no plain `http` address |
| 127 | On a phone with songs that have genre tags, some with two genres and some with none, open Library, Genres and a genre | Each genre shows with its number of songs, a song with two genres is under both, the songs with none are under "Unknown" at the end. A tap on a song plays the genre from that song on |
| 128 | Install the build with genres over a build without them and open the app. Then open Library, Genres in the car | After the first scan the Genres list is filled; favourites and playlists are as before. The car shows Genres under Library and plays a genre |
| 129 | In the release build open Settings, Open source licences, and tap "Jakarta Dependency Injection" (or another library with a notice) | The text starts with "Notice of the library" and the notice, then the licence text. A library with no notice shows only the licence |
| 130 | Mark some favourites, make two playlists, hide a folder. Settings, "Back up to a file", save it. Clear the data of the app (or install it on another phone with the same music), open Library and allow access, then Settings, "Restore from a file", "Add" | The picker opens both times. The result names the numbers. Favourites are in the same order, both playlists have their songs in order, the folder is hidden again |
| 131 | With other favourites and one more playlist on the phone, restore the same file with "Replace". Then pick a photo or a text file as the backup | After "Replace" only the favourites and playlists of the file are left. The other file is refused with "This file is no backup of Tarangini." and nothing changes |
| 132 | Play an MP3 file and an M4A file that have lyrics in their tags, then a file with none. Open the menu of now playing each time | The two files with lyrics have the line "Lyrics", and it opens the text with its line breaks; long lyrics scroll. The file with none has no such line |
| 133 | Put the widget on the home screen in the small size and in the wide size. Play a song in the app, pause, go to the next song | Both sizes show the cover; the wide one also title and artist. The button shows pause and play in step with the app, and the next song shows within a second |
| 134 | Swipe the app away from the recent apps while paused, then tap play on the widget | The song played last goes on from its place, with the notification |
| 135 | Switch the phone between the light and the dark look, and change the wallpaper | The widget follows both |
| 179 | With Android Auto on a car or head unit, play a loud song and a quiet one. On the phone open Settings, "Loudness in the car", and pick Louder, Loudest and Normal while a song plays. Then pick Loudest, unplug the phone and listen with headphones at a low volume, and connect again. Also start the app with the car already connected | Each pick is heard within about a second, with no click and no new start of the song. Loudest is clearly louder, and a loud song does not crackle. On the headphones the sound is at the normal level again at once, and in the car it is louder again |

## Equalizer

Use wired headphones or a Bluetooth speaker, and a song with steady bass and voice.

| No. | Steps | Expected |
|---|---|---|
| 136 | On two phones (one older or slower), play an album for 10 minutes with the equalizer off, then 10 minutes with Carnatic and bass boost 50 %. Read the CPU of Tarangini in the profiler of Android Studio, or `adb shell top`. Then the same with a radio stream | With the equalizer on the CPU is at most 2 % of one core more than with it off. Write the numbers in the results table |
| 137 | Charge to full, play the same album for one hour with the screen off, once with the equalizer off and once on (bass boost 100 %). Read the battery use of the app in Settings | The use with the equalizer on is at most 5 % more than with it off. Write the numbers in the results table |
| 138 | Open the equalizer from the menu of now playing, turn it on and move each band and the bass slider while the song plays, slowly and fast | Each change is heard within half a second. No click, pop or crackle. With every band and the bass at full, a loud song does not crackle |
| 139 | Turn the equalizer on with a preset, play a gapless album (a live album or one with tracks that run into each other), then close the app and play from the car or from the notification | No gap or click between the tracks. The preset is still on after the app was closed, and the car hears it too |
| 140 | Turn on "Preset per genre", give one genre the preset Bass and leave another on "Same as the main setting" (main preset Vocal). Make a queue that mixes songs of both genres, also two tracks of a gapless test album of different genres one after the other | Each song starts with the preset of its genre from its first second. No click and no gap at the change, also between the gapless tracks |
| 141 | With the settings of row 140, close the app, open it again and rescan the library from Settings | The genres keep their presets. A song with no genre tag plays with the main setting |
| 142 | With the settings of row 140, play the mixed queue in the car | The car plays each song with the preset of its genre, the same as the phone |
| 143 | Tag two albums of very different loudness with ReplayGain (for example with foobar2000 or Mp3tag), set "Volume levelling" to "Same loudness for every song" and play songs of both in one queue, with the equalizer off and then on | The songs sound about as loud as each other, with no click or gap at the start of a song and no distortion in loud parts |
| 144 | With the albums of row 143, switch to "Same loudness for every album" and play an album from start to end | The steps in loudness between the songs of the album stay as they are; the album as a whole is about as loud as the other one |
| 145 | With levelling on, play a song with no ReplayGain tags and a radio station | Both play at their own level, as with levelling off |
| 146 | On a foldable or a tablet, play a song, open the Library tab, scroll down the songs list, then fold or unfold the device (or turn the tablet) | The rail shows on the wide window and the bottom bar on the narrow one; the tablet shows the now playing pane at the right. The Library tab stays open at the same place in the list, and the song plays on with no break |
| 147 | With the look on Follow phone, turn the dark mode of the phone on and off while the app is open; then pick Daylight and Night in Settings | The app changes to the dark and the light look at once each time, the status bar icons stay readable, and Light and Dark stay after a restart of the app |
| 148 | With the phone in dark mode and the look on Daylight, start the app from the launcher; then the phone in light mode with the look on Night | The window before the first frame and the status bar icons already have the colours of the picked look; no flash of the other look |
| 149 | Open the now playing screen and play a song that is loud on one side, then a mono song, then turn the equalizer bass to +12 dB; pause, then play to the end of the queue | The left and right meters move with the music, follow the louder side, show the same level for the mono song and rise with the bass. A pause or the end of the queue makes both fall to the bottom within about 3 seconds. No click, gap or change in the sound when the screen opens or closes |
| 150 | On now playing, move the 60 Hz fader to +12 while a song with bass plays, then pick Flat; turn the equalizer off and on; close the app, open it again | The bass rises at once with no click, Flat takes it back, the panel dims while off and the faders do not move, and after the restart the faders show the last setting |
| 151 | Play an album, open now playing and scroll down; tap the third song in Up next, then tap Edit; turn shuffle on and press Next | The list starts at the song that plays, the tapped song plays at once and turns the accent colour, and Edit opens the queue screen. With shuffle on, the song Next plays is the second row of Up next |
| 152 | Only in a build with crossfade set to 4 seconds: play two songs of different albums, one quiet and one loud, with volume levelling on; then play an album in order; then seek near the end of a song and skip during a fade | The old song fades out while the new one fades in, with no gap, click or jump in level, and the time on the screen starts at 0:00 for the new song. The album tracks run into each other with no fade. A seek or a skip during a fade plays the new place at once with no left over sound |

## Cloud songs and downloads

These use the debug build, which reads the folder `Android/data/com.siliconcircuits.tarangini/files/debug-storage` of the phone as if it were a cloud storage named "Debug folder". Copy a few MP3 and M4A files there with `adb push` in folders, then tap "Rescan now" in Settings. A folder that `adb shell mkdir` or `adb push` makes belongs to the shell user and the app cannot open it, so run `adb shell chmod -R 777` on the folders you made there first.

| No. | Steps | Expected |
|---|---|---|
| 153 | Open Library, Folders, then the songs of "Debug folder"; play one, seek to the middle, press Next | The folder "Debug folder" holds the copied folders and songs with their tag titles. A song plays from the start, the seek lands at once, and Next plays the next one |
| 154 | On a cloud song tap the menu, then "Download"; open a playlist with cloud songs and tap "Download playlist"; pull down the notifications while it runs | The row shows the arrow and then the tick. The notification shows the progress and goes away at the end. Settings, Downloads shows the space used |
| 155 | Turn on flight mode; play a downloaded song, then one that is not downloaded | The downloaded song plays to its end with no network. The other one does not play, and the app does not crash or hang |
| 156 | With "Download on Wi-Fi only" on, turn Wi-Fi off and use mobile data; download a song; turn Wi-Fi on. Then in Settings tap "Remove all downloads" and confirm | The song waits while on mobile data and downloads by itself once Wi-Fi is back, also with the app closed. After the removal the marks are gone and the space used is 0 B |
| 157 | Download one cloud song. Turn on flight mode; open search, type a word of its title, tap Downloaded and play it. Then remove its download from the row menu | Everywhere shows phone and cloud songs, the downloaded one with the tick. Downloaded shows only that song, and it plays with no network. After the removal it leaves the list |
| 158 | Copy a FLAC album to the phone and one to the cloud storage; open Library, then play a song of each from start to end and look at the format line in now playing | Both albums show with their tags. The songs play with no gap or click between tracks, the format line says FLAC, and lyrics and volume levelling work when the file has them |
| 159 | Play a 3 minute song for 30 seconds and skip it, play another one for 1 minute, then open Library, Recent (D101) | Only the second song is in Recent |
| 160 | Open an artist while music plays and tap Add to queue (D102) | A short text says how many songs were added, and Up next ends with them |
| 161 | Open a list with cloud songs and download one of them (D105) | A grey cloud before, a cloud with a tick in the accent colour after the download; songs of the phone have no mark |
| 162 | Play a song and tap pause, then play, then Next, with the fade time at 2 seconds; then set it to Off and do the same (D106) | With 2 seconds the sound fades out for 2 seconds before the pause, fades in on play, and dips out and in over 2 seconds on Next. With Off every command acts at once |
| 163 | In the car, play a song for 20 seconds, press Previous (the song starts again), then pause and play within 10 seconds. Do it again with the mute key of the car, and once with the pause and play more than 10 seconds after Previous (D122) | After pause and play the heart of the car fills and the song is in Favourites. Also with a quick pause and play (under 2 seconds). The mute key adds it only when the phone sees it (a pause or the car taking the sound); a car that mutes only its own amplifier adds nothing. After more than 10 seconds nothing is added, and a song that already was a favourite stays one |
| 164 | In the car, play a list that has a song which cannot be played (for example an MP3 with a long run of zeros before its first frame) in the middle, and let it reach that song. Then make the last song of a queue such a file, and press Next and Previous after the error (#274) | The broken song is skipped and the next one plays with no touch. When nothing is left to play, the car shows "This song cannot be played", not "Source error". Next and Previous then play the song they move to |
| 165 | Play a song with no artist tag and open the media controls in the notification shade and in the car | The artist line says "Unknown artist", never the word "null" |
| 166 | After the update, open Library, Artists on the phone and in the car, then open an artist who sings with others | Each artist shows once, as a card on the phone. The artist has the songs sung alone and with others, and each song still shows its whole artist line |
| 167 | On an emulator: favourite a song, make a playlist, leave the app. `adb shell bmgr backupnow com.siliconcircuits.tarangini` with the local transport, change the favourites, then `adb shell bmgr restore <token> com.siliconcircuits.tarangini`, allow access to the music | The favourite and the playlist of the backup are back |
| 168 | Settings, Share the backup, pick a mail app | A mail with `tarangini-backup.json` attached opens |
| 169 | In the car or on the phone, play cloud songs that are not downloaded. Turn mobile data and Wi-Fi off, press Next, then Previous, wait a minute, turn the network on | No error screen. The player shows loading, Next and Previous move in the queue, and the song plays by itself a few seconds after the network is back |
| 170 | In the car open Library, Folders, then a folder that has folders inside it. Tap "Play all", then go back and tap "Shuffle all". Open an empty folder if there is one | Both rows are at the top. "Play all" plays the songs of the folder and of the folders inside it in order, with shuffle off. "Shuffle all" starts at a random song with the shuffle button on. An empty folder has neither row |
| 171 | Open a playlist of 30 songs or more and tap Edit. Hold a song, drag it to the bottom edge and keep it there. Tick two songs and tap Remove. Tap Back and keep editing, then tap Save | The list scrolls while the song is held at the edge and the song stays under the finger. Back asks before it drops the changes. After Save the playlist shows the new order without the two songs |
| 172 | Play a list with shuffle on. In Up next hold a song far below and drag it to the top edge, up to right after the song that plays. Press Next, then turn shuffle off | The list scrolls while the song is held. The music does not stop during the move. Next plays the moved song. With shuffle off the queue is in its own order again |
| 173 | In the cloud folder of the app, add the folder `Artists` with `<artist name>.jpg` for two artists and a `credits.json` for one. Tap Rescan. Open Library, Artists, search for one of them and open the artist. Turn the network off and restart the app. Then delete one photo in the cloud and tap Rescan with the network on | Both cards, the search row and the artist screen show the photo, and the screen names the author and licence. Other artists show letters. With no network the photos still show. After the delete that artist shows letters again |
| 174 | With a cloud storage connected, play one cloud song to its end and skip another after a few seconds. Open Settings, Downloads. Turn on flight mode, stop the app and open it again, then play both songs | "Remove played songs" shows about the size of the first song. The first song plays to its end with no network. The skipped one does not play |
| 175 | Play a cloud song, jump from near the start to near the end and let it end. Play another one, skip it at about half, and look at the size in Settings. Then play an MP3 with an ID3 tag at its end to its end | The first two add nothing to the size. The MP3 adds its size |
| 176 | With songs kept, turn "Keep played songs" off. Play a cloud song to its end. Turn it on again, play a song to its end, then tap "Remove played songs" and confirm | Off: the size goes to 0 B and stays there. On: the size grows again. After the removal it is 0 B and the downloads are still there |
| 177 | Play a cloud song to its end, then download it. Look at the two sizes in Settings. Replace another kept song in the cloud with a different file of the same name, tap Rescan and play it | After the download the size of the played songs is smaller by that song. The replaced song plays the new file |
| 178 | With songs kept, remove the S3 connection and open Settings, Downloads | The played songs take 0 B |
| 179 | In the car open Library, Albums, an album, and tap "Play all". Go back and tap "Shuffle all". Do the same under Artists | Both rows are at the top. "Play all" plays the songs in the order shown with shuffle off. "Shuffle all" starts at a random song with the shuffle button on. Tapping a song still plays the list from that song |
| 180 | In the car open Library, Albums, an album, and tap "Play all". Go back and tap "Shuffle all". Do the same under Artists | Both rows are at the top. "Play all" plays the songs in the order shown with shuffle off. "Shuffle all" starts at a random song with the shuffle button on. Tapping a song still plays the list from that song |
| 181 | With cloud songs that show no artist because the scan gave up on their tags, open Settings and tap "Rescan now". Wait for it to finish, then open Library, Artists | The songs now show their artists and albums. A scan that starts by itself at app start does not read these songs again |
| 182 | Open Library, then an album, an artist or a folder, and go in one or two more screens. Tap Library in the bottom bar | The main Library screen opens. Tapping Library there again changes nothing. The other tabs still keep their place |
| 183 | Open an album, an artist, a folder, a genre and a playlist. Look at the top, also with the largest font and a long title | Play, Shuffle and the menu are small round icons on the right of the title. The song list starts higher. Each icon plays, shuffles or opens the menu, and a long title wraps without hiding them |
| 184 | Open Settings on the phone. Tap each row of the home in turn: Cloud storage, Library, Downloads, Playback, Appearance, Backup and history, About. On each page change one setting, go Back, and open the page again. Repeat with the largest font and with TalkBack on | The home has 3 groups: Your music, The app, Your data. Cloud storage and Downloads show only when a cloud storage is added. Each row opens its page with the row name as title. Back goes from a page to the home, and from the home to the screen before. The changed setting is kept. With the largest font no row is cut and the home scrolls. TalkBack reads each row as one button with its name and its line |
| 185 | With no cloud storage, open Settings, Cloud storage, Amazon S3. Type a real bucket name and tap Next, then give a read-only key and tap Test and connect. Repeat with a wrong bucket name, with a wrong secret and with flight mode on. Then tap Edit and Remove. Repeat Next and Test with the largest font and with TalkBack on | The region is found by itself and shows as a line; with a bucket that hides it, the region list shows. A good key shows two ticks and Connected, and the songs join the library. A wrong bucket says there is no such bucket and a wrong secret says the key is refused. Flight mode says there was no answer. Each error has a button back to the step with the fault. Nothing is saved after a failed test. Edit opens with the saved values and an empty secret field that keeps the saved key. Back goes one step back and from the first step closes the screen. The secret is never shown. With the largest font no text is cut and the step scrolls |
| 186 | With S3 connected and a few cloud songs, change the secret key of that access key in AWS (or delete the key). Play a cloud song that is not downloaded, on the phone and then in the car. Press Next. Open Settings, Cloud storage after the next scan | The player stops at once with "The cloud storage refused the key" on the phone and in the car, and does not keep loading. Next and Previous still work. The card of S3 says "Sign in again". Tap Edit, enter the new key and test: after the scan the line is gone and the song plays |
| 187 | With S3 connected, take the right to read the bucket away from the key in AWS (keep the key itself). Tap Rescan, then play a cloud song | The card says "Access denied" and the songs stay in the library. Each refused song is skipped once round the queue, then the player stops with "The cloud storage does not allow this song" and does not keep loading. Give the right back and rescan: the line is gone |
| 188 | With S3 connected, sign in to a Wi-Fi with a login page and do not log in. Tap Rescan, then play a cloud song | No "Sign in again" or "Access denied" line shows, the songs stay, and the song keeps loading until the network works |

## Results

Write each run here: the date, the phone and Android version, the app version, the checks that failed, and who ran it.

| Date | Phone | App version | Failed checks | Run by |
|---|---|---|---|---|
| 19 Nov 2026 | Emulator, Android 17 (API 37) | Build of the audio focus change | None of the ones tried. Tried: 1 with a simulated call (kept playing while it rang, paused on answer, went on after the call). Not tried in this build: 8 and 9 (play, pause, next and previous worked as media keys sent by the system in the builds before it, with the screen on). Not possible on the emulator: 2 to 7, 10, 11 | dev |
| 19 Nov 2026 | Emulator, Android 17 (API 37) | Trial build of the queue change, 20,000 items made from 2 files | None of the ones tried. Tried: 12 (first sound after 670 ms, whole list loaded after 4.6 s; on a slow emulator, not a phone), 13 (a move, a remove, shuffle and repeat while playing: the song went on). Not tried: 14, 15 | dev |
| 19 Nov 2026 | Emulator, Android 17 (API 37) | Trial build of the gapless change that writes the sound of the player to a file | None by ear: the emulator has no sound device. Measured for 16 and 17: no silence at the track changes and the wave goes on in step. Not tried: 18 | dev |
| 20 Nov 2026 | Emulator, Android 17 (API 37) | Build of the automatic rescan change | None of the ones tried. Tried: 25 without a screen for the library, read from the database of the app (a copied song was in the library within 6 seconds with the app on screen, a deleted one was marked as gone). Partly tried: 26 (the rescan job is registered with the trigger for audio files and "battery not low", ran after a file was copied while the app was in the background, and asked for the next job). Not tried: 26 with the app process gone | dev |
| 20 Nov 2026 | Pixel 6a, Android 17 (API 37) | Build of the change for files with less sound than they state | None of the ones tried. Tried: 63 with an MP3 of 60 seconds that states 138 seconds (the next song started at second 60, with the screen on and off; a song of 18 seconds after it played to its end, twice) | dev |
| 20 Nov 2026 | Pixel 6a and emulator, Android 17 (API 37) | Build of the change that tells the end of a file by the sound of the decoder | None of the ones tried. Tried on the phone: 63 with two MP3 files, 60 seconds that state 138 and about a minute that states 281 (the next song started about 3 seconds after the last sound, also from a start inside the silent part; a file of 32 seconds with a right header played to its end). Tried on the emulator: 64 with an MP3 of 20 seconds whose seconds 6 to 14 are silent frames (it played to 19.97 seconds) | dev |
| 8 Dec 2026 | Emulator, Android 17 (API 37) | 0.1.0 debug, main at 9e4a3d9 and then the build of the change that moves two disk reads off the main thread | None after the change. Before it, 111 failed: StrictMode logged disk reads on the main thread from the download cache (178 to 641 ms at each service start) and from the widget update (1 to 8 ms at each song change); after it, no StrictMode line and no LeakCanary notice in a walk through the player, Library lists, an album, the song menu, Favourites, Settings with the licences, privacy and clear history screens, car mode, rotation and the home button. Tried: 108 (the system ended the app while a song played; with the permission back the library had its 18 songs and the queue its song and place, no crash), 110 (the process ended with SIGKILL while paused; the same song came back at 100.6 s, paused), 112 only as a guide on the debug build (3.8 to 5.1 s before the change, about 2.7 s after; the goal is for the release build on the phone). Not tried: 107, 109 and 112 on the Pixel 6a, which was not on the network | dev |
| 8 Dec 2026 | Pixel 6a, Android 17 (API 37), Android Auto 18.1, Desktop Head Unit 2.0 without a screen (`-h`) | 0.1.0 debug, main at 284095e | 86: after the permission came back and the app was opened, the car kept "No items" with no tabs until the app was stopped; leaving and opening Tarangini in the car did not help. Passed: 65, 66 (title and artist; these files have no cover, the car shows its grey tile), 67, 69 (Songs, Albums, Artists, Genres), 71, 72, 73, 75 (paused at 34.9 s on disconnect, same song and place after the reconnect, no start by itself), 83 (no row loads for ever), 90, 91, 93, 116 (car buttons: shuffle on and off, repeat off, all, one), 117 (albums as a grid), 163 (Previous, then pause and play 3 s later added the favourite and filled the heart; 12 s later nothing was added). Partly: 85, the text shows on the player screen of the car, the lists show "No items"; 92, Recent kept the heard songs in order (a song counts after a fifth of its length, D101). Seen: three ringtones of 60 s that state 2:18 to 4:41 moved on 3 s after their real end, as row 63 asks. Not tried: 70, 84, 87 (only 12 short files on the phone), 77 and 80 (search opens the voice input, and the head unit without a screen has no microphone), 74, 97, 101, 103, 119 | dev |
| 8 Dec 2026 | Pixel 6a, Android 17 (API 37), Android Auto 18.1, Desktop Head Unit 2.0 without a screen | Build of the change that tells the car lists again when the audio permission is back (#270) | None. 73 and 85: without the permission the car player shows "Allow access to audio files on your phone, when it is safe" and the list "No items", no crash. 86: the permission given back with `pm grant`, the app not opened and not stopped; within 5 s the session left the error and the car showed its tabs, and Songs listed the songs | dev |
| 9 Dec 2026 | Pixel 6a, Android 17 (API 37), Android Auto 18.1, Desktop Head Unit 2.0 without a screen, 800 by 480 and 1280 by 720 | 0.1.0 play debug, main at 3295a0e, with an S3 bucket of about 4,400 songs | #274: a broken MP3 in the bucket (about 860 KB of zeros after the ID3 tag) stopped the car on "Source error"; Next and Previous then kept the error until a song was tapped in a list. #275: 119 failed, a song played three times from search was counted once, as a tap on the loaded song only seeks to its start. The media controls of the phone showed the word "null" as the artist of a song with an empty artist tag. Showing the Ringtones folder again left it empty for more than 7 minutes while the scan of the bucket ran. Passed: 70 (over 100 songs: letters with "#" first, each letter opens its songs), 74 over Android Auto (media next, previous and play or pause from the head unit), 84 (cover on the now playing screen of the car and in the media controls of the phone), 97 (playlist in order, its second song plays with the playlist as the queue). Not tried: 74 over Bluetooth alone and the volume buttons (no car), 77 and 80 (no microphone), 87, 101 and 103 (the phone was needed for other things) | dev |
| 9 Dec 2026 | Pixel 6a, Android 17 (API 37), Android Auto 18.1, Desktop Head Unit 2.0 without a screen, 1280 by 720, microphone through PipeWire | 0.1.0 play debug, main at 1d83d7d and the build of #280, with an S3 bucket of about 4,400 songs | 78, 79 and 81 could not be checked: the Assistant heard the app name of a spoken file as "tharangini", kept it in the request and nothing played; "play music on tharangini" did not reach the app (#282). 80: nothing played, but the car showed no text that nothing matches (#282). Passed: 165 with the build of #280 ("Unknown artist" in the media controls of the phone and in the car); 101 (with Ringtones hidden the song left search and the car Favourites, and when shown again it came back with its favourite and its place 3 in the playlist); 119 after a clear (a song played 3 times was first in the car Most played, two songs played once after it); 103 (Clear history emptied the car Recent and Most played). Not run: 87, as hiding every folder of the bucket means one tap per album folder. | dev |
| 10 Dec 2026 | Pixel 6a, Android 17 (API 37), Android Auto 18.1, Desktop Head Unit 2.0 without a screen, 1280 by 720, microphone through PipeWire | 0.1.0 play debug, builds of #282 and #288, with an S3 bucket of about 16,000 songs | None for the app. 78: "play Raag bhoopali on Tarangini" played "Raag Bhopali" through the closest name (#288). 80: the request reached the app with "on tharangini" still in it; the platform session went to the error state with "Nothing in your library matches that" (#282). 81 and some other requests heard as "tharangini" never reached the app; the assistant sent them elsewhere. "ab Hogi" and "a Bogi" came as a car search, which led to joining spoken words for the closest name | Maintainer |
| 10 Dec 2026 | Pixel 6a, Android Auto on the Desktop Head Unit | Play debug build of main after #293 | None. Car app quality pass (#44): browse, play, button times, lock, network lost for 40 s, force stop and resume, 68 minutes of cloud songs. Results in `docs/AUTO-QUALITY.md` | Maintainer |
| 11 Dec 2026 | Pixel 6a, Android 17, on battery, on Wi-Fi | Play debug build of main after #298; for 112 a debug-signed play release | None. 107: 3 h 56 min of cloud songs with the screen off and media volume 0, one app process, playing at every 5 minute check but the 7 minutes after a 43 song queue ended; battery 93 to 80 percent (about 3.3 percent an hour), no crash, ANR or player error. 112: first frame after a cold start 153 to 258 ms in 15 runs (play release, any compile mode); the debug build takes about 2 s. The play release locks premium, so cloud songs are hidden there and the time until the saved queue shows was not measured. Android Auto long run: 122 minutes, see `docs/AUTO-QUALITY.md` | Maintainer |
