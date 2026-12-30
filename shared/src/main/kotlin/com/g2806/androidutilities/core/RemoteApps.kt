package com.g2806.androidutilities.core

/** An app of the other device. */
data class RemoteApp(val name: String, val packageName: String, val system: Boolean)

/** One APK file of an app: the base, or a split. */
data class ApkPart(val path: String, val size: Long) {
    val fileName get() = path.substringAfterLast('/')
}

object RemoteApps {
    private val PACKAGE = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+")

    /** Only names like these go into a shell command. */
    fun isPackageName(s: String) = PACKAGE.matches(s) || s == "android"

    /**
     * The apps in what [ScrcpyServer.listAppsCommand] prints: " - Name   package" lines ("*" for a system app). A name
     * too long for its column has the package on the next line.
     */
    fun parse(output: String): List<RemoteApp> {
        val apps = mutableListOf<RemoteApp>()
        var pending: Pair<String, Boolean>? = null
        for (raw in output.lineSequence()) {
            val line = raw.trimEnd()
            val body = line.trim()
            val head = pending
            if (head != null) {
                pending = null
                if (isPackageName(body)) {
                    apps += RemoteApp(head.first, body, head.second)
                    continue
                }
            }
            if (!line.startsWith(" - ") && !line.startsWith(" * ")) continue
            val system = line[1] == '*'
            val text = line.substring(3).trim()
            val last = text.substringAfterLast(' ')
            val name = text.dropLast(last.length).trim()
            if (name.isNotEmpty() && isPackageName(last)) apps += RemoteApp(name, last, system) else pending = text to system
        }
        return apps.distinctBy { it.packageName }
    }

    /** Prints "size path" for each APK file of [packageName]; nothing when it is not installed. */
    fun partsCommand(packageName: String): String {
        require(isPackageName(packageName))
        return "pm path $packageName | sed 's/^package://' | while read -r f; do stat -c '%s %n' \"\$f\"; done"
    }

    fun parseParts(output: String): List<ApkPart> = output.lineSequence().mapNotNull { raw ->
        val line = raw.trim()
        val size = line.substringBefore(' ').toLongOrNull() ?: return@mapNotNull null
        val path = line.substringAfter(' ', "")
        if (path.startsWith("/") && path.endsWith(".apk")) ApkPart(path, size) else null
    }.toList()
}

/** Quotes [s] as one word for the device's shell. */
fun shellQuote(s: String) = "'" + s.replace("'", "'\\''") + "'"

/** What a command answered, in one or two lines: of an exception, its message without the stack. */
fun briefAnswer(output: String): String {
    val lines = output.lineSequence().map(String::trim).filter { it.isNotEmpty() && !it.startsWith("at ") && !it.startsWith("Exception occurred while") }.toList()
    val thrown = lines.firstOrNull { "Exception: " in it }?.substringAfter("Exception: ")
    return (thrown ?: lines.take(2).joinToString("\n")).take(300)
}
