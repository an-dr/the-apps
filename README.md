# The Apps

An Android app drawer that opens over any launcher, with an optional home screen of its own.

## Drawer
- Groups as tabs, folders, favourites and widgets per group, manual or A–Z order.
- Search with its own keyboard, ranked by name and initials.
- Themed icons (shape, plate, glyph, colour) for apps and folders.
- Edit mode for everything that moves, hides or renames.
- Opens from its icon, a Quick Settings tile, the assistant gesture, or the actions `com.quickdrawer.app.action.TOGGLE`, `OPEN` and `CLOSE` on `com.quickdrawer.app.ToggleActivity`.

## Home screen (off by default)
Settings → Use as home screen. Pages, dock, widgets that stack (drop one on another, swipe between them), icons and folders in any size and four shapes; swipe up for the drawer, then hold and drag an app out of it.

## Builds
Every push to `main` runs the unit tests and lint, builds the APK and publishes it under [Releases](https://github.com/an-dr/the-apps/releases). Builds share one signing key and app ID, so each installs over the last.

Local build (Android SDK, JDK 17, Gradle 8.11+): `gradle testDebugUnitTest lintDebug assembleDebug`

## Tests

`gradle testDebugUnitTest` runs everything without a device: Robolectric simulates Android, and the screens are touched like a finger would. Pushes to other branches only run the tests (`tests.yml`); on `main` a release is only made if every test passes and at least 95% of the lines are covered. `python3 scripts/coverage.py app/build/reports/kover/reportDebug.xml --missed` lists what no test reaches (after `gradle koverXmlReportDebug`).

## Code
- `data/`: config and layout models with their storage. `HomeLayout` is pure logic and unit-tested.
- `ui/`: Compose screens. `DrawerScreen`, `HomeScreen`, `SearchScreen` and `SettingsDialog` are the entry points.
- Gesture handlers outlive recompositions: read parameters and callbacks in them through `rememberUpdatedState`, or key the handler on what it captures.
