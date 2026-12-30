package com.g2806.androidutilities.core

/** What the device's page shows about it. Sizes in bytes; null when the device did not say. */
data class DeviceFacts(
    val model: String,
    val android: String,
    val sdk: Int?,
    val securityPatch: String,
    val chip: String,
    val abi: String,
    val screen: String,
    val density: Int?,
    val batteryPercent: Int?,
    val batteryCelsius: Float?,
    val charging: Boolean?,
    /** BatteryManager.BATTERY_HEALTH_…: 2 is good. */
    val batteryHealth: Int?,
    val memoryTotal: Long?,
    val memoryFree: Long?,
    val storageTotal: Long?,
    val storageFree: Long?,
    val uptimeSeconds: Long?,
) {
    companion object {
        /** Prints everything [parse] reads, each part under a "#name" line. The same as `DeviceFacts.cs` in the Windows app. */
        const val COMMAND = "echo '#battery'; dumpsys battery; echo '#memory'; head -3 /proc/meminfo; echo '#uptime'; cat /proc/uptime; " +
            "echo '#data'; df -k /data; echo '#props'; getprop ro.product.manufacturer; getprop ro.product.model; " +
            "getprop ro.build.version.release; getprop ro.build.version.sdk; getprop ro.build.version.security_patch; " +
            "getprop ro.soc.model; getprop ro.product.cpu.abi; echo '#screen'; wm size; wm density"

        fun parse(output: String): DeviceFacts {
            val parts = mutableMapOf<String, MutableList<String>>()
            var current = mutableListOf<String>()
            for (raw in output.lineSequence()) {
                val line = raw.trim()
                if (line.startsWith("#")) current = parts.getOrPut(line.drop(1)) { mutableListOf() } else current += line
            }
            fun part(name: String) = parts[name].orEmpty()
            fun value(name: String, key: String) = part(name).firstOrNull { it.startsWith("$key:") }?.substringAfter(':')?.trim()
            fun kilobytes(key: String) = value("memory", key)?.substringBefore(' ')?.toLongOrNull()?.times(1024)
            fun prop(i: Int) = part("props").getOrNull(i).orEmpty()
            // "Override" is what the person or a developer set; it is the one in use.
            fun screen(what: String) = part("screen").let { l -> l.firstOrNull { it.startsWith("Override $what") } ?: l.firstOrNull { it.startsWith("Physical $what") } }
                ?.substringAfter(':')?.trim()

            val percent = value("battery", "level")?.toIntOrNull()?.let { level -> level * 100 / (value("battery", "scale")?.toIntOrNull()?.takeIf { it > 0 } ?: 100) }
            // Filesystem, 1K-blocks, used, available, use%, mounted on.
            val data = part("data").lastOrNull { it.startsWith("/") }?.split(Regex("\\s+")).orEmpty()
            return DeviceFacts(
                model = listOf(prop(0).replaceFirstChar(Char::uppercase), prop(1)).filter(String::isNotEmpty).joinToString(" "),
                android = prop(2),
                sdk = prop(3).toIntOrNull(),
                securityPatch = prop(4),
                chip = prop(5),
                abi = prop(6),
                screen = screen("size").orEmpty(),
                density = screen("density")?.toIntOrNull(),
                batteryPercent = percent,
                batteryCelsius = value("battery", "temperature")?.toIntOrNull()?.div(10f),
                // 2 charging, 5 full.
                charging = value("battery", "status")?.toIntOrNull()?.let { it == 2 || it == 5 },
                batteryHealth = value("battery", "health")?.toIntOrNull(),
                memoryTotal = kilobytes("MemTotal"),
                memoryFree = kilobytes("MemAvailable"),
                storageTotal = data.getOrNull(1)?.toLongOrNull()?.times(1024),
                storageFree = data.getOrNull(3)?.toLongOrNull()?.times(1024),
                uptimeSeconds = part("uptime").firstOrNull()?.substringBefore('.')?.toLongOrNull(),
            )
        }
    }
}
