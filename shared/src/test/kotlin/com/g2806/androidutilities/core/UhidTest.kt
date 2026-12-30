package com.g2806.androidutilities.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The layouts of scrcpy's test_control_msg_serialize.c and app/src/hid; the same cases as the Windows app's tests. */
class UhidTest {
    private fun b(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    @Test fun messages() {
        assertArrayEquals(
            b(12, 0, 42, 0x12, 0x34, 0x56, 0x78, 3, 65, 66, 67, 0, 11, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11),
            Uhid.create(42, 0x1234, 0x5678, "ABC", b(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11)),
        )
        assertArrayEquals(b(13, 0, 42, 0, 5, 1, 2, 3, 4, 5), Uhid.input(42, b(1, 2, 3, 4, 5)))
        assertArrayEquals(b(14, 0, 42), Uhid.destroy(42))
        assertArrayEquals(b(3, 0, 0, 1, 4, 0, 0, 4, 2, 4, 0x38, 7, 0x80, 0x7F, 0xFF, 0x80, 0, 0, 0, 0, 1), ControlMessages.scroll(260, 1026, 1080, 1920, 16f, -16f, 1))
        assertArrayEquals(b(8, 1), ControlMessages.getClipboard(copy = true))
    }

    @Test fun keyboard() {
        val k = HidKeyboard()
        assertArrayEquals(b(13, 0, 1, 0, 8, 2, 0, 0, 0, 0, 0, 0, 0), k.key(HidKeyboard.usage(42), true))
        assertArrayEquals(b(13, 0, 1, 0, 8, 2, 0, 0x1A, 0, 0, 0, 0, 0), k.key(HidKeyboard.usage(17), true))
        assertNull(k.key(0x1A, true))
        assertArrayEquals(b(13, 0, 1, 0, 8, 0, 0, 0, 0, 0, 0, 0, 0), k.releaseAll())
        assertEquals(listOf(0x29, 0x2C, 0x45, 0x64, 0x52, 0xE4, 0), listOf(1, 57, 88, 86, 103, 97, 500).map(HidKeyboard::usage))
    }

    @Test fun mouseAndGamepad() {
        val m = HidMouse()
        assertArrayEquals(b(13, 0, 2, 0, 5, 2, 0, 0, 0, 0), m.buttons(2))
        assertNull(m.buttons(2))
        assertEquals(2, m.move(200, -5).size)
        assertArrayEquals(b(13, 0, 2, 0, 5, 2, 127, 0xFB, 0, 0), m.move(200, -5)[0])
        assertArrayEquals(b(13, 0, 2, 0, 5, 2, 0, 0, 0xFF, 0), m.wheel(-1, 0))
        assertArrayEquals(b(13, 0, 3, 0, 15, 0, 0x80, 0, 0x80, 0, 0x80, 0, 0x80, 0, 0, 0, 0, 0, 0, 0), PadState().toMessage())
        assertArrayEquals(
            b(13, 0, 3, 0, 15, 1, 0, 0, 0x80, 0, 0x80, 0, 0x80, 0xFF, 0x7F, 0, 0, 1, 8, 2),
            PadState(PadState.A or PadState.START, leftX = -1f, leftTrigger = 1f, up = true, right = true).toMessage(),
        )
    }
}
