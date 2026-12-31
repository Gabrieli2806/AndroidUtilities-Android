[← Documentación](README.md)

# Utilidades

Cómo está un dispositivo, qué ocupa su espacio y qué le está fallando.

<p align="center"><img src="../images/windows-apps.webp" width="760" alt="La pestaña Apps en Windows, con los botones para enviar, guardar como APK, desactivar y desinstalar"></p>

## Resumen

Batería con su temperatura, almacenamiento, memoria, modelo, versión de Android y parche de seguridad, procesador, pantalla y cuánto lleva encendido.

## Apps y limpieza

- **Lo que ocupa cada app**, con su caché aparte. Android lo mide una vez al día, así que un dispositivo nuevo puede no enseñar nada todavía.
- **Borrar todas las cachés** elimina los archivos temporales de todas las apps. No se pierde nada tuyo; algunas apps abren un poco más lentas la primera vez.
- **Desactivar** hace que una app desaparezca y deje de funcionar sin perder sus datos. Puedes volver a activarla desde el mismo sitio.
- **Desinstalar** borra la app y sus datos.

> [!CAUTION]
> Algunas apps venían con el teléfono y otras funciones dependen de ellas. Las que Android necesita para funcionar salen marcadas como necesarias y no se pueden desactivar. Si algo deja de ir después de desactivar una, vuelve a activarla.

## Registro en vivo

Lo que escriben el dispositivo y sus apps (logcat), según ocurre. Filtra por nivel, por texto o por una app, o mira solo los cierres.

En Windows, **Fallos** reúne las apps que fallaron desde que se encendió el dispositivo, con lo que dice cada fallo, y lo guarda en el PC.

## Grabar la pantalla

Un vídeo sin sonido. En Windows se guarda en `Vídeos\Android Utilities`; en Android, en **Movies** de tu teléfono.

## En tu propio teléfono

La versión de Android puede usar estas herramientas, menos la grabación, en el teléfono donde está instalada. Necesita [Shizuku](https://shizuku.rikka.app/), una app gratuita que da a otras los permisos de adb sin root.

1. Instala Shizuku e inícialo con la depuración inalámbrica.
2. En Android Utilities, abre **Este teléfono** y dale permiso.

Shizuku se para cada vez que se reinicia el teléfono, y hay que volver a iniciarlo.

## Comandos

En Windows, la página **Comandos** ejecuta cualquier comando de adb o de shell en el dispositivo elegido, con botones para los más habituales. Arriba y Abajo recuperan los anteriores.
