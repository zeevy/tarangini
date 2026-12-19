# Android Auto: how to test

Tarangini shows in Android Auto as a media app. The car draws the screens; the app gives it the session, the lists and the buttons. This page says how to see the app in a car screen on a desk, with the Desktop Head Unit (DHU) of Google.

The official pages are [Test Android apps for cars](https://developer.android.com/training/cars/testing) and [Desktop Head Unit](https://developer.android.com/training/cars/testing/dhu). Read them when a step here no longer fits.

## What you need

- A computer with a screen, Android Studio and `adb`
- An Android phone with the Android Auto app and USB debugging on
- A debug build of Tarangini on the phone: `./gradlew :app:installDebug`

## One time setup

1. In Android Studio open the SDK Manager, the tab "SDK Tools", and install "Android Auto Desktop Head Unit Emulator". It lands in `extras/google/auto` of the Android SDK folder.
2. On the phone open Settings, search for "Android Auto" and open its settings page.
3. Scroll to "Version" and tap it ten times, then accept the developer mode.
4. Open the menu with the three dots and pick "Developer settings". Switch on "Unknown sources". Without it Android Auto hides every app that did not come from the Play Store, and a debug build of Tarangini does not show.

## Start the head unit

1. On the phone, in the Android Auto settings, open the three dot menu and pick "Start head unit server".
2. On the computer forward the port: `adb forward tcp:5277 tcp:5277`
3. Start the head unit from the `extras/google/auto` folder: `./desktop-head-unit` (on Windows `desktop-head-unit.exe`).
4. The car screen opens in a window. Open the app list there and pick Tarangini.

When the window stays black, stop the head unit server on the phone, start it again and repeat step 2.

The head unit also runs without a window: `./desktop-head-unit -h`. It then reads commands on its input, such as `tap 433 437`, `keycode media_next` or `screenshot car.png` (`help` lists them all), so a run can be driven over ssh. The car screen is 800 by 480. Search opens the voice input, which needs a microphone.

On a Linux box with no display, start it with `SDL_VIDEODRIVER=dummy`, or it stops with "SDL_CreateWindowRenderer failed". If `libc++.so.1` or `libc++abi.so.1` is missing, point `LD_LIBRARY_PATH` at a folder that has them, for example `emulator/lib64` of the Android SDK. There is no swipe command, so a list longer than the screen cannot be scrolled. For a taller screen pass `-c headunit.ini` with `resolution = 1280x720` under `[general]`; Library then shows all six rows down to Playlists.

Voice works without a window too. The head unit needs a sound device for its microphone, or `mic play` fails with "Device unavailable". On a box with no sound card, run PipeWire and WirePlumber for your own user (with `XDG_RUNTIME_DIR` set to a private folder) and add a silent source with `pw-cli create-node adapter '{ factory.name=support.null-audio-sink node.name=fake-mic media.class=Audio/Source/Virtual audio.position=[MONO] }'`. Start the head unit with the same `XDG_RUNTIME_DIR`. Then send `mic begin` and, about a second later, `mic play voice.wav`. The file is 16 kHz, mono, 16 bit. A spoken file can be made with a text to speech tool. The Assistant shows what it heard at the foot of the car screen.

## What to check

The result of each car app quality rule, and of the driving situations, is in [AUTO-QUALITY.md](AUTO-QUALITY.md).

The checks are rows 65 to 93 and rows 97, 101, 103 and 163 of [MANUAL-TESTS.md](MANUAL-TESTS.md). Run them after every change to the player, the session or the browse tree, and write the run in the results table there.

## Like a song without looking

Press Previous while a song plays, so it starts again. Then pause and play within 10 seconds. The song is added to Favourites and the heart of the car fills. The gesture only adds a song, it never removes one, and it works only while Android Auto is connected. The mute key of the car counts too when the phone sees it: some cars send a pause or take the sound for a moment, others mute only their own amplifier, and then the phone cannot see it. See [ADR 0079](adr/0079-car-like-gesture.md).

## Check that other apps are refused

The [Media Controller Test](https://github.com/googlesamples/android-media-controller) app of Google connects to a media app the way a car does. Tarangini refuses it, because it is not one of the callers the app knows (see [ADR 0025](adr/0025-android-auto-setup.md)). The test app must list Tarangini and fail to connect. This needs no head unit.

## Usage log of the debug build

The debug build writes what happens in the car to a log on the phone (ADR 0082): voice requests and their answers, car lists and searches, caller commands, and play, pause, song changes and errors. One file per day, kept for 14 days.

Pull it with the phone connected to adb:

```sh
adb exec-out run-as com.siliconcircuits.tarangini ls files/usage-log
adb exec-out run-as com.siliconcircuits.tarangini cat files/usage-log/usage-2026-12-10.jsonl > usage.jsonl
```

Each line is a JSON object with `t` (time with offset), `e` (event) and the values of the event. For example, `queue.set` with `spoken` is a voice request, and `songs` and `first`, or `error`, is the answer.

