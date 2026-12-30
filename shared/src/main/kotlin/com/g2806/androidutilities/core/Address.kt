package com.g2806.androidutilities.core

/** An address the person typed or the network announced. */
data class Address(val host: String, val port: Int) {
    override fun toString() = if (host.contains(':')) "[$host]:$port" else "$host:$port"

    companion object {
        private val IPV4 = Regex("(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})")

        /** "192.168.1.27:42389", as Wireless debugging shows it; null when it is not that. */
        fun parse(text: String): Address? {
            val t = text.trim()
            val port = t.substringAfterLast(':', "").toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
            val host = t.substringBeforeLast(':').removeSurrounding("[", "]")
            val ip = IPV4.matchEntire(host)
            val ok = if (ip != null) ip.groupValues.drop(1).all { it.toInt() <= 255 } else host.count { it == ':' } >= 2 && host.all { it in "0123456789abcdefABCDEF:.%" || it.isLetterOrDigit() }
            return if (ok) Address(host, port) else null
        }
    }
}

/** The hardware serial in the name adb announces, "adb-SERIAL-xxxxxx" or "adb-SERIAL"; the name itself when it has another shape. */
fun serialOfService(name: String): String = Regex("adb-(.+?)(?:-[A-Za-z0-9]{6})?(?: \\(\\d+\\))?").matchEntire(name)?.groupValues?.get(1) ?: name
