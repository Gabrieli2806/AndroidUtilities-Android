package com.g2806.androidutilities.core

/** A file or folder of the other device. [modified] is in seconds since 1970; [size] is 0 for a folder. */
data class RemoteFile(val name: String, val isFolder: Boolean, val size: Long, val modified: Long) {
    val hidden get() = name.startsWith(".")
}

/** The shell commands that browse a device's files, and what they print. The same as `DeviceFiles.cs` in the Windows app. */
object DeviceFiles {
    /** Where browsing starts: the shared storage. */
    const val HOME = "/sdcard/"

    private const val CLOSED = "#closed"

    /** One "type|size|time|name" line for each entry, following links. */
    fun listCommand(folder: String) =
        "cd ${shellQuote(folder)} 2>/dev/null && [ -r . ] || { echo '$CLOSED'; exit 0; }; stat -L -c '%F|%s|%Y|%n' -- * .[!.]* 2>/dev/null; exit 0"

    /** The entries of [listCommand]'s output, folders first and then by name; null when the folder cannot be opened. */
    fun parse(output: String): List<RemoteFile>? {
        val lines = output.lines()
        if (lines.first().trim() == CLOSED) return null
        return lines.mapNotNull { raw ->
            val parts = raw.removeSuffix("\r").split('|', limit = 4)
            val name = parts.getOrNull(3).orEmpty()
            if (name.isEmpty() || name == "*" || name == ".[!.]*") return@mapNotNull null
            val size = parts[1].toLongOrNull() ?: return@mapNotNull null
            val time = parts[2].toLongOrNull() ?: return@mapNotNull null
            val folder = parts[0] == "directory"
            RemoteFile(name, folder, if (folder) 0 else size, time)
        }.sortedWith(compareByDescending<RemoteFile> { it.isFolder }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    /** Memory cards and USB drives, which Android names like "1A2B-3C4D". */
    const val CARDS_COMMAND = "ls /storage 2>/dev/null; exit 0"

    fun parseCards(output: String) = output.lines().map(String::trim).filter { Regex("[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}").matches(it) }.map { "/storage/$it/" }

    /** With exactly one slash at the end. */
    fun asFolder(path: String) = "/" + path.trim('/').let { if (it.isEmpty()) "" else "$it/" }

    fun parent(folder: String) = asFolder(asFolder(folder).trimEnd('/').substringBeforeLast('/', ""))

    /** A hidden name for a copy that is not whole yet. */
    fun partPath(folder: String, random: Int) = asFolder(folder) + ".%08x.part".format(random)

    /**
     * Checks that the copy [part] has [size] bytes, and gives it its [name] in [folder], or "name (2).ext" when that is
     * taken; prints the path. `mv -n` never replaces a file but does not say that it did not move, so that is looked at.
     */
    fun nameCommand(part: String, size: Long, folder: String, name: String): String {
        val dot = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
        return "p=${shellQuote(part)}; d=${shellQuote(asFolder(folder))}; s=${shellQuote(name.take(dot))}; e=${shellQuote(name.drop(dot))}; " +
            "[ \"$(stat -c %s \"\$p\")\" = $size ] || { echo 'The copy is not whole.'; exit 1; }; " +
            "n=1; t=\"\$d\$s\$e\"; while [ -e \"\$t\" ] || [ -L \"\$t\" ]; do n=$((n+1)); t=\"\$d\$s (\$n)\$e\"; done; " +
            "mv -n \"\$p\" \"\$t\" && [ ! -e \"\$p\" ] && printf %s \"\$t\""
    }

    /** A file name that the other device takes: no slashes or control characters, and not only dots. */
    fun safeName(name: String) = name.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().takeUnless { it.isEmpty() || it.all { c -> c == '.' } } ?: "_"
}
