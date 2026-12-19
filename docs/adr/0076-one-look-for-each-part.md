# ADR 0076: One look for each part

- Status: accepted, 5 Dec 2026. Builds on ADR 0059 (hardware player look) and ADR 0053 (light and dark look).
- Replaced by ADR 0084 for the look.
- Decision D117.

## Context

A scan of every screen picture against the design found the same kind of part drawn in many ways. The main button had three looks, icon buttons six, a "selected" fill seven shades, and corner radii, spacing and font sizes were written as numbers in each screen. Library showed a system toast, the player a snackbar and Settings nothing. Some texts failed the contrast check with some display colours, and some screens cut text at the largest font.

## Decisions

- Sizes have one source in `core:ui/theme`: `Radii` (panel 16, list card 14, display 10, button 10, row 8), `Spacing` (with the 12 dp screen margin, gap and panel padding of the design), `AppText` (the named text styles) and `IconSize`. `AppShapes` follows `Radii`.
- `LiteralScanTest` in `core:ui` reads the source of every module and fails on `RoundedCornerShape(<number>.dp)` or `fontSize = <number>.sp` outside the theme folder. Its allow list is empty and only shrinks: a listed file with no number left also fails.
- Shades have names in `LookColors`: `selectedFill`, `selectedEdge`, `matchFill`, `glassTop`, `glassBottom`, `glassEdge`, `mutedText`, `faintText`, `offIcon`. Glass is drawn by `Modifier.glass`. Floating sheets and cards share `PanelBrush`.
- Shared parts: `AccentAction` and `QuietAction` (the main button, 48 dp, 10 dp radius), `IconKey` (48 dp, plain for header tools, wash for tools in content and Back, glass over a cover), `ScreenHeader` with `HeaderDot`, `ListPlayHeader` for every list that can be played, `PillSwitch` (`LedSwitch` is gone), `ThemedAlertDialog` (Cancel on the left, an action that removes is red, an optional second action) and `ChoiceDialog` (a radio mark per line).
- Feedback is one snackbar placed by the shell. Screens post through `LocalAppMessages`; the S3 screen has its own host because it is its own activity. Messages are fixed texts from resources, never a file name or an error text.
- Large font: a row puts its time on a line of its own under the text, the format tiles stack, the bottom bar caps its label font at 1.5, and car mode and the screen header title cap their font at 1.3. The title is already large, and at full scale a title such as "Favourites" next to two keys was cut to a few letters.

## Consequences

- A new screen gets the design by using the shared parts; a number in a screen fails the build.
- A change of a radius or a shade is made once, in the theme, and every screen follows.
- An Up next row opens the same song sheet as the Library, with Move up, Move down and Remove as extra lines. The song is looked up by its address when the menu opens; a stream or an item the library does not know gets only the queue lines.
