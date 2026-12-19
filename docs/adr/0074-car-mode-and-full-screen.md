# ADR 0074: Car mode and Full screen

- Status: accepted, 5 Dec 2026. Builds on ADR 0019 (now playing), ADR 0060 (player tab) and ADR 0070 (new look).
- Decisions D111 (car mode) and D112 (full screen).
- Rules: A10, U1, U2, U6, U9, U10, T1, T4.

## Context

The More menu of the full player had an entry "Car mode" that did nothing. The design has a Car mode screen for a phone on a mount: a song card, three big keys, and Like and Shuffle buttons. Settings also needs a way to hide the system bars in the whole app.

Android Auto is a separate path and does not change.

## Decisions

| Decision | Options looked at | Reason |
|---|---|---|
| Car mode is a route in `feature:player` (`CarModeRoute`, `CarModeScreen` with a stateless `CarModeContent`). `app/navigation` joins it as it joins the full player, and `PlayerTargets.onOpenCarMode` opens it | A dialog on top of the full player; a new activity | A route gets Back, the back stack and the shell rules for free. A second activity would need its own connection to the player |
| It uses `NowPlayingViewModel`, so the player is reached only through `PlaybackController`, and Like uses the same favourite path as the full player | A new view model | Nothing new to keep in step. No second `MediaController` |
| The keys are 96 dp for Previous and Next, and Play fills the width that is left up to 156 dp. In a window wider than high the song is on the left and the keys on the right. With a font scale above 1.3 the cover goes above the words and the buttons go one under the other | One layout for all sizes | The keys stay at least 96 dp at 320 dp width, and nothing is cut in the largest font. The page scrolls when it must |
| Keep the screen on with `FLAG_KEEP_SCREEN_ON` and hide the system bars from a `DisposableEffect` (`CarModeWindow`). On leave the flag is removed, and the bars come back only if they were showing when Car mode opened (with Full screen on they were already hidden) | Do it in `MainActivity` from the route | The effect lives and dies with the screen, so nothing can be left on |
| Full screen is the key `full_screen` (default false) on `ThemeSettings`, with the switch in the App theme card | A new repository; a place in `SettingsRepository` | `ThemeSettings` already holds the look choices of the window. `SettingsViewModel` has no room for another constructor parameter |
| `MainActivity` applies it through `FullScreenBars`: hide on every change and every time the window gets focus, show once when the switch goes from on to off. The mode is `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`. | Apply it only at start | Android shows the bars again after a dialog or a swipe, so they are hidden again |

## Consequences

- With Full screen off, Car mode is the only place that hides the bars. `FullScreenBars` touches them only after it hid them, so it does not show them under Car mode.
- The design text "Opens by itself when the phone joins your car" is not built. The footer is left out until that feature exists.
- The subtitle "Connected to car stereo" of the design is "Big buttons for driving", because the app does not know about the car.
- The seek bar is the dotted seek bar of the player, not the plain line of the picture.
- Car mode is opened from a row in the Playback card of Settings, and from the More menu of the full player. The car buttons of the Player, Library and Favourites headers are removed, so the headers carry less (12 Dec 2026).
