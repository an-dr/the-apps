<div align="center">

# 📱 The Apps

[![Build](https://github.com/an-dr/the-apps/actions/workflows/build-apk.yml/badge.svg?branch=main)](https://github.com/an-dr/the-apps/actions/workflows/build-apk.yml) [![Release](https://img.shields.io/github/v/release/an-dr/the-apps?color=blue)](https://github.com/an-dr/the-apps/releases/latest) [![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](https://github.com/an-dr/the-apps/releases/latest) [![Kotlin and Jetpack Compose](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)](https://developer.android.com/compose) [![Line coverage at least 95%](https://img.shields.io/badge/coverage-%E2%89%A5%2095%25-brightgreen)](.github/workflows/build-apk.yml) [![AI Level 4](https://ai-level.dev/badge/standard/4.svg)](https://ai-level.dev/level-4)

**An Android app drawer that opens over any launcher, with an optional home screen of its own.**

<img src="docs/images/home.jpg" width="31%" alt="Home screen: see-through, blurred widgets of different shapes, resized icons and a dock"> <img src="docs/images/drawer-productivity.jpg" width="31%" alt="Drawer on the Productivity group, with a widget and favourites under the apps"> <img src="docs/images/drawer-entertainment.jpg" width="31%" alt="Drawer on the Entertainment group, with folders and themed icons">

</div>

## 🎯 Why

One long alphabetical list makes you search for apps you already know the place of. The Apps keeps them in groups at the bottom of the screen, where your thumb is, and gives each group its own favourites, folders and widgets.

You can keep your launcher and use only the drawer. If you want the same look everywhere, switch on the home screen as well.

## 📦 Installation

1. Download the APK from the [latest release](https://github.com/an-dr/the-apps/releases/latest).
1. Open it on your phone and allow installing from this source when Android asks.

You need Android 8.0 or newer. To update, install the newer APK over the old one; your settings stay.

## 🚀 Getting started

1. **Open the drawer** from its icon, or add its Quick Settings tile.
1. **Switch groups** by touching the tabs at the bottom, or slide along them.
1. **Sort your apps:** hold a tab to add or change groups. In edit mode, drag one app onto another to make a folder.
1. **Pick a look** under **Settings → Styles**.
1. **Try the home screen** under **Settings → Use as home screen**. It is off until you switch it on. Swipe up for the drawer, down for notifications.

## ✨ Features

- 🗂️ **Groups instead of one list:** tabs with your own icons, and folders, favourites and widgets in each group.
- 🔍 **Fast search:** by name or initials, with a keyboard built into the drawer.
- 🏠 **A home screen of its own:** pages, a dock, icons and folders in any size, and widgets that stack.
- 🎨 **Styles:** 12 built in, from Monochrome to Glass and Terminal. Copy one, change it, and use it for icons, folders and widgets.
- 🫧 **See-through widgets from any app:** background, blur and outline follow the widget's real shape, and its text stays readable.
- 🧩 **Its own widgets:** clock, weather, next events, quick controls and more, all in your style.
- 🎬 **Animations that belong together:** apps open out of their icon, whatever its shape, and close back into it.
- 🪟 **Split screen:** hold an app and choose **Open in split screen** to put it next to the one you were using.
- 💾 **Backup:** export your setup to a file. It works on another phone too, but other apps' widgets have to be added again there.

## 🔧 Configuration

Everything is in the app's settings, with a live preview. These parts need something from you:

| What                                  | Needs                                                                                          | Without it                                          |
| ------------------------------------- | ---------------------------------------------------------------------------------------------- | --------------------------------------------------- |
| Blur on the home screen               | Access to your wallpaper, through [Shizuku](https://shizuku.rikka.app/) or access to all files | Simply see-through                                  |
| Weather widgets                       | Internet; the data comes from [Open-Meteo](https://open-meteo.com/)                            | No weather                                          |
| Split screen                          | Accessibility or usage access, depending on the method you choose                              | Android decides, and often opens the app fullscreen |
| Next events widget                    | Access to your calendar                                                                        | No events                                           |
| Opening it with the assistant gesture | The Apps chosen as the phone's assistant app                                                   | Icon, tile or an automation app instead             |

Automation apps can control the drawer too. Start `com.quickdrawer.app.ToggleActivity` with one of these actions:

```text
com.quickdrawer.app.action.TOGGLE
com.quickdrawer.app.action.OPEN
com.quickdrawer.app.action.CLOSE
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

Every push to `main` is tested, built and published as a [release](https://github.com/an-dr/the-apps/releases), but only if all tests pass and they cover at least 95% of the lines. Other branches are only tested.

| Path                                         | What is in it                                                                                 |
| -------------------------------------------- | --------------------------------------------------------------------------------------------- |
| `app/src/main/java/com/quickdrawer/app/data` | Settings and layout models, and their storage                                                 |
| `app/src/main/java/com/quickdrawer/app/ui`   | Compose screens; start with `DrawerScreen`, `HomeScreen`, `SearchScreen` and `SettingsDialog` |
| `app/src/test`                               | Unit tests, and pictures of the main screens for checking how they look                       |

Gesture handlers outlive recompositions: read parameters and callbacks in them through `rememberUpdatedState`, or key the handler on what it captures.

## 🔍 AI disclosure

This project is level 4 (`HEAVY AI`) on the [ai-level.dev](https://ai-level.dev) scale: AI wrote most of the code and the tests, with limited human review of the code. A person decides what gets built and how it should feel. Automated tests and lint have to pass before each release.

## 📈 Status

Actively developed, with frequent releases. It is made for its author's own phone, a Nothing phone on Android 17, so expect rough edges on others.
