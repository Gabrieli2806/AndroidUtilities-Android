[← Documentación](README.md)

# Compilar la versión de Android

Todavía no hay descargas, pero la versión de Android se puede compilar desde su código. El de la versión de Windows no es público.

## Qué necesitas

- JDK 17 o posterior.
- El SDK de Android, con la API 37.

## Pasos

```powershell
git clone https://github.com/Gabrieli2806/AndroidUtilities-Android.git
cd AndroidUtilities-Android
.\gradlew.bat :app:assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

En Linux y macOS, usa `./gradlew` en vez de `.\gradlew.bat`.

La compilación descarga el servidor de scrcpy y comprueba su SHA-256. Las pruebas del código compartido se ejecutan con `.\gradlew.bat :shared:test`.

## Licencias

Los componentes que usa la app, y sus licencias, están en [THIRD-PARTY-NOTICES.md](../../THIRD-PARTY-NOTICES.md).
