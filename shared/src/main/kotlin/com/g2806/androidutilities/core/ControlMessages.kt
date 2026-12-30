package com.g2806.androidutilities.core

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream

/** The Android constants the control messages carry (KeyEvent, MotionEvent). Only the ones the app sends. */
object Keys {
    const val ACTION_DOWN = 0
    const val ACTION_UP = 1
    const val ACTION_MOVE = 2

    const val HOME = 3
    const val BACK = 4
    const val VOLUME_UP = 24
    const val VOLUME_DOWN = 25
    const val POWER = 26
    const val ENTER = 66
    const val DEL = 67
    const val APP_SWITCH = 187
}

/**
 * The client-to-device messages of the scrcpy 5.2 control socket, big-endian. The same layouts as
 * `ControlMessages.cs` in AndroidUtilities-WinUI, checked against scrcpy's own `test_control_msg_serialize.c`.
 */
object ControlMessages {
    private const val INJECT_KEYCODE = 0
    private const val INJECT_TEXT = 1
    private const val INJECT_TOUCH = 2
    private const val INJECT_SCROLL = 3
    private const val EXPAND_NOTIFICATION_PANEL = 5
    private const val COLLAPSE_PANELS = 7
    private const val GET_CLIPBOARD = 8
    private const val SET_CLIPBOARD = 9
    private const val SET_DISPLAY_POWER = 10
    private const val ROTATE_DEVICE = 11
    private const val START_APP = 16
    private const val RESET_VIDEO = 17

    /** scrcpy's limit for one injected text. */
    const val INJECT_TEXT_MAX_BYTES = 300

    /** scrcpy's limit for a clipboard text (256 KiB minus the header). */
    const val CLIPBOARD_MAX_BYTES = (1 shl 18) - 14

    fun keycode(action: Int, keycode: Int, repeat: Int = 0, metaState: Int = 0) = message(INJECT_KEYCODE) {
        writeByte(action); writeInt(keycode); writeInt(repeat); writeInt(metaState)
    }

    /** A key pressed and released. */
    fun press(keycode: Int) = keycode(Keys.ACTION_DOWN, keycode) + keycode(Keys.ACTION_UP, keycode)

    /** Text the server types key by key; see [TypedText] for what it can type. Cut at [INJECT_TEXT_MAX_BYTES]. */
    fun text(text: String) = message(INJECT_TEXT) {
        val b = utf8(text, INJECT_TEXT_MAX_BYTES)
        writeInt(b.size); write(b)
    }

    /** One finger. [width] and [height] must be the current video size, or the device ignores the event. */
    fun touch(action: Int, pointerId: Long, x: Int, y: Int, width: Int, height: Int, pressure: Float, actionButton: Int = 0, buttons: Int = 0) =
        message(INJECT_TOUCH) {
            writeByte(action); writeLong(pointerId)
            writeInt(x); writeInt(y); writeShort(width); writeShort(height)
            writeShort((pressure.coerceIn(0f, 1f) * 65536f).toInt().coerceAtMost(0xFFFF))
            writeInt(actionButton); writeInt(buttons)
        }

    /** A mouse wheel, in notches from -16 to 16, up and right positive. */
    fun scroll(x: Int, y: Int, width: Int, height: Int, horizontal: Float, vertical: Float, buttons: Int = 0) = message(INJECT_SCROLL) {
        fun fixed(f: Float) = (f.coerceIn(-16f, 16f) / 16f * 32768f).toInt().coerceIn(-32768, 32767)
        writeInt(x); writeInt(y); writeShort(width); writeShort(height)
        writeShort(fixed(horizontal)); writeShort(fixed(vertical)); writeInt(buttons)
    }

    /** Asks for the device's clipboard, first copying what is selected there when [copy]. [DeviceMessages] reads the answer. */
    fun getClipboard(copy: Boolean) = message(GET_CLIPBOARD) { writeByte(if (copy) 1 else 0) }

    /** Sets the device clipboard, and pastes it when [paste]. */
    fun setClipboard(sequence: Long, text: String, paste: Boolean) = message(SET_CLIPBOARD) {
        val b = utf8(text, CLIPBOARD_MAX_BYTES)
        writeLong(sequence); writeBoolean(paste); writeInt(b.size); write(b)
    }

    /** Turns the device's own screen off (the video goes on) or on. */
    fun displayPower(on: Boolean) = message(SET_DISPLAY_POWER) { writeBoolean(on) }

    fun expandNotifications() = message(EXPAND_NOTIFICATION_PANEL) {}
    fun collapsePanels() = message(COLLAPSE_PANELS) {}
    fun rotate() = message(ROTATE_DEVICE) {}

    /** Asks for a new key frame, for a decoder that has just been made. */
    fun resetVideo() = message(RESET_VIDEO) {}

    fun startApp(packageName: String) = message(START_APP) {
        val b = utf8(packageName, 255)
        writeByte(b.size); write(b)
    }

    /** UTF-8 cut to at most [max] bytes without splitting a character. */
    internal fun utf8(text: String, max: Int): ByteArray {
        val b = text.toByteArray(Charsets.UTF_8)
        if (b.size <= max) return b
        var n = max
        while (n > 0 && b[n].toInt() and 0xC0 == 0x80) n--
        return b.copyOf(n)
    }

    private inline fun message(type: Int, body: DataOutputStream.() -> Unit): ByteArray {
        val bytes = ByteArrayOutputStream(32)
        DataOutputStream(bytes).apply { writeByte(type); body() }
        return bytes.toByteArray()
    }
}
