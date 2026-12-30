package com.g2806.androidutilities.core

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream

/**
 * Input devices that the other phone takes for real ones (UHID): a keyboard, a mouse and a gamepad plugged into it, which
 * is what games look for. The report descriptors and layouts are scrcpy's own (app/src/hid). The same as Uhid.cs in the
 * Windows app.
 */
object Uhid {
    const val KEYBOARD = 1
    const val MOUSE = 2
    const val GAMEPAD = 3

    private fun bytes(vararg b: Int) = ByteArray(b.size) { b[it].toByte() }

    private val KEYBOARD_REPORT = bytes(
        0x05, 0x01, 0x09, 0x06, 0xA1, 0x01, 0x05, 0x07, 0x19, 0xE0, 0x29, 0xE7, 0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95, 0x08, 0x81, 0x02,
        0x75, 0x08, 0x95, 0x01, 0x81, 0x01, 0x05, 0x08, 0x19, 0x01, 0x29, 0x05, 0x75, 0x01, 0x95, 0x05, 0x91, 0x02, 0x75, 0x03, 0x95, 0x01, 0x91, 0x01,
        0x05, 0x07, 0x19, 0x00, 0x29, 0x65, 0x15, 0x00, 0x25, 0x65, 0x75, 0x08, 0x95, 0x06, 0x81, 0x00, 0xC0,
    )
    private val MOUSE_REPORT = bytes(
        0x05, 0x01, 0x09, 0x02, 0xA1, 0x01, 0x09, 0x01, 0xA1, 0x00, 0x05, 0x09, 0x19, 0x01, 0x29, 0x05, 0x15, 0x00, 0x25, 0x01, 0x95, 0x05, 0x75, 0x01, 0x81, 0x02,
        0x95, 0x01, 0x75, 0x03, 0x81, 0x01, 0x05, 0x01, 0x09, 0x30, 0x09, 0x31, 0x09, 0x38, 0x15, 0x81, 0x25, 0x7F, 0x75, 0x08, 0x95, 0x03, 0x81, 0x06,
        0x05, 0x0C, 0x0A, 0x38, 0x02, 0x15, 0x81, 0x25, 0x7F, 0x75, 0x08, 0x95, 0x01, 0x81, 0x06, 0xC0, 0xC0,
    )
    private val GAMEPAD_REPORT = bytes(
        0x05, 0x01, 0x09, 0x05, 0xA1, 0x01, 0xA1, 0x00, 0x05, 0x01, 0x09, 0x30, 0x09, 0x31, 0x09, 0x33, 0x09, 0x34, 0x15, 0x00, 0x27, 0xFF, 0xFF, 0x00, 0x00,
        0x75, 0x10, 0x95, 0x04, 0x81, 0x02, 0x05, 0x01, 0x09, 0x32, 0x09, 0x35, 0x15, 0x00, 0x26, 0xFF, 0x7F, 0x75, 0x10, 0x95, 0x02, 0x81, 0x02,
        0x05, 0x09, 0x19, 0x01, 0x29, 0x10, 0x15, 0x00, 0x25, 0x01, 0x95, 0x10, 0x75, 0x01, 0x81, 0x02,
        0x05, 0x01, 0x09, 0x39, 0x15, 0x01, 0x25, 0x08, 0x75, 0x04, 0x95, 0x01, 0x81, 0x42, 0xC0, 0xC0,
    )

    fun createKeyboard() = create(KEYBOARD, 0, 0, "", KEYBOARD_REPORT)
    fun createMouse() = create(MOUSE, 0, 0, "", MOUSE_REPORT)

    /** It says it is an Xbox 360 one, which every game knows. */
    fun createGamepad() = create(GAMEPAD, 0x045E, 0x028E, "Microsoft X-Box 360 Pad", GAMEPAD_REPORT)

    fun create(id: Int, vendor: Int, product: Int, name: String, report: ByteArray) = message(12) {
        val text = name.toByteArray()
        writeShort(id); writeShort(vendor); writeShort(product); writeByte(text.size); write(text); writeShort(report.size); write(report)
    }

    fun input(id: Int, report: ByteArray) = message(13) { writeShort(id); writeShort(report.size); write(report) }
    fun destroy(id: Int) = message(14) { writeShort(id) }

    private inline fun message(type: Int, body: DataOutputStream.() -> Unit): ByteArray {
        val out = ByteArrayOutputStream()
        DataOutputStream(out).apply { writeByte(type); body() }
        return out.toByteArray()
    }
}

/** The keys held on the keyboard plugged into the other phone. */
class HidKeyboard {
    private val keys = mutableListOf<Int>()
    private var modifiers = 0

    /** The message for a key that went down or up, by its HID code; null when nothing changed. */
    fun key(usage: Int, down: Boolean): ByteArray? {
        if (usage in 0xE0..0xE7) {
            val bit = 1 shl (usage - 0xE0)
            val next = if (down) modifiers or bit else modifiers and bit.inv()
            if (next == modifiers) return null
            modifiers = next
            return report()
        }
        if (usage !in 4..0x65) return null
        if (down) { if (usage in keys) return null; keys += usage } else if (!keys.remove(usage)) return null
        return report()
    }

    fun releaseAll(): ByteArray {
        keys.clear()
        modifiers = 0
        return report()
    }

