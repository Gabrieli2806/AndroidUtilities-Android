[← Documentation](README.md)

# Build the Android version

There are no downloads yet, but the Android version can be built from its code. The code of the Windows version is not public.

## What you need

- JDK 17 or later.
- The Android SDK, with API 37.

## Steps

```powershell
git clone https://github.com/Gabrieli2806/AndroidUtilities-Android.git
cd AndroidUtilities-Android
.\gradlew.bat :app:assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

On Linux and macOS, use `./gradlew` instead of `.\gradlew.bat`.

The build downloads scrcpy's server and checks its SHA-256. The tests of the shared code run with `.\gradlew.bat :shared:test`.

## Licences

The components the app uses, and their licences, are listed in [THIRD-PARTY-NOTICES.md](../../THIRD-PARTY-NOTICES.md).
