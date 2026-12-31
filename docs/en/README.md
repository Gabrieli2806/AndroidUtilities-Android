# Android Utilities

Languages: **English** · [Español](../es/README.md)

See and control an Android phone or tablet from your Windows PC, or from another Android phone. It works over Wi-Fi, needs no root and installs nothing on the phone you control.

<p align="center"><img src="../images/windows-utilities.webp" width="760" alt="Android Utilities on Windows: battery, storage, memory and system details of a device"></p>

> [!NOTE]
> Both versions are in development and there is nothing to download yet. The code of the Android version is on GitHub and [can be built](build.md).

## Two versions

They do the same job from different places, and each works on its own.

| | On Windows | On Android |
| --- | --- | --- |
| Connects over | Wi-Fi or USB | Wi-Fi |
| Screen | Its own window; several devices at once | Inside the app, one at a time |
| Apps in their own window | Yes | No |
| Keyboard, mouse and gamepad | As real devices, in game mode | As real devices |
| Files | Files and folders | Single files |
| Utilities | On the connected device | On the other phone, and on yours with Shizuku |
| Commands and AI agents | Yes | No |

## What you can do

- [Pair a phone once](connect.md), with a QR code or a six-digit code.
- [See its screen and control it](control.md), games included.
- [Move apps and files](apps-and-files.md) between devices.
- [Look after it](utilities.md): battery, storage, caches, live log and screen recording.
- [Let an AI agent test your app](ai-agents.md) on a real device, from Windows.

## Requirements

**On Windows**

- Windows 10 version 2004 or later, 64-bit.
- adb, from Google's [Platform-Tools](https://developer.android.com/tools/releases/platform-tools).

**On Android**

- Your phone: Android 8 or later.

**The device you control**

- Android 11 or later to connect over Wi-Fi. With a USB cable, older versions work too.
- Developer options turned on.
- Android 10 or later to open an app in its own window.

## Known limitations

- Recordings have no sound.
- The Android version does not copy whole folders and does not show hidden files.
- Not tried yet with real hardware: game mode with a physical mouse or gamepad on Windows, and scanning the QR code of the Android version with a phone's camera. Both work in tests with emulators.

## Help

Questions and problems: [Discord](https://discord.gg/s5w2HEGvdX).

The screen comes from the server of [scrcpy](https://github.com/Genymobile/scrcpy), by Genymobile and Romain Vimont (Apache License 2.0).
