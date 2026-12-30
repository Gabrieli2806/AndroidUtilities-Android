# Android Utilities (Android)

Lo común a todas las apps está en `..\CLAUDE.md`. Aquí solo lo propio de esta.

## Qué hace y en qué estado está

Ver y controlar otro teléfono Android desde este, por depuración inalámbrica y sin instalar nada en el otro. Pareja de
`..\AndroidUtilities-WinUI`, sin sincronización entre las dos: el dueño la descartó.

- espejo con toque, y con teclado, ratón y mando físicos como dispositivos reales (UHID);
- emparejar con QR o con código;
- enviar, traer, instalar y guardar apps; ver, traer y enviar archivos;
- utilidades del otro teléfono (ficha, limpieza, logcat, grabar) y, con Shizuku, de este.

En desarrollo, sin publicar. Instalada en el Fold 7 como debug.

## Comandos

```powershell
.\gradlew.bat :shared:test
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:assembleRelease     # con R8; tarda varios minutos
adb -s <teléfono> install -r app\build\outputs\apk\debug\app-debug.apk
powershell -File ..\AndroidUtilities-WinUI\tools\Check-Latest.ps1     # versiones atrasadas de las dos apps
```

No lanzar dos builds de Gradle del proyecto a la vez, y mirar que diga `BUILD SUCCESSFUL` antes de instalar: si el build
se corta, el APK que queda es el anterior.

## Lo que no cambia

- `applicationId` `com.g2806.androidutilities`. Lo eligió el dueño: aquí el prefijo es `com.g2806`, no el
  `com.gabrieli2806` de la regla común.
- Las claves de DataStore y el formato de `devices` (`data\SettingsRepository.kt`).
- El servidor de scrcpy es exactamente el de `ScrcpyServer.VERSION` (`:shared`): rechaza otra versión de cliente. Se
  cambian a la vez la constante, la versión y el SHA-256 de `fetchScrcpyServer` (`app\build.gradle.kts`), y la app de
  Windows.
- **Nada de `spake2-java`:** es GPL-3.0 y Kadb la trae, así que se excluye. En su lugar está `Spake2Context` de
  `:shared`, con el paquete y los nombres que Kadb busca. Al subir Kadb, comprobar que la exclusión sigue valiendo.
- Sin puertos propios: el puerto de adb del otro teléfono cambia cada vez y se busca por mDNS.

## Dónde tocar

- **`:shared`** (Kotlin JVM, con pruebas): el protocolo de scrcpy (`ControlMessages.kt`, `VideoStream.kt`, `Uhid.kt`) y
  los comandos del dispositivo con lo que responden (`DeviceFiles.kt`, `Cleanup.kt`, `Logcat.kt`, `Recording.kt`,
  `DeviceFacts.kt`, `Installs.kt`, `RemoteApps.kt`). Son los mismos comandos que en `AndroidUtilities.Core` de Windows:
  un arreglo en un lado se mira en el otro.
- **`link\`:** `Adb.kt` da una conexión por trabajo, y cancelar la cierra. `Discovery.kt` es el mDNS. `Shell.kt` es la
  interfaz que comparten el otro teléfono y este (`local\`, por Shizuku); las utilidades no saben cuál usan.
- **`apps\Transfers.kt`:** la cola de copias, con su servicio en primer plano. Lo que se envía lleva un nombre `.part`
  hasta que está entero, y si falla o se cancela se borra. Los archivos se envían por el protocolo sync, que confirma
  que se escribieron; un `cat` por el shell no lo hace.
- **`mirror\`:** `MirrorView.kt` y `PhysicalInput.kt`. Las teclas se toman en `onKeyPreIme`, antes de que el teclado en
  pantalla se las quede, y los dispositivos UHID se crean al conectar, no en la primera pulsación, que si no se pierde.
- **`ui\screens\MirrorScreen.kt`:** la barra va arriba, y a un lado en horizontal, por elección del dueño: abajo choca
  con los gestos de los dos teléfonos.
- **QR (`DevicesScreen.kt`, `QrPairing.kt`):** esta app enseña el código y el otro teléfono lo escanea. Se le reconoce en
  la red por el nombre de servicio que va dentro del código.
- **Textos:** `res\values` y `res\values-es`, con las mismas claves.

## Probar

Con dos emuladores sin ventana en la misma red Wi-Fi virtual: uno lleva la app y el otro es el controlado.

- El QR se prueba sin cámara. Con la depuración inalámbrica activada, se lee el código de una captura y el emulador
  controlado responde a él con `adb shell service call adb 9 s16 <servicio> s16 <contraseña>` (Android 15; el número
  puede cambiar en otra versión).
- Entre emuladores, los archivos van a unos 4 MB/s en los dos sentidos. No sirve para juzgar la velocidad real.

**Sin probar todavía:** el QR con la cámara de un teléfono real, la velocidad en una Wi-Fi real y una tarjeta de memoria.

**Fallo conocido:** al conectar por dirección con un teléfono real sin emparejar sale el error SSL en bruto, en vez de
«Todavía no está emparejado» (`link\Problem.kt`).
