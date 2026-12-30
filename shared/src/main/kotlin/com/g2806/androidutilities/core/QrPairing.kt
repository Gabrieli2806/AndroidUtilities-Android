package com.g2806.androidutilities.core

import java.security.SecureRandom

/**
 * Pairing with a QR code, as Android Studio does it: this phone shows [text]; the other one scans it in "Pair device
 * with QR code" and announces a pairing service named [service] on the network, which takes [password].
 */
class QrPairing private constructor(val service: String, val password: String) {
    val text get() = "WIFI:T:ADB;S:$service;P:$password;;"

    companion object {
        // Without the ones that look alike, and none that the text would have to escape.
        private const val CHARS = "abcdefghijkmnpqrstuvwxyz23456789"
        private val random = SecureRandom()

        fun create(): QrPairing {
            fun some(n: Int) = String(CharArray(n) { CHARS[random.nextInt(CHARS.length)] })
            return QrPairing("androidutilities-" + some(6), some(10))
        }
    }
}
