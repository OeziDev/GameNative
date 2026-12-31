/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.gamenative.PrefManager
import app.gamenative.powercontrol.PowerProfile
import app.gamenative.powercontrol.profiles.CpuGovernor
import com.winlator.fexcore.FEXCorePreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class OeziSpeedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    /** A Windows program of 64 bit with nothing in it but one import and the list the notes are in. */
    private fun program(listSize: Int, notes: Long): File {
        val b = ByteBuffer.allocate(0x800).order(ByteOrder.LITTLE_ENDIAN)
        b.putShort(0, 0x5A4D).putInt(60, 0x80)
        b.putInt(0x80, 0x4550).putShort(0x86, 1).putShort(0x94, 240)
        val optional = 0x98
        b.putShort(optional, 0x20B)
        b.putInt(optional + 112 + 8, 0x1000).putInt(optional + 112 + 80, 0x1100)
        val section = optional + 240
        b.putInt(section + 12, 0x1000).putInt(section + 16, 0x400).putInt(section + 20, 0x400)
        b.putInt(0x400 + 12, 0x1080)
        "D3D11.dll".forEachIndexed { i, c -> b.put(0x480 + i, c.code.toByte()) }
        b.putInt(0x500, listSize).putLong(0x500 + 0x100, notes)
        return File.createTempFile("game", ".exe").apply { writeBytes(b.array()) }
    }

    @Test fun `a program tells its bits, its graphics and whether it has notes`() {
        assertEquals(OeziGameFacts(64, "DirectX 11", true), OeziGameScan.read(program(0x140, 0x140001000)))
        assertEquals(OeziGameFacts(64, "DirectX 11", false), OeziGameScan.read(program(0x140, 0)))
        assertEquals("an older list ends before the field", OeziGameFacts(64, "DirectX 11", false), OeziGameScan.read(program(0x94, 1)))
        assertNull(OeziGameScan.read(File.createTempFile("text", ".exe").apply { writeText("not a program at all, only some words in a file") }))
    }

    @Test fun `fast counts for its own game only and ends with an error`() {
        PrefManager.init(context)
        OeziGameService.appId = "STEAM_7"
        OeziSpeed.choose("STEAM_7", true)
        assertEquals(FEXCorePreset.PERFORMANCE, OeziSpeed.fex(FEXCorePreset.INTERMEDIATE))
        assertEquals("the player's own choice stays", FEXCorePreset.DENUVO, OeziSpeed.fex(FEXCorePreset.DENUVO))
        OeziSpeed.gameEnded(context, "STEAM_7", 0)
        OeziSpeed.gameEnded(context, "STEAM_7", 137)
        assertTrue("closed, or ended by Android", OeziSpeed.isFast("STEAM_7"))
        OeziSpeed.gameEnded(context, "STEAM_7", 5)
        assertFalse(OeziSpeed.isFast("STEAM_7"))
        assertTrue(OeziSpeed.fellBack("STEAM_7"))
        assertEquals(FEXCorePreset.INTERMEDIATE, OeziSpeed.fex(FEXCorePreset.INTERMEDIATE))
        OeziGameService.appId = ""
    }

    /** The numbers of the first long session: 45 at a limit of 45, the busiest thread at 16 %. */
    @Test fun `what holds a game is told apart`() {
        assertEquals(OeziSpeed.Limit.FRAME_LIMIT, OeziSpeed.limit(45, 45, 16, 7))
        assertNull("at the limit but with little room", OeziSpeed.limit(45, 45, 80, 7))
        assertNull("nothing known", OeziSpeed.limit(45, 45, -1, -1))
        assertEquals(OeziSpeed.Limit.PROCESSOR, OeziSpeed.limit(24, 60, 97, 30))
        assertEquals(OeziSpeed.Limit.GRAPHICS, OeziSpeed.limit(24, 60, 97, 96))
        assertNull("a loading screen", OeziSpeed.limit(20, 60, 40, 5))
    }

    @Test fun `a thread goes to the fast cores after two busy looks and leaves when calm`() {
        fun look(tid: Int, load: Int) = OeziThreadGuide.Look(1, tid, "game", load, 0)
        assertEquals(0, OeziThreadGuide.choose(0, look(5, 95), null))
        assertEquals(5, OeziThreadGuide.choose(0, look(5, 95), look(5, 90)))
        assertEquals("a short rest", 5, OeziThreadGuide.choose(5, look(5, 50), look(5, 90)))
        assertEquals(0, OeziThreadGuide.choose(5, look(5, 20), look(5, 50)))
        assertEquals(6, OeziThreadGuide.choose(5, look(6, 95), look(6, 90)))
        assertEquals(0, OeziThreadGuide.choose(5, null, look(5, 90)))
    }

    @Test fun `fast cores are the few that stand out`() {
        assertEquals("Snapdragon 8 Elite", 0b11000000, OeziThreadGuide.fastest(List(6) { 3_532_800L } + List(2) { 4_473_600L }))
        assertEquals("all alike", 0, OeziThreadGuide.fastest(List(8) { 2_000_000L }))
        assertEquals("one unknown", 0, OeziThreadGuide.fastest(List(7) { 2_000_000L } + 0L))
    }

    @Test fun `a plain map changes only what is there and comes back`() {
        val old = "graphics=\n{\n\tsize=\n\t{\n\t\tx=1280\n\t}\n\tshadows=yes\n\tmulti_sampling=4\n\tdraw_trees=yes\n\tdraw_shadows=no\n\tdraw_buildings=yes\n}\n"
        val (text, before) = OeziPlainMap.plain(old)
        assertEquals(listOf("draw_trees" to "yes", "shadows" to "yes", "multi_sampling" to "4"), before)
        assertTrue("draw_trees=no" in text && "\tshadows=no" in text && "multi_sampling=0" in text)
        assertTrue("draw_buildings=yes" in text && "x=1280" in text)
        assertEquals(old, OeziPlainMap.restored(text, before))
        val new = "\"Graphics\"={\n\t\"draw_trees\"={\n\t\tversion=0\n\t\tenabled=yes\n\t}\n\t\"display_mode\"={\n\t\tversion=0\n\t\tvalue=\"fullScreen\"\n\t}\n}\n"
        val (newText, newBefore) = OeziPlainMap.plain(new)
        assertEquals(new.replace("enabled=yes", "enabled=no"), newText)
        assertEquals(new, OeziPlainMap.restored(newText, newBefore))
    }

    @Test fun `the old brake goes once`() {
        val folder = File(context.cacheDir, "brake").apply { deleteRecursively() }
        val steps = listOf(0L, 1L, 2L, 3L, 4L)
        val saved = PowerProfile(name = "Custom", governor = CpuGovernor.SCHEDUTIL, minCpuFreq = 0, maxCpuFreq = 3, minGpuPowerLevel = 0, maxGpuPowerLevel = 3)
        assertEquals(4L, liftProcessor(saved, folder, steps).maxCpuFreq)
        assertEquals("set again by the player", 3L, liftProcessor(saved, folder, steps).maxCpuFreq)
    }
}
