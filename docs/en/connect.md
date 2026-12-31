[← Documentation](README.md)

# Connect a phone

A phone is paired once. After that, it appears by itself whenever Wireless debugging is on and both devices are on the same Wi-Fi.

## Turn on Developer options

On the phone you want to control:

1. Open **Settings > About phone** and tap **Build number** seven times. On some phones it is under **Software information**.
2. Go back to **Settings** and open **Developer options**.
3. Turn on **Wireless debugging**, or **USB debugging** if you are going to use a cable.

## Pair from Windows

<p align="center"><img src="../images/windows-pair.webp" width="760" alt="The Pair page on Windows, with a QR code and the fields for a pairing code"></p>

### With a QR code

1. In the app, open **Pair**.
2. On the phone, in **Wireless debugging**, tap **Pair device with QR code**.
3. Scan the code. The phone is paired and connected by itself.

### With a six-digit code

1. On the phone, in **Wireless debugging**, tap **Pair device with pairing code**.
2. Write in the app the address and the code that the phone shows, and press **Pair**.

### With a USB cable

1. Plug the phone in and allow the PC on its screen.
2. It appears in **Devices**. To leave the cable, choose **More > Switch to Wi-Fi**.

## Pair from another Android phone

<p align="center"><img src="../images/pair.jpg" width="300" alt="The pairing window on Android with its three steps and a QR code"></p>

1. In the app, tap **Pair a new phone**. It shows a QR code.
2. On the other phone, in **Wireless debugging**, tap **Pair device with QR code** and point its camera at it.

If you cannot scan, tap **Use a six-digit code** and type the one the other phone shows.

## If it does not connect

| What happens | What to do |
| --- | --- |
| The phone does not appear | Check that Wireless debugging is on: many phones turn it off when they restart or change network. Both devices must be on the same Wi-Fi. |
| It appears but does not answer | Unlock it, or turn Wireless debugging off and on. |
| The code is not accepted | It changes each time that window opens. Make a new one and try again. |
| Windows says adb is missing | Install the Platform-Tools, or choose `adb.exe` in **Settings**. |
| It still does not appear | Use **Connect by address** with the IP address and port that Wireless debugging shows. The phone must be paired already. |

## Stop trusting a device

Forgetting a phone in the app only takes it off the list. To withdraw the permission, open **Wireless debugging** on the controlled phone and remove the PC or the phone from its paired devices.

> [!WARNING]
> A paired device can see your screen, install apps and read your files. Pair only your own, and turn Wireless debugging off when you do not need it.
