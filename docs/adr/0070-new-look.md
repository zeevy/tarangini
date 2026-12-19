# ADR 0070: The new look: app themes, display colours and fonts

- Status: accepted, 5 Dec 2026. Replaces the looks of D51 and D83 and the colours of D90. Design spec: `docs/design/DESIGN.md` (sections 2, 3 and 11).
- Replaced by ADR 0084 for the look.
- Decision D107. Issue #204, epic #212.

## Context

The design spec gives the app one piece of retro hardware, a glowing dot matrix display, in an otherwise calm player. It has four app themes, eight display colours and wallpaper colours, and two new fonts. This ADR covers the base that every screen uses. The screens move to the new parts in their own issues (#205 to #210).

## Decisions

| Decision | Options looked at | Why |
|---|---|---|
| App theme Auto, Night, Day or Mono, saved in the existing `Look` setting (key `theme_mode`): FOLLOW_PHONE is Auto, LIGHT is Day, DARK is Night, MONO is new | A new key and a migration | The old values keep their meaning, so nothing has to be moved; Mono is the Night look with grey and white accents, so Android gets night mode for it |
| `DisplayColour` (8 colours, default Amber) and the wallpaper switch in `ThemeSettings` (`core:domain`, `DefaultThemeSettings`, keys `display_colour` and `dynamic_colour_on`, default off) | Part of `SettingsRepository`. Reusing the old unused key `dynamic_color` | It has its own small interface, as the fade setting has. An old install may hold a value under `dynamic_color` from before the app had its own looks, and that must not switch wallpaper colours on |
| One `DisplayPalette` per colour and theme (`core:ui/theme/Palette.kt`) makes the Material colours (`colorSchemeOf`) and the look colours (`lookColorsOf`). `accent` fills, `ink` is the accent as text | Fixed light and dark schemes as before | One source for every screen; the screens of today change colour at once and move to the new parts later |
| In Day the accent as text is the darker ink of each colour (Amber `#844F00`, Phosphor `#006A22`, Cyan `#006475`, Rose `#B60044`, Violet `#492BFF`, Lime `#4D6300`, Ice `#2B5E95`, Crimson `#B90D00`); the bright colour stays for fills, and the new play button (#205) gets a thin edge in the ink (`playButtonEdge`) | The bright colours as text | The bright colours measure 1.0 to 3.1:1 on the light grounds; the inks are 4.6:1 or better on the ground, on white and on the light display |
| Wallpaper colours on (reverses D83): the accent comes from `dynamicDarkColorScheme` or `dynamicLightColorScheme`, and a colour that is too faint is moved toward white or black until it reaches 4.6:1 on every ground, the display and its own pill (`readableOn`) | Keep D83: no wallpaper colours | The spec asks for it as a switch that is off by default; the contrast stays checked because the colour is corrected in code and the test covers hard wallpaper colours |
| Fonts: Doto (dot matrix, the display only; a static weight 900 file with the Latin letters, 127 KB) and Space Grotesk (titles), both SIL Open Font License, listed on the licences screen. No Indian script font is bundled | Noto Sans Telugu in every font stack | The library holds Telugu, Tamil, Malayalam, Kannada and Hindi titles, and Android already draws them all; a title in another script falls back to the plain font |

## Consequences

- `ColorsTest` checks every Material and look colour pair in all 8 colours in Night and Day, in Mono, and in wallpaper colours that are hard to read (a pale yellow, a dark blue, a mid grey).
- Every screenshot test picture changes colour in this step; the layout changes come with the screen issues.
- Settings has Mono in the app theme row, a Dynamic colour switch and a Display colour row; the full design of Settings comes with #209.
- The old names `LookColors` and `lookColors` stay until the last screen has moved to the new parts.
