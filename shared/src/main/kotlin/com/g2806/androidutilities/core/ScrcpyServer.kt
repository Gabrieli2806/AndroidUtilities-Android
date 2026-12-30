package com.g2806.androidutilities.core

/** How a mirror asks the other device to encode. */
data class MirrorOptions(
    /** Longest side of the video in pixels; 0 keeps the device's own resolution. */
    val maxSize: Int = 1600,
    val bitRate: Int = 8_000_000,
    val maxFps: Int = 60,
    /** What is copied over there is copied here too. */
    val shareClipboard: Boolean = true,
)

/** The scrcpy server's command lines. */
object ScrcpyServer {
    /** The server refuses a client of any other version. The file itself: `fetchScrcpyServer` in app/build.gradle.kts. */
    const val VERSION = "5.2"

    private fun run(jar: String) = "CLASSPATH=$jar app_process / com.genymobile.scrcpy.Server $VERSION"

    fun remoteJar(scid: Int) = "/data/local/tmp/androidutilities-%08x.jar".format(scid)

    /** The abstract socket the server listens on: the video connects first, then the control. */
    fun socket(scid: Int) = "localabstract:scrcpy_%08x".format(scid)

    fun mirrorCommand(scid: Int, o: MirrorOptions) = buildList {
        add(run(remoteJar(scid)))
        add("scid=%08x".format(scid))
        add("log_level=info")
        add("audio=false")
        add("tunnel_forward=true")
        add("video_codec=h264")
        add("video_bit_rate=${o.bitRate}")
        if (o.maxSize > 0) add("max_size=${o.maxSize}")
        if (o.maxFps > 0) add("max_fps=${o.maxFps}")
        add("stay_awake=true")
        add("power_off_on_close=false")
        add("clipboard_autosync=${o.shareClipboard}")
    }.joinToString(" ")

    /** Prints the apps with an icon and their names; [RemoteApps.parse] reads it. */
    fun listAppsCommand(scid: Int) = "${run(remoteJar(scid))} list_apps=true"
}
