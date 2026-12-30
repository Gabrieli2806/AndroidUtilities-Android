# Third-party notices

Android Utilities for Android uses the following software. Each keeps its own licence.

| Component | Use | Licence |
| --- | --- | --- |
| [scrcpy](https://github.com/Genymobile/scrcpy) server 5.2, by Genymobile and Romain Vimont | Runs on the other phone to send its screen and receive input. Downloaded by the build and shipped unchanged. | Apache License 2.0 |
| [Kadb](https://github.com/flyfishxu/Kadb) 2.2.0 and kadb-mdns 2.1.4, by Flyfish Studio | The adb connection, pairing and finding phones on the network. Without its `spake2-java` dependency (GPL-3.0), which is not included: `:shared` has its own implementation. | Apache License 2.0 |
| [Conscrypt](https://github.com/google/conscrypt) 2.10.0 | TLS 1.3 for pairing | Apache License 2.0 |
| [Bouncy Castle](https://www.bouncycastle.org/) 1.86 (through Kadb) | Certificates for the adb connection | Bouncy Castle Licence (MIT style) |
| [HiddenApiBypass](https://github.com/LSPosed/AndroidHiddenApiBypass) 6.1 (through Kadb) | Access to the platform's TLS key export | Apache License 2.0 |
| [Okio](https://github.com/square/okio) 3.18.2 (through Kadb) | Streams | Apache License 2.0 |
| [ZXing](https://github.com/zxing/zxing) core 3.6.0 | Draws the pairing QR code | Apache License 2.0 |
| [Shizuku API](https://github.com/RikkaApps/Shizuku-API) 13.1.5, by RikkaW | The utilities on this phone | MIT |
| AndroidX, Jetpack Compose, Kotlin, kotlinx.coroutines, JSpecify, Guava ListenableFuture | App and interface | Apache License 2.0 |

Texts: `licenses/Apache-2.0.txt` and `licenses/Shizuku-API-MIT.txt`. Bouncy Castle's is at
<https://www.bouncycastle.org/licence.html>.
