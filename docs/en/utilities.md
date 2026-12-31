[← Documentation](README.md)

# Utilities

How a device is, what takes its space and what is failing on it.

<p align="center"><img src="../images/windows-apps.webp" width="760" alt="The Apps tab on Windows, with the buttons to send, save as APK, turn off and uninstall"></p>

## Overview

Battery with its temperature, storage, memory, model, Android version and security patch, processor, screen and how long the device has been on.

## Apps and cleanup

- **What each app takes**, with its cache apart. Android measures it once a day, so a new device can show nothing yet.
- **Clear all caches** deletes the temporary files of every app. Nothing of yours is lost; some apps open a little slower the first time.
- **Turn off** makes an app disappear and stop running without losing its data. You can turn it on again from the same place.
- **Uninstall** deletes the app and its data.

> [!CAUTION]
> Some apps came with the phone and other functions depend on them. The ones Android cannot work without are marked as needed and cannot be turned off. If something stops working after turning one off, turn it on again.

## Live log

What the device and its apps write (logcat), as it happens. Filter by level, by text, by one app, or see only crashes.

On Windows, **Crashes** lists the apps that failed since the device was turned on, with what the crash says, and saves it to the PC.

## Record the screen

A video without sound. On Windows it is saved in `Videos\Android Utilities`; on Android, in **Movies** on your phone.

## On your own phone

The Android version can use these tools, except recording, on the phone it is installed on. It needs [Shizuku](https://shizuku.rikka.app/), a free app that gives others the permissions of adb without root.

1. Install Shizuku and start it with Wireless debugging.
2. In Android Utilities, open **This phone** and allow it.

Shizuku stops each time the phone restarts, and has to be started again.

## Commands

On Windows, the **Commands** page runs any adb or shell command on the chosen device, with buttons for the usual ones. Up and Down recall earlier commands.
