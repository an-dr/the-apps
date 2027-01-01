<div align="center">

# 📱 The Apps

[![Build](https://github.com/an-dr/the-apps/actions/workflows/build-apk.yml/badge.svg?branch=main)](https://github.com/an-dr/the-apps/actions/workflows/build-apk.yml) [![Download the latest APK](https://img.shields.io/badge/download-latest%20APK-blue)](https://github.com/an-dr/the-apps/releases/latest) [![Add to Obtainium](https://img.shields.io/badge/Obtainium-add-8A2BE2)](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/an-dr/the-apps) [![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](https://github.com/an-dr/the-apps/releases/latest) [![Kotlin and Jetpack Compose](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)](https://developer.android.com/compose) [![Line coverage at least 95%](https://img.shields.io/badge/coverage-%E2%89%A5%2095%25-brightgreen)](.github/workflows/build-apk.yml) [![License: GPL v3](https://img.shields.io/badge/license-GPLv3-blue.svg)](LICENSE) [![AI Level 4](https://ai-level.dev/badge/standard/4.svg)](https://ai-level.dev/level-4)

**An Android app drawer sorted into groups, and a home screen that turns any app's widgets and icons into frosted glass.**

<img src="docs/images/home.jpg" width="31%" alt="Home screen: see-through, blurred widgets of different shapes, resized icons and a dock"> <img src="docs/images/drawer-productivity.jpg" width="31%" alt="Drawer on the Productivity group, with a widget and favourites under the apps"> <img src="docs/images/drawer-entertainment.jpg" width="31%" alt="Drawer on the Entertainment group, with folders and themed icons">

</div>

## 🧊 Any widget, any icon: frosted glass

<img src="docs/images/glass-widgets.jpg" width="49%" align="right" alt="Widgets of several apps as frosted glass: square, pill, circles, and a round music widget with two buttons">

Widgets come from different apps, and each brings its own background. On the home screen of The Apps they all become one set:

- **Widgets of other apps**, not only its own, with no support needed from their makers.
- **Any shape:** glass and outline follow circles, pills and widgets made of several parts.
- **Still readable:** only the background turns to glass. Text and pictures stay solid.
- **Any app icon:** each gets the same glass, in any size, as a circle, a square or a wide tile.
- **Your mix:** set how see-through, how blurred and how outlined it is, for each widget or for all with a style.

<br clear="right">

<img src="docs/images/glass-icons.jpg" width="100%" alt="Frosted glass icons in different sizes and shapes, above a dock of icons in the same style">

**Good to know:** making other apps' widgets see-through needs Android 13. The blur needs [access to your wallpaper](#-configuration). A widget whose background is a photo keeps it, but can still get an outline.

## 🗂️ A drawer in groups

<img src="docs/images/groups.jpg" width="49%" align="right" alt="Bottom of the drawer: a widget and favourite apps of the group, and two rows of group tabs">

One long alphabetical list makes you search for apps you already know the place of. Here they are in groups, and the groups are at the bottom, where your thumb is:

- **One touch to any group**, or slide along the tabs to look through them.
- **Each group is its own space**, with its own apps, folders, favourites and widgets.
- **Your order:** choose the tabs' names and icons, and arrange apps by hand or from A to Z.
- **Over any launcher:** keep the one you have and use only the drawer, or switch on the home screen as well.

<br clear="right">

## 📦 Installation

1. Download the APK from the [latest release](https://github.com/an-dr/the-apps/releases/latest).
1. Open it on your phone and allow installing from this source when Android asks.

For updates without looking for them, [add the app to Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/an-dr/the-apps).

You need Android 8.0 or newer. To update by hand, install the newer APK over the old one; your settings stay.

## 🚀 Getting started

1. **Open the drawer** from its icon, or add its Quick Settings tile.
1. **Switch groups** by touching the tabs at the bottom, or slide along them.
1. **Sort your apps:** hold a tab to add or change groups. In edit mode, drag one app onto another to make a folder.
1. **Pick a look** under **Settings → Styles**.
1. **Try the home screen** under **Settings → Use as home screen**. It is off until you switch it on. Swipe up for the drawer, down for notifications.

## ✨ And more

- 🔍 **Fast search:** pull the drawer up and type a name or initials, on a keyboard built into the drawer.
- 🏠 **A home screen of its own:** pages, a dock, icons and folders in any size, and widgets that stack. Slide along the page indicator to travel, hold it to name a page. Pinch for an overview to add, name and delete pages, and to choose the home page.
- 🎨 **Styles:** 12 built in, from Monochrome to Glass and Terminal. Copy one, change it, and use it for icons, folders and widgets.
- 🧩 **Its own widgets:** clock, weather, next events, quick controls and more, all in your style.
- 🎬 **Animations that belong together:** apps open out of their icon, whatever its shape, and close back into it.
- 🔒 **Private space:** a lock button in the drawer, or pulling it up very far, opens the apps of Android's private space on a page of their own.
- 🪟 **Split screen:** hold an app and choose **Open in split screen** to put it next to the one you were using.
- 💾 **Backup:** export your setup to a file. It works on another phone too, but other apps' widgets have to be added again there.

## 🔧 Configuration

Everything is in the app's settings, with a live preview. These parts need something from you:

| What                                  | Needs                                                                                          | Without it                                          |
| ------------------------------------- | ---------------------------------------------------------------------------------------------- | --------------------------------------------------- |
| Blur on the home screen               | Access to your wallpaper, through [Shizuku](https://shizuku.rikka.app/) or access to all files | Simply see-through                                  |
| Weather widgets                       | Internet; the data comes from [Open-Meteo](https://open-meteo.com/)                            | No weather                                          |
| Split screen                          | Accessibility or usage access, depending on the method you choose                              | Android decides, and often opens the app fullscreen |
| Private space                         | Android 15, and The Apps as your default home app                                              | No lock button                                      |
| Next events widget                    | Access to your calendar                                                                        | No events                                           |
| Opening it with the assistant gesture | The Apps chosen as the phone's assistant app                                                   | Icon, tile or an automation app instead             |

Automation apps can control the drawer too. Start `dev.an_dr.theapps.ToggleActivity` with one of these actions:

```text
dev.an_dr.theapps.action.TOGGLE
dev.an_dr.theapps.action.OPEN
dev.an_dr.theapps.action.CLOSE
```

## 🧰 Development

You need the Android SDK, JDK 17 and Gradle 8.11 or newer.

```sh
gradle testDebugUnitTest lintDebug assembleDebug
```

The tests need no phone: Robolectric simulates Android, and the screens are touched as a finger would. To see which lines no test reaches:

```sh
gradle koverXmlReportDebug
python3 scripts/coverage.py app/build/reports/kover/reportDebug.xml --missed
```

A release build is only signed on GitHub, where the private key is kept as a secret. Your own is unsigned until you sign it with a key of yours.

Versions follow [semver](https://semver.org) and are set in `version.properties`. Every push to `main` is tested and built; one that raises the version is also published as a [release](https://github.com/an-dr/the-apps/releases). All tests have to pass and cover at least 95% of the lines. Other branches are only tested.

The code is in `app/src/main/java/dev/an_dr/theapps`:

| Path   | What is in it                                                                                 |
| ------ | --------------------------------------------------------------------------------------------- |
| `data` | Settings and layout models, and their storage                                                 |
| `ui`   | Compose screens; start with `DrawerScreen`, `HomeScreen`, `SearchScreen` and `SettingsDialog` |

`app/src/test` holds the unit tests, and takes pictures of the main screens for checking how they look.

Gesture handlers outlive recompositions: read parameters and callbacks in them through `rememberUpdatedState`, or key the handler on what it captures.

## 🔍 AI disclosure

This project is level 4 (`HEAVY AI`) on the [ai-level.dev](https://ai-level.dev) scale: AI wrote most of the code and the tests, with limited human review of the code. A person decides what gets built and how it should feel. Automated tests and lint have to pass before each release.

## 📄 License

[GNU General Public License v3.0](LICENSE), copyright 2026 Andrei Gramakov.

You may use, change and share The Apps, also for money. If you pass it on, changed or not, keep the copyright notices and give your users the source code under the same license.

## 📈 Status

Actively developed, with frequent releases. It is made for its author's own phone, a Nothing phone on Android 17, so expect rough edges on others.
