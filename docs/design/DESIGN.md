# Design

The app is plain Material 3 in indigo, in light and dark. The record of the decision is [ADR 0084](../adr/0084-material-3-design.md). The pictures of every screen are the screenshot tests in `src/test/screenshots/` of each module, and a few are in `docs/screens/`.

## Screens

Player, Library (Songs, Albums, Artists, Folders, Genres, Playlists), Album, Favourites, Search, no results, Settings, song menu, first run, audio permission, connect S3, offline, car mode and the full player.

## Colour roles

The scheme is `taranginiColorScheme(dark)` in `core:ui/theme/Scheme.kt`. A screen uses roles, never a colour value.

| Role | Used for |
|---|---|
| `primary`, `onPrimary` | Main buttons, the play button, the seek line, switches that are on |
| `primaryContainer`, `onPrimaryContainer` | The summary card of Favourites, the match mark in search |
| `secondaryContainer`, `onSecondaryContainer` | A picked tab or chip, the row that plays |
| `surfaceContainer` | The ground of a screen |
| `surfaceContainerLow` | Cards and lists |
| `onSurface`, `onSurfaceVariant` | Text, and second text and icons |
| `error` | Delete actions and error lines |
| `inverseSurface`, `inverseOnSurface`, `inversePrimary` | Snackbars |

## Type and sizes

Fonts are the fonts of the phone. Text styles come from `AppText`, corners from `Radii`, spacing from `Spacing` and icon sizes from `IconSize`, all in `core:ui/theme`. Touch targets are 48 dp or more, and 96 dp in car mode. Dynamic colour replaces the scheme with the colours of the wallpaper.