    private fun report(): ByteArray {
        val r = ByteArray(8)
        r[0] = modifiers.toByte()
        // More than six at once: the keyboard says so, as a real one does, instead of forgetting one.
        if (keys.size > 6) r.fill(1, 2) else keys.forEachIndexed { i, k -> r[2 + i] = k.toByte() }
        return Uhid.input(Uhid.KEYBOARD, r)
    }

    companion object {
        // By Linux key code (KeyEvent.getScanCode), from 0 (none), 1 (Esc), 2 (1)… to 88 (F12).
        private val PLAIN = intArrayOf(
            0, 0x29, 0x1E, 0x1F, 0x20, 0x21, 0x22, 0x23, 0x24, 0x25, 0x26, 0x27, 0x2D, 0x2E, 0x2A, 0x2B,
            0x14, 0x1A, 0x08, 0x15, 0x17, 0x1C, 0x18, 0x0C, 0x12, 0x13, 0x2F, 0x30, 0x28, 0xE0, 0x04, 0x16,
            0x07, 0x09, 0x0A, 0x0B, 0x0D, 0x0E, 0x0F, 0x33, 0x34, 0x35, 0xE1, 0x31, 0x1D, 0x1B, 0x06, 0x19,
            0x05, 0x11, 0x10, 0x36, 0x37, 0x38, 0xE5, 0x55, 0xE2, 0x2C, 0x39, 0x3A, 0x3B, 0x3C, 0x3D, 0x3E,
            0x3F, 0x40, 0x41, 0x42, 0x43, 0x53, 0x47, 0x5F, 0x60, 0x61, 0x56, 0x5C, 0x5D, 0x5E, 0x57, 0x59,
            0x5A, 0x5B, 0x62, 0x63, 0, 0, 0x64, 0x44, 0x45,
        )
        private val OTHERS = mapOf(
            96 to 0x58, 97 to 0xE4, 98 to 0x54, 99 to 0x46, 100 to 0xE6, 102 to 0x4A, 103 to 0x52, 104 to 0x4B, 105 to 0x50, 106 to 0x4F,
            107 to 0x4D, 108 to 0x51, 109 to 0x4E, 110 to 0x49, 111 to 0x4C, 119 to 0x48, 125 to 0xE3, 126 to 0xE7, 127 to 0x65,
        )

        /** The HID code of a Linux key code, or 0. */
        fun usage(scanCode: Int) = PLAIN.getOrNull(scanCode) ?: OTHERS[scanCode] ?: 0
    }
}

/** The mouse plugged into the other phone. */
class HidMouse {
    private var buttons = 0

    /** Android's button state has the order of the report: left, right, middle, back, forward. */
    fun buttons(state: Int): ByteArray? {
        if (state and 0x1F == buttons) return null
        buttons = state and 0x1F
        return report(0, 0, 0, 0)
    }

    /** A long movement takes several reports of at most 127. */
    fun move(dx: Int, dy: Int): List<ByteArray> = buildList {
        var x = dx
        var y = dy
        while (x != 0 || y != 0) {
            val a = x.coerceIn(-127, 127)
            val b = y.coerceIn(-127, 127)
            x -= a
            y -= b
            add(report(a, b, 0, 0))
        }
    }

    fun wheel(vertical: Int, horizontal: Int) = report(0, 0, vertical.coerceIn(-127, 127), horizontal.coerceIn(-127, 127))

    private fun report(x: Int, y: Int, v: Int, h: Int) = Uhid.input(Uhid.MOUSE, byteArrayOf(buttons.toByte(), x.toByte(), y.toByte(), v.toByte(), h.toByte()))
}

/** A gamepad: sticks from -1 to 1 with down and right positive, triggers from 0 to 1. */
data class PadState(
    val buttons: Int = 0, val leftX: Float = 0f, val leftY: Float = 0f, val rightX: Float = 0f, val rightY: Float = 0f,
    val leftTrigger: Float = 0f, val rightTrigger: Float = 0f, val up: Boolean = false, val down: Boolean = false, val left: Boolean = false, val right: Boolean = false,
) {
    fun toMessage(): ByteArray {
        val r = ByteArray(15)
        fun word(at: Int, v: Int) { r[at] = v.toByte(); r[at + 1] = (v shr 8).toByte() }
        fun axis(v: Float) = (v.coerceIn(-1f, 1f) * 0x7FFF).toInt() + 0x8000
        word(0, axis(leftX)); word(2, axis(leftY)); word(4, axis(rightX)); word(6, axis(rightY))
        word(8, (leftTrigger.coerceIn(0f, 1f) * 0x7FFF).toInt()); word(10, (rightTrigger.coerceIn(0f, 1f) * 0x7FFF).toInt())
        word(12, buttons)
        r[14] = when {
            up -> if (left) 8 else if (right) 2 else 1
            down -> if (left) 6 else if (right) 4 else 5
            left -> 7
            right -> 3
            else -> 0
        }
        return Uhid.input(Uhid.GAMEPAD, r)
    }

    companion object {
        const val A = 0x0001
        const val B = 0x0002
        const val X = 0x0008
        const val Y = 0x0010
        const val L1 = 0x0040
        const val R1 = 0x0080
        const val SELECT = 0x0400
        const val START = 0x0800
        const val MODE = 0x1000
        const val L3 = 0x2000
        const val R3 = 0x4000
    }
}
