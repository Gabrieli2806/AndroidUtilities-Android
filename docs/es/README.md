# Android Utilities

Idiomas: [English](../en/README.md) · **Español**

Mira y controla un teléfono o una tableta Android desde tu PC con Windows, o desde otro teléfono Android. Funciona por Wi-Fi, sin root y sin instalar nada en el teléfono que controlas.

<p align="center"><img src="../images/windows-utilities.webp" width="760" alt="Android Utilities en Windows: batería, almacenamiento, memoria y datos del sistema de un dispositivo"></p>

> [!NOTE]
> Las dos versiones están en desarrollo y todavía no hay nada que descargar. El código de la versión de Android está en GitHub y [se puede compilar](compilar.md).

## Dos versiones

Hacen lo mismo desde sitios distintos, y cada una funciona por su cuenta.

| | En Windows | En Android |
| --- | --- | --- |
| Se conecta por | Wi-Fi o USB | Wi-Fi |
| Pantalla | En su propia ventana; varios dispositivos a la vez | Dentro de la app, uno cada vez |
| Apps en su propia ventana | Sí | No |
| Teclado, ratón y mando | Como dispositivos reales, en el modo juego | Como dispositivos reales |
| Archivos | Archivos y carpetas | Archivos sueltos |
| Utilidades | Del dispositivo conectado | Del otro teléfono, y del tuyo con Shizuku |
| Comandos y agentes de IA | Sí | No |

## Qué puedes hacer

- [Emparejar un teléfono una sola vez](conectar.md), con un código QR o uno de seis cifras.
- [Ver su pantalla y controlarla](controlar.md), también en juegos.
- [Mover apps y archivos](apps-y-archivos.md) de un dispositivo a otro.
- [Cuidarlo](utilidades.md): batería, almacenamiento, cachés, registro en vivo y grabación de pantalla.
- [Dejar que un agente de IA pruebe tu app](agentes-de-ia.md) en un dispositivo real, desde Windows.

## Requisitos

**En Windows**

- Windows 10 versión 2004 o posterior, de 64 bits.
- adb, de las [Platform-Tools](https://developer.android.com/tools/releases/platform-tools) de Google.

**En Android**

- Tu teléfono: Android 8 o posterior.

**El dispositivo que controlas**

- Android 11 o posterior para conectarse por Wi-Fi. Con cable USB también sirven versiones anteriores.
- Las opciones de desarrollador activadas.
- Android 10 o posterior para abrir una app en su propia ventana.

## Limitaciones conocidas

- Las grabaciones no llevan sonido.
- La versión de Android no copia carpetas enteras ni enseña los archivos ocultos.
- Sin probar todavía con aparatos reales: el modo juego con un ratón o un mando físicos en Windows, y escanear el código QR de la versión de Android con la cámara de un teléfono. Las dos cosas funcionan en pruebas con emuladores.

## Ayuda

Dudas y problemas: [Discord](https://discord.gg/s5w2HEGvdX).

La pantalla llega del servidor de [scrcpy](https://github.com/Genymobile/scrcpy), de Genymobile y Romain Vimont (Licencia Apache 2.0).
