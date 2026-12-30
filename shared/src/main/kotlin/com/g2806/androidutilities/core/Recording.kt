package com.g2806.androidutilities.core

/** Records a device's screen with its own `screenrecord`. */
object Recording {
    fun path(id: Int) = "/data/local/tmp/androidutilities-rec-%08x.mp4".format(id)

    /**
     * Prints "pid N" and records until it is interrupted, or for half an hour; Android 13 and older allow three
     * minutes. A foldable has two screens, and the lit one is recorded.
     */
    fun command(path: String) =
        "L=180; screenrecord --help 2>&1 | grep -q 'Set to 0' && L=1800; " +
            "D=\$(dumpsys display | grep -o 'DisplayDeviceInfo{[^}]*' | grep 'uniqueId=\"local:' | grep 'state ON' | grep -o 'local:[0-9]*' | head -1 | cut -d: -f2); " +
            "N=\$(dumpsys display | grep -c 'DisplayDeviceInfo{.*uniqueId=\"local:'); " +
            "if [ \"\$N\" -gt 1 ] && [ -n \"\$D\" ]; then screenrecord --display-id \$D --bit-rate 8000000 --time-limit \$L $path & " +
            "else screenrecord --bit-rate 8000000 --time-limit \$L $path & fi; echo \"pid \$!\"; wait \$!; echo \"ended \$?\""

    fun pid(line: String) = line.trim().takeIf { it.startsWith("pid ") }?.substring(4)?.toIntOrNull()

    /** Ends it so that the file is complete. */
    fun stopCommand(pid: Int) = "kill -INT $pid"
}
