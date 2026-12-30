package com.g2806.androidutilities.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FilesTest {
    @Test fun `a folder is read, folders first`() {
        val list = DeviceFiles.parse("regular file|12|1700000000|b|c.txt\r\ndirectory|4096|1700000001|zeta\nregular empty file|0|1|A.txt\ndirectory|1|1|.hid\nnoise\n")!!
        assertEquals(listOf(".hid", "zeta", "A.txt", "b|c.txt"), list.map { it.name })
        assertEquals(12, list.last().size)
        assertEquals(0, list[1].size)
        assertTrue(list.first().hidden)
    }

    @Test fun `empty is not the same as closed`() {
        assertEquals(emptyList<RemoteFile>(), DeviceFiles.parse(""))
        assertNull(DeviceFiles.parse("#closed\n"))
    }

    @Test fun `paths`() {
        assertEquals("/sdcard/", DeviceFiles.asFolder("sdcard"))
        assertEquals("/", DeviceFiles.asFolder("//"))
        assertEquals("/sdcard/", DeviceFiles.parent("/sdcard/DCIM/"))
        assertEquals("/", DeviceFiles.parent("/sdcard/"))
        assertEquals("/", DeviceFiles.parent("/"))
        assertEquals(listOf("/storage/1A2B-3C4D/"), DeviceFiles.parseCards("1A2B-3C4D\nemulated\nself\n"))
    }

    @Test fun `names`() {
        assertEquals("a_b_.txt", DeviceFiles.safeName("a/b?.txt"))
        assertEquals("_", DeviceFiles.safeName(".."))
        val c = DeviceFiles.nameCommand("/sdcard/.x.part", 5, "/sdcard", "it's.tar.gz")
        assertTrue(c, "s='it'\\''s.tar'; e='.gz'" in c)
        assertTrue("s='.nomedia'; e=''" in DeviceFiles.nameCommand("p", 0, "/", ".nomedia"))
    }

    @Test fun `the QR text and the name the network brings back`() {
        val a = QrPairing.create()
        assertTrue(a.text, Regex("WIFI:T:ADB;S:androidutilities-[a-z2-9]{6};P:[a-z2-9]{10};;").matches(a.text))
        assertNotEquals(a.password, QrPairing.create().password)
        assertEquals(a.service, serialOfService(a.service))
    }
}
