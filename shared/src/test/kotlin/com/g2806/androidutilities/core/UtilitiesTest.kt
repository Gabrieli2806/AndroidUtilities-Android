package com.g2806.androidutilities.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UtilitiesTest {
    // As a Galaxy S25 Ultra answered.
    @Test fun facts() {
        val f = DeviceFacts.parse(
            """
            #battery
            Current Battery Service state:
              status: 2
              health: 2
              level: 87
              scale: 100
              temperature: 321
            #memory
            MemTotal:       11379716 kB
            MemFree:         1745588 kB
            MemAvailable:    5206416 kB
            #uptime
            2110.86 15034.36
            #data
            Filesystem        1K-blocks      Used Available Use% Mounted on
            /dev/block/dm-81  231067648 161561196  69375380  70% /data/user/0
            #props
            samsung
            SM-S938U
            17
            37
            2026-12-05
            SM8750
            arm64-v8a
            #screen
            Physical size: 1440x3120
            Override size: 1080x2340
            Physical density: 600
            """.trimIndent(),
        )
        assertEquals("Samsung SM-S938U", f.model)
        assertEquals("17", f.android)
        assertEquals("1080x2340", f.screen)
        assertEquals(600, f.density)
        assertEquals(87, f.batteryPercent)
        assertEquals(32.1f, f.batteryCelsius!!, 0.01f)
        assertEquals(true, f.charging)
        assertEquals(5206416L * 1024, f.memoryFree)
        assertEquals(69375380L * 1024, f.storageFree)
        assertEquals(2110L, f.uptimeSeconds)
        val empty = DeviceFacts.parse("")
        assertNull(empty.batteryPercent)
        assertNull(empty.storageTotal)
    }

    private val report = Cleanup.parse(
        """
        #user
        package:com.whatsapp
        package:com.x.off
        #system
        package:com.android.systemui
        package:com.sec.android.app.launcher
        package:com.samsung.android.game.gos
        #disabled
        package:com.x.off
        #sizes
        App Size: 5
        Package Names: ["com.whatsapp","com.x.off"]
        App Sizes: [100,10]
        App Data Sizes: [900,20]
        Cache Sizes: [50,5]
        #home
        priority=0 preferredOrder=0 match=0x108000
        com.sec.android.app.launcher/.activities.LauncherActivity
        #keyboard
        com.samsung.android.honeyboard/.service.HoneyBoardService
        """.trimIndent(),
    )

    @Test fun cleanup() {
        assertEquals(5, report.apps.size)
        val w = report.apps.first { it.packageName == "com.whatsapp" }
        assertEquals(1000L, w.size!!.total)
        assertFalse(w.system)
        assertFalse(report.apps.first { it.packageName == "com.x.off" }.enabled)
        assertNull(report.apps.first { it.system }.size)
        assertTrue(Cleanup.stateChanged("Package a.b new state: disabled-user"))
    }

    @Test fun whatThePhoneNeedsIsNeverTurnedOff() {
        listOf("com.android.systemui", "com.sec.android.app.launcher", "com.samsung.android.honeyboard").forEach { assertTrue(it, Cleanup.isVital(it, report)) }
        assertFalse(Cleanup.isVital("com.samsung.android.game.gos", report))
        assertTrue(runCatching { Cleanup.disableCommand("a.b; reboot") }.isFailure)
    }

    @Test fun answersAreShort() {
        assertEquals("Shell cannot change component state for null to 1", briefAnswer("\nException occurred while executing 'enable':\njava.lang.SecurityException: Shell cannot change component state for null to 1\n\tat com.android.x(Y.java:1)\n"))
        assertEquals("Failure [DELETE_FAILED_INTERNAL_ERROR]", briefAnswer("Failure [DELETE_FAILED_INTERNAL_ERROR]\n"))
    }

    @Test fun log() {
        val l = Logcat.parse("12-27 17:41:00.066 10181   847   999 D EGL_emulation: app_time_stats: avg=59991.82ms", 1)!!
        assertEquals(LogLine(1, "17:41:00.066", 10181, 847, LogLevel.DEBUG, "EGL_emulation", "app_time_stats: avg=59991.82ms"), l)
        assertEquals(10009, Logcat.parse("12-27 17:41:00.066 u0_a9   847   999 E Tag    : x", 2)!!.uid)
        assertNull(Logcat.parse("--------- beginning of main", 3))
        assertTrue(LogFilter(uid = 10181, text = "STATS").matches(l))
        assertFalse(LogFilter(level = LogLevel.WARN).matches(l))
        assertFalse(LogFilter(crashes = true).matches(l))
        assertEquals(10136, Logcat.parseUid("package:com.x.y uid:10007\npackage:com.x uid:10136\n", "com.x"))
        assertEquals(4321, Recording.pid("pid 4321\r"))
    }
}
