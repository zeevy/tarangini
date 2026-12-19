# ADR 0084: Material 3 design in indigo

- Status: accepted, 11 Dec 2026. Replaces the looks of D107 and D90.
- Decision D129. Issue #300.

## Context

The app had a retro hardware look: a dot matrix display, lamps, glass buttons, eight display colours, a Mono theme and three bundled fonts. It needed its own colour views, its own parts and a visualiser fed by a level meter in the audio chain. Every new screen had to follow all of it. The new design is plain Material 3 in indigo, in light and dark. This ADR records how the app moved to it and what was removed.

## Decisions

| Decision | Options looked at | Why |
|---|---|---|
| Restyle the screens in place, module by module. View models, routes, database and playback keep their shape. The old theme objects stayed as thin views of the new scheme until the last screen had moved, then were deleted | Build parallel screens and switch over at the end. Change only the colours | Parallel screens would double every screen and every test for a while. Colours alone leave the display, lamps and glass parts in place, so the app would still be two looks in one |
| One fixed indigo colour scheme in light and dark (`taranginiColorScheme` in `core:ui/theme/Scheme.kt`). A test checks 4.5:1 contrast for every text pair | Keep eight display colours | One scheme is one thing to check and to draw. The eight colours needed an ink per colour for text on light grounds |
| A Dynamic colour switch in Settings, off at first, on the existing key `dynamic_colour_on`. When on, the scheme comes from the wallpaper (`dynamicLightColorScheme`, `dynamicDarkColorScheme`) | No wallpaper colours | Android 12 is the lowest version, so the call is always there. The wallpaper scheme is made by Material and is not corrected by the app |
| Theme is Auto, Light or Night (`Look.FOLLOW_PHONE`, `LIGHT`, `DARK`, key `theme_mode`). `Look.MONO` is removed; a phone that saved it reads as `DARK` | A new key and a migration | The old values keep their meaning, so nothing is moved |
| System fonts and the standard Material 3 type scale (`AppTypography`). Manrope, Space Grotesk, Doto and JetBrains Mono, their licence texts and catalogue rows are removed | Keep the bundled fonts | The system fonts already draw the Indian scripts, and the app has fewer files and licences to keep |
| Standard Material 3 parts replace the shared look parts. `AppText`, `Radii`, `Spacing`, `IconSize` and `AppShapes` stay as the one source of sizes, and `LiteralScanTest` still keeps numbers out of the screens | Keep the custom parts under new names | A Material part brings its own states, sizes and accessibility. Radio, which is frozen, got the plain Material back button |

## Removed

- `DisplayColour`, its setting and swatches, `DisplayPalette`, `MonoPalette`, `LookColors`, `lookColors` and `displayPalette`.
- The visualiser and everything that fed it: `SpectrumVisualiser`, `VisualViewModel`, `SoundVisual`, `AudioLevels`, `LevelMeter`, `LevelMeterProcessor`.
- `DotSeekBar`, `ScrollingTitle`, `DisplayChoice`, `Glass`, `GlassPanel`, `Lamp`, `LedChip`, `LookCards`, `LookButtons`, `PanelParts`, `PillChip`, `Surfaces`, `songFormatText`, `BackButton`.
- Drawables and strings that nothing uses.

## Drawn in the design, settled later (#302, 12 Dec 2026)

These are new behaviour and not a look, so #300 left them out. #302 built some and dropped the rest.

Built: "Song details" in the song menu, play count and added date, dimmed rows for songs that cannot play offline, and a region list on the S3 screen.

| Dropped | Why |
|---|---|
| Gapless switch | "Off" cannot be honest: the decoder still trims the silence by itself (ADR 0007) |
| Pause on unplug switch | "Off" also stops the pause when a Bluetooth car or headset drops, and the phone speaker then plays out loud |
| Playback speed row in Settings | Speed goes back to 1x with every new queue, so a row in Settings would look like a lasting choice |
| Car mode opening by itself, and its "Connected to car stereo" chip | Android does not let an app in the background open a screen, and finding a car needs the nearby devices permission |
| "Hide from library" | It needs a mark that survives scans and a screen to unhide. The folder and short track filters cover most of it |
| Folders chip in search | The Library has a Folders list. Finding songs by folder name needs a new search column |
| "Use S3 only for now" | The scan must then run without the audio permission, where a mistake marks every phone song as gone |
| "Hide songs that can't play" and the count | The download state is not in the database, so hiding rows would break paging and letters. The dimming shows the same thing |

## Consequences

- The volume levelling switch in Settings stays. Only its tag on the old display is gone.
- `docs/design/DESIGN.md` is a short page that points here.
