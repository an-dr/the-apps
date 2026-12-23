# The Apps

An Android app drawer that opens over any launcher, with an optional home screen of its own.

## Drawer
- Groups as tabs, folders, favourites and widgets per group, manual or A–Z order.
- Search with its own keyboard, ranked by name and initials.
- Themed icons (shape, plate, glyph, colour) for apps and folders.
- Edit mode for everything that moves, hides or renames.
- Opens from its icon, a Quick Settings tile, the assistant gesture, or the actions `com.quickdrawer.app.action.TOGGLE`, `OPEN` and `CLOSE` on `com.quickdrawer.app.ToggleActivity`.

## Home screen (off by default)
Settings → System → Home screen. Pages, dock, folders and resizable widgets; swipe up for the drawer, then hold and drag an app out of it.

## Builds
Every push to `main` runs the unit tests and lint, builds the APK and publishes it under [Releases](https://github.com/an-dr/the-apps/releases). Builds share one signing key and app ID, so each installs over the last.

Local build (Android SDK, JDK 17, Gradle 8.11+): `gradle testDebugUnitTest lintDebug assembleDebug`

## Code
- `data/`: config and layout models with their storage. `HomeLayout` is pure logic and unit-tested.
- `ui/`: Compose screens. `DrawerScreen`, `HomeScreen`, `SearchScreen` and `SettingsDialog` are the entry points.
- Gesture handlers outlive recompositions: read parameters and callbacks in them through `rememberUpdatedState`, or key the handler on what it captures.
