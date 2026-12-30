package com.g2806.androidutilities.core

enum class LogLevel(val letter: Char) { VERBOSE('V'), DEBUG('D'), INFO('I'), WARN('W'), ERROR('E'), FATAL('F') }

data class LogLine(val id: Long, val time: String, val uid: Int?, val pid: Int, val level: LogLevel, val tag: String, val message: String) {
    override fun toString() = "$time $pid ${level.letter} $tag: $message"
}

/** What of the log is shown. */
data class LogFilter(val level: LogLevel = LogLevel.VERBOSE, val uid: Int? = null, val crashes: Boolean = false, val text: String = "") {
    fun matches(l: LogLine) = l.level >= level && (uid == null || l.uid == uid) && (!crashes || l.tag in CRASH_TAGS) &&
        (text.isEmpty() || l.message.contains(text, true) || l.tag.contains(text, true))

    private companion object {
        // Java and Kotlin, native code, and apps that stopped answering.
        val CRASH_TAGS = setOf("AndroidRuntime", "DEBUG", "ANRManager", "ActivityManager:ANR")
    }
}

object Logcat {
    /** The last [recent] lines and then every new one. With the uid, so an app is followed across its restarts. */
    fun command(recent: Int = 500) = "logcat -v threadtime -v uid -T $recent"
    const val CLEAR = "logcat -c"

    // 12-27 17:41:00.009 10136  1366  1713 I AiAiEcho: Ranked targets
    private val LINE = Regex("""^\d\d-\d\d (\d\d:\d\d:\d\d\.\d{3})\s+(\S+)\s+(\d+)\s+\d+ ([VDIWEF]) (.*?)\s*: ?(.*)$""")

    fun parse(line: String, id: Long): LogLine? {
        val g = LINE.matchEntire(line.trimEnd())?.groupValues ?: return null
        return LogLine(id, g[1], uid(g[2]), g[3].toInt(), LogLevel.entries.first { it.letter == g[4][0] }, g[5], g[6])
    }

    /** A number, or a short name such as "u0_a9" (10009). */
    private fun uid(s: String) = s.toIntOrNull() ?: Regex("u(\\d+)_a(\\d+)").matchEntire(s)?.destructured?.let { (user, app) -> user.toInt() * 100_000 + 10_000 + app.toInt() }

    fun uidCommand(packageName: String): String {
        require(RemoteApps.isPackageName(packageName))
        return "pm list packages -U --user 0 $packageName"
    }

    /** The uid in "package:com.x uid:10123"; `pm` also lists the packages whose name only contains the one asked. */
    fun parseUid(output: String, packageName: String) = output.lineSequence().map(String::trim)
        .firstOrNull { it.startsWith("package:$packageName ") }?.substringAfter("uid:", "")?.substringBefore(',')?.trim()?.toIntOrNull()
}
