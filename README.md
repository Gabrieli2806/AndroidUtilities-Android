# Android Utilities for Android

See and control another Android phone from yours, over Wi-Fi. No root, no PC, and nothing to install on the other
phone. Part of the G2806 app family; the Windows version is
[AndroidUtilities-WinUI](https://github.com/Gabrieli2806/AndroidUtilities-WinUI).

<p align="center"><img src="docs/images/control.jpg" width="300" alt="The other phone's home screen inside the app, with Back, Home, Recents, Keyboard and More in a bar on top"></p>

## What it does

**Control.** The other phone's screen, live, with touch. A keyboard, a mouse or a gamepad connected to your phone
reaches the other one as a real device, so games see it as one. Text is copied and pasted both ways, and the other
screen can be off meanwhile.

**Pair once.** Show a QR code and scan it from the other phone, or type the six-digit code it shows. After that it
connects by itself while Wireless debugging is on.

<p align="center"><img src="docs/images/pair.jpg" width="300" alt="The pairing window with its three steps and a QR code"></p>

**Apps.** Send an app you have to the other phone, or several at once, and bring one from it. Install an APK file, or
save an app as an APK. Only the app goes: not its data or accounts.

**Files.** Go through the other phone's folders, bring files, and send yours to the folder on screen. Nothing is ever
replaced: a repeated name gets a number. Single files only, not whole folders, and hidden ones are not shown.

<p align="center"><img src="docs/images/files.jpg" width="300" alt="The Download folder of the other phone with two files marked to be brought"></p>

**Utilities.** Battery, storage and system details, what each app takes, clearing caches, turning apps off, a live log
(logcat) and screen recording. All but the recording also work on your own phone through
[Shizuku](https://shizuku.rikka.app/).

<p align="center"><img src="docs/images/utilities.jpg" width="300" alt="The Utilities tab: battery, storage, memory, system, and the entries for files, cleanup, live log and recording"></p>

## What it needs

- Your phone: Android 8 or later.
- The other phone: Android 11 or later, with Developer options and **Wireless debugging** on.
- Both on the same Wi-Fi. The app talks only to the other phone, never to the internet.

English and Spanish.

## Build

JDK 17 or later and the Android SDK (API 37). The build downloads scrcpy's server and checks its SHA-256.

```powershell
.\gradlew.bat :shared:test
.\gradlew.bat :app:assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

## Credits

Created by Gabrieli2806. Help and bug reports: [Discord](https://discord.gg/s5w2HEGvdX). More apps:
[g2806.net/apps](https://g2806.net/apps).

The screen comes from [scrcpy](https://github.com/Genymobile/scrcpy)'s server, by Genymobile and Romain Vimont. The rest
is in [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).
