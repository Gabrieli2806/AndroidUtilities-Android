[← Documentación](README.md)

# Conectar un teléfono

Un teléfono se empareja una sola vez. Después aparece solo, siempre que tenga activada la depuración inalámbrica y los dos estén en la misma Wi-Fi.

## Activar las opciones de desarrollador

En el teléfono que quieres controlar:

1. Abre **Ajustes > Acerca del teléfono** y toca siete veces **Número de compilación**. En algunos teléfonos está en **Información de software**.
2. Vuelve a **Ajustes** y abre **Opciones de desarrollador**.
3. Activa **Depuración inalámbrica**, o **Depuración USB** si vas a usar un cable.

## Emparejar desde Windows

<p align="center"><img src="../images/windows-pair.webp" width="760" alt="La página Emparejar en Windows, con un código QR y los campos para un código de vinculación"></p>

### Con un código QR

1. En la app, abre **Emparejar**.
2. En el teléfono, en **Depuración inalámbrica**, toca **Vincular dispositivo con código QR**.
3. Escanea el código. El teléfono se empareja y se conecta solo.

### Con un código de seis cifras

1. En el teléfono, en **Depuración inalámbrica**, toca **Vincular dispositivo con código de vinculación**.
2. Escribe en la app la dirección y el código que muestra el teléfono, y pulsa **Emparejar**.

### Con un cable USB

1. Conecta el teléfono y permite el PC en su pantalla.
2. Aparece en **Dispositivos**. Para dejar el cable, elige **Más > Pasar a Wi-Fi**.

## Emparejar desde otro teléfono Android

<p align="center"><img src="../images/pair.jpg" width="300" alt="La ventana para emparejar en Android, con sus tres pasos y un código QR"></p>

1. En la app, toca **Emparejar un teléfono nuevo**. Enseña un código QR.
2. En el otro teléfono, en **Depuración inalámbrica**, toca **Vincular dispositivo con código QR** y apunta con su cámara.

Si no puedes escanear, toca **Usar un código de seis cifras** y escribe el que muestra el otro teléfono.

## Si no se conecta

| Qué pasa | Qué hacer |
| --- | --- |
| El teléfono no aparece | Comprueba que la depuración inalámbrica está activada: muchos teléfonos la apagan al reiniciarse o al cambiar de red. Los dos tienen que estar en la misma Wi-Fi. |
| Aparece, pero no responde | Desbloquéalo, o apaga y enciende la depuración inalámbrica. |
| No acepta el código | Cambia cada vez que se abre esa ventana. Crea uno nuevo e inténtalo otra vez. |
| Windows dice que falta adb | Instala las Platform-Tools, o elige `adb.exe` en **Ajustes**. |
| Sigue sin aparecer | Usa **Conectar por dirección** con la IP y el puerto que muestra la depuración inalámbrica. El teléfono tiene que estar ya emparejado. |

## Dejar de confiar en un dispositivo

Olvidar un teléfono en la app solo lo quita de la lista. Para retirar el permiso, abre **Depuración inalámbrica** en el teléfono controlado y quita el PC o el teléfono de sus dispositivos vinculados.

> [!WARNING]
> Un dispositivo emparejado puede ver tu pantalla, instalar apps y leer tus archivos. Empareja solo los tuyos, y apaga la depuración inalámbrica cuando no la necesites.
