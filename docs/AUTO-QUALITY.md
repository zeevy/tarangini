# Android Auto quality pass

Apps for Android Auto get an extra Play review against Google's [car app quality rules](https://developer.android.com/docs/quality-guidelines/car-app-quality). This page has a result for each rule that applies to a media app on Android Auto. Read the rules page again before each Play release: Google changed it several times in 2026 (the newest change note on 10 Dec 2026 was September 2026).

Rules for Android Automotive OS only (EP-4, PE-1, DL-2), for templated media apps (MFT-1 to MFT-3, TH-1) and for parked apps (the LS rules) do not apply: the app is a browsable media app on Android Auto.

## Last run

- Date: 10 Dec 2026.
- Phone: Pixel 6a, play debug build of main after #293.
- Car: Desktop Head Unit 2.0 (1280x720, no window), Android Auto over adb.
- Library: about 16,000 songs, most of them cloud songs.

| Rule | What it asks | Result | How it was checked |
|---|---|---|---|
| PC-1 | Only features of the car app types | Pass | A media app: browse, search, play. No video, no messages, no games |
| EP-1 | Works as the Play listing says | Fail, #295 | The draft listing in `docs/play/LISTING.md` names only MP3 and AAC (FLAC and cloud songs are missing), says the app is open source, and links a privacy policy on a repo that is no longer public |
| EP-2 | Restores the state on relaunch | Pass | After a force stop the car reconnected in 1 s and the queue came back paused at the same song |
| SA-1 | No moving pictures | Pass | The car screens are drawn by Android Auto. The app sends no video or animated art |
| AD-1 | No text ads | Pass | No ads |
| IU-1 | No pictures but art and icons | Pass | Album art and white tab icons only |
| VI-1 | Tells the driver to look at the phone only when safe | Pass | `car_allow_audio`: "Allow access to audio files on your phone, when it is safe" |
| ST-1 | No scrolling text | Pass | Text is drawn by Android Auto; the app sends plain titles |
| VC-1 | Gemini and Google Assistant voice commands | Partly | Google Assistant on the head unit, 10 Dec 2026: "play raag bhoopali on Tarangini" played the song, a request with no match gave the error text. Gemini not tried: a real car step |
| DR-1 | A button answers within 2 s | Pass | Play, pause, next, shuffle: answered in 0.1 to 1.2 s (pause includes the 1 s fade). A tapped song played after 0.5 s |
| DR-2 | Starts within 10 s | Pass | The car had the root and the four tabs 0.7 s after Android Auto connected, and after a force stop 1.4 s after the Play tap |
| DR-3 | Loads content within 10 s | Pass | Each list came back in under 0.3 s, also a letter with 500 rows |
| VD-1 | Icons and colours meet the contrast rules | Pass | White vector tab icons; Media3 standard icons for the buttons |
| VD-2 | White icon sets that the car colours | Pass | `ic_car_*` are white strokes on clear |
| VD-3 | Colours the car can adjust | Pass | The app sets no colours on car screens |
| GB-1 | Disabled buttons do nothing | Pass | Shuffle and repeat show their state and work. A live item has none |
| MA-1 | No auto play on start | Pass, with a check left | Nothing played on connect, on opening the app, or after a force stop on 10 Dec. On 11 Dec, with the phone on Wi-Fi adb, Android Auto itself sent play 1.7 s after each connect (usage log: `caller.command` from `com.google.android.projection.gearhead`). The app plays only when a caller asks. This looks like the "Start music automatically" setting of Android Auto; check it in a real car |
| NA-1 | No ads in notifications | Pass | Only the media and download notifications |
| IN-1 | Only relevant notifications | Pass | The media notification and the download progress, nothing else |

## Driving situations

| Situation | Result | Notes |
|---|---|---|
| Long run of cloud songs | Pass, 122 minutes | 11 Dec 2026, play debug build of main after #298, phone on Wi-Fi: 46 plus 76 minutes in one app process, playing every minute but the 2 minutes after one link drop, no player error, no crash or ANR. The adb link from the head unit to the phone dropped twice (at 44 and 51 minutes into a run); the player paused on focus loss each time and played on when the head unit came back. An earlier run on 10 Dec reached 68 minutes over a VPN |
| Long run of radio | Not run | Radio is out of the app (D48) |
| Phone locked | Pass | The sleep key during playback: buttons kept working. Android Auto keeps the phone awake while it projects |
| Phone call | Not run on the head unit | Passed on the emulator on 19 Nov 2026 (manual tests 1 and 2). A real car step |
| Navigation prompt | Not run | Audio focus ducking is done by ExoPlayer (manual test 3). A real car step |
| Network lost for 40 s | Pass | Airplane mode while a cloud song played: it played on from its buffer, no error, no stuck state |
| App killed and resumed | Pass | Force stop while paused: the car reconnected and restored the queue, paused |
| Media Controller Test app | Covered by tests | `SessionCallerAccessTest` refuses unknown callers; the app was not installed on the phone |
| Real car | My step, in a real car | Gemini, a call, a navigation prompt, and a drive of 2 hours with the usage log on |

## Found in this pass

- #293: the car showed only a loading circle in the debug build since #290. Fixed in PR #294.
- #295: the Play listing draft is out of date (EP-1).
