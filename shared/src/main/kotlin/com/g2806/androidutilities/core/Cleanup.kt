package com.g2806.androidutilities.core

/** An app as the cleanup page needs it. [size] is null when Android has not measured the apps yet. */
data class InstalledApp(val packageName: String, val system: Boolean, val enabled: Boolean, val size: AppSize? = null)

data class AppSize(val app: Long, val data: Long, val cache: Long) {
    val total get() = app + data
}

object Cleanup {
    /** The packages, and what Android measured of them (once a day, by itself). The same as `AppStorage.cs` in the Windows app. */
    const val COMMAND = "echo '#user'; pm list packages -3 --user 0; echo '#system'; pm list packages -s --user 0; " +
        "echo '#disabled'; pm list packages -d --user 0; echo '#sizes'; dumpsys diskstats; " +
        "echo '#home'; cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME; " +
        "echo '#keyboard'; settings get secure default_input_method"

    data class Report(val apps: List<InstalledApp>, val home: String, val keyboard: String)

    fun parse(output: String): Report {
        val parts = mutableMapOf<String, MutableList<String>>()
        var current = mutableListOf<String>()
        for (raw in output.lineSequence()) {
            val line = raw.trim()
            if (line.startsWith("#")) current = parts.getOrPut(line.drop(1)) { mutableListOf() } else current += line
        }
        fun packages(part: String) = parts[part].orEmpty().filter { it.startsWith("package:") }.map { it.removePrefix("package:") }.filter(RemoteApps::isPackageName)
        val disabled = packages("disabled").toSet()
        val sizes = sizes(parts["sizes"].orEmpty())
        val apps = packages("user").map { it to false } + packages("system").map { it to true }
        return Report(
            apps.distinctBy { it.first }.map { (name, system) -> InstalledApp(name, system, name !in disabled, sizes[name]) },
            home = parts["home"].orEmpty().lastOrNull { '/' in it }?.substringBefore('/').orEmpty(),
            keyboard = parts["keyboard"].orEmpty().firstOrNull { '/' in it }?.substringBefore('/').orEmpty(),
        )
    }

    /** Four lists in the same order: names, app, data (with the cache in it) and cache. */
    private fun sizes(lines: List<String>): Map<String, AppSize> {
        fun list(key: String) = lines.firstOrNull { it.startsWith("$key: [") }?.substringAfter('[')?.removeSuffix("]")?.split(',').orEmpty()
        val names = list("Package Names").map { it.trim().trim('"') }
        val app = list("App Sizes").map { it.trim().toLongOrNull() ?: 0 }
        val data = list("App Data Sizes").map { it.trim().toLongOrNull() ?: 0 }
        val cache = list("Cache Sizes").map { it.trim().toLongOrNull() ?: 0 }
        if (names.size != app.size || names.size != data.size || names.size != cache.size) return emptyMap()
        return names.indices.associate { names[it] to AppSize(app[it], data[it], cache[it]) }
    }

    private val VITAL = setOf(
        "android", "com.android.systemui", "com.android.settings", "com.android.shell", "com.android.phone", "com.android.server.telecom",
        "com.android.providers.settings", "com.android.providers.contacts", "com.android.providers.telephony", "com.android.providers.media",
        "com.android.providers.media.module", "com.google.android.providers.media.module", "com.android.externalstorage",
        "com.android.packageinstaller", "com.google.android.packageinstaller", "com.samsung.android.packageinstaller",
        "com.android.permissioncontroller", "com.google.android.permissioncontroller", "com.android.networkstack", "com.google.android.networkstack",
        "com.android.wifi.resources", "com.android.bluetooth", "com.android.certinstaller", "com.android.keychain",
        "com.google.android.gms", "com.google.android.gsf", "com.google.android.webview", "com.android.webview",
        "com.samsung.android.incallui", "com.android.incallui", "com.google.android.dialer", "com.samsung.android.dialer", "com.android.emergency",
    )

    /** Without it the phone may not start, call or be usable: never offered to turn off, whatever the person thinks it is. */
    fun isVital(packageName: String, report: Report) = packageName in VITAL || packageName == report.home || packageName == report.keyboard

    fun disableCommand(packageName: String) = "pm disable-user --user 0 ${checked(packageName)}"
    fun enableCommand(packageName: String) = "pm enable --user 0 ${checked(packageName)}"
    fun stopCommand(packageName: String) = "am force-stop ${checked(packageName)}"

    /** `pm` answers "Package x new state: disabled-user". */
    fun stateChanged(output: String) = "new state:" in output

    private fun checked(packageName: String): String {
        require(RemoteApps.isPackageName(packageName))
        return packageName
    }
}
