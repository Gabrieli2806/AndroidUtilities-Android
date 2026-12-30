package com.g2806.androidutilities.core

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTest {
    private fun bytes(vararg b: Int) = ByteArray(b.size) { b[it].toByte() }

    // The byte layouts of scrcpy's test_control_msg_serialize.c, as in the Windows app's tests.
    @Test fun controlMessages() {
        assertArrayEquals(bytes(0, 1, 0, 0, 0, 0x42, 0, 0, 0, 5, 0, 0, 0, 0x41), ControlMessages.keycode(Keys.ACTION_UP, Keys.ENTER, 5, 0x41))
        assertArrayEquals(bytes(1, 0, 0, 0, 0x0d) + "hello, world!".toByteArray(), ControlMessages.text("hello, world!"))
        assertArrayEquals(
            bytes(2, 0, 0x12, 0x34, 0x56, 0x78, 0x87, 0x65, 0x43, 0x21, 0, 0, 0, 0x64, 0, 0, 0, 0xc8, 0x04, 0x38, 0x07, 0x80, 0xff, 0xff, 0, 0, 0, 1, 0, 0, 0, 1),
            ControlMessages.touch(Keys.ACTION_DOWN, 0x1234567887654321, 100, 200, 1080, 1920, 1f, 1, 1),
        )
        assertArrayEquals(
            bytes(9, 1, 2, 3, 4, 5, 6, 7, 8, 1, 0, 0, 0, 0x0d) + "hello, world!".toByteArray(),
            ControlMessages.setClipboard(0x0102030405060708, "hello, world!", true),
        )
        assertArrayEquals(bytes(10, 1), ControlMessages.displayPower(true))
        assertArrayEquals(bytes(5), ControlMessages.expandNotifications())
        assertArrayEquals(bytes(17), ControlMessages.resetVideo())
        assertArrayEquals(bytes(16, 3) + "a.b".toByteArray(), ControlMessages.startApp("a.b"))
        assertEquals(305, ControlMessages.text("a".repeat(400)).size)
        assertEquals("a character is not cut in half", 5 + 299, ControlMessages.text("a".repeat(299) + "ñ").size)
    }

    @Test fun videoStream() {
        val out = ByteArrayOutputStream()
        DataOutputStream(out).apply {
            write("SM-S938U".toByteArray().copyOf(64)); writeInt(VideoStream.CODEC_H264)
            writeInt(1 shl 31); writeInt(736); writeInt(1600)
            writeLong(1L shl 62); writeInt(2); write(bytes(7, 8))
            writeLong((1L shl 61) or 1234); writeInt(3); write(bytes(1, 2, 3))
            writeLong(5678); writeInt(1); write(bytes(9))
        }
        val s = VideoStream(ByteArrayInputStream(out.toByteArray()))
        assertEquals("SM-S938U", s.readDeviceName())
        s.readCodec()
        assertEquals(VideoEvent.Size(736, 1600), s.read())
        assertArrayEquals(bytes(7, 8), (s.read() as VideoEvent.Config).data)
        (s.read() as VideoEvent.Frame).let { assertTrue(it.key); assertEquals(1234L, it.ptsMicros); assertEquals(3, it.data.size) }
        (s.read() as VideoEvent.Frame).let { assertFalse(it.key); assertEquals(5678L, it.ptsMicros) }
    }

    // As scrcpy 5.0.1 printed it on a Galaxy S25 Ultra, plus a name longer than its column.
    @Test fun appList() {
        val apps = RemoteApps.parse(
            "[server] INFO: List of apps:\r\n" +
                " * Cámara                         com.sec.android.app.camera\r\n" +
                " - ZIPS Cleaners                  com.starchup.zipsmain\r\n" +
                " - An app with a name longer than the column\r\n" +
                "                                  com.example.long_name\r\n",
        )
        assertEquals(
            listOf(
                RemoteApp("Cámara", "com.sec.android.app.camera", true),
                RemoteApp("ZIPS Cleaners", "com.starchup.zipsmain", false),
                RemoteApp("An app with a name longer than the column", "com.example.long_name", false),
            ),
            apps,
        )
    }

    @Test fun packageNamesAreSafeForTheShell() {
        assertTrue(RemoteApps.isPackageName("com.g2806.gdeck"))
        listOf("", "a b.c", "com.x;reboot", "\$(id).x", "com.x'").forEach { assertFalse(it, RemoteApps.isPackageName(it)) }
        assertEquals("'it'\\''s'", shellQuote("it's"))
    }

    @Test fun apkParts() {
        val parts = RemoteApps.parseParts("1048576 /data/app/~~qCK==/com.x-1==/base.apk\n77 /data/app/~~qCK==/com.x-1==/split_config.xxhdpi.apk\nstat: nope\n")
        assertEquals(listOf("base.apk" to 1048576L, "split_config.xxhdpi.apk" to 77L), parts.map { it.fileName to it.size })
    }

    @Test fun installs() {
        assertEquals(1234, Installs.sessionId("Success: created install session [1234]\n"))
        assertNull(Installs.sessionId("Failure [1]"))
        assertTrue(Installs.succeeded("Success\n"))
        val downgrade = "Failure [INSTALL_FAILED_VERSION_DOWNGRADE: Downgrade detected: Update version code 1 is older than current 2]"
        assertEquals(InstallProblem.DOWNGRADE, Installs.problem(downgrade))
        assertEquals("INSTALL_FAILED_VERSION_DOWNGRADE", Installs.code(downgrade))
        assertEquals(InstallProblem.SIGNATURE, Installs.problem("Failure [INSTALL_FAILED_UPDATE_INCOMPATIBLE: Existing package x signatures do not match]"))
        assertEquals(InstallProblem.INVALID_APK, Installs.problem("Failure [INSTALL_PARSE_FAILED_NOT_APK: x]"))
        assertEquals(InstallProblem.OTHER, Installs.problem("Exception occurred"))
    }

    @Test fun addresses() {
        assertEquals(Address("192.168.1.27", 42389), Address.parse(" 192.168.1.27:42389 "))
        assertEquals(Address("fe80::1%wlan0", 5555), Address.parse("[fe80::1%wlan0]:5555"))
        listOf("", "192.168.1.27", "192.168.1.300:1", "192.168.1.27:0", "192.168.1.27:70000", "hello:22").forEach { assertNull(it, Address.parse(it)) }
        assertEquals("R5CX00TEST0", serialOfService("adb-R5CX00TEST0-aBcDeF"))
        assertEquals("R5CX00TEST0", serialOfService("adb-R5CX00TEST0-aBcDeF (2)"))
        assertEquals("EMULATOR37X2X13X0", serialOfService("adb-EMULATOR37X2X13X0"))
        assertEquals("other", serialOfService("other"))
    }

    @Test fun typing() {
        assertTrue(TypedText.canType("Mañana, ¡no!".replace("¡", "")))
        assertFalse(TypedText.canType("😀"))
        assertArrayEquals(ControlMessages.text("mañana"), TypedText.messages("man\u0303ana").single())
        assertArrayEquals(ControlMessages.setClipboard(0, "hola 😀", true), TypedText.messages("hola 😀").single())
        assertEquals(3, TypedText.messages("a\nb").size)
    }

    @Test fun composingSendsOnlyTheDifference() {
        val c = Composer()
        assertEquals(Composer.Edit(0, "h"), c.compose("h"))
        assertEquals(Composer.Edit(0, "ola"), c.compose("hola"))
        assertEquals("the keyboard corrects the word", Composer.Edit(1, "o "), c.commit("holo "))
        assertEquals(Composer.Edit(0, "x"), c.commit("x"))
        c.compose("ab"); c.finish()
        assertEquals(Composer.Edit(0, "ab"), c.commit("ab"))
        c.compose("😀")
        assertEquals("an emoji is one character to delete", Composer.Edit(1, "😁"), c.commit("😁"))
    }
}
