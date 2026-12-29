/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.app.Application
import android.graphics.RectF
import app.gamenative.service.SteamService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.RandomAccessFile
import kotlin.io.path.createTempDirectory

/** Every Steam game opens its own exe, not the launcher in front of it. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class OeziDirectStartTest {
    private val game = createTempDirectory("oezi-direct").toFile()

    @After fun tearDown() { game.deleteRecursively() }

    private fun exe(path: String, bytes: Long = 20_000_000) = File(game, path).let { file ->
        file.parentFile?.mkdirs()
        RandomAccessFile(file, "rw").use { it.setLength(bytes) }
    }

    private fun text(path: String, content: String) = File(game, path).apply { parentFile?.mkdirs() }.writeText(content)

    private fun onDisk(vararg targets: String, name: String = "game") = SteamService.exeOnDisk(game, targets.toSet(), name).orEmpty()

    @Test fun `hearts of iron opens without the paradox launcher`() {
        exe("hoi4.exe")
        exe("dowser.exe", 3_000_000)
        text("launcher-settings.json", """{"gameId":"hoi4","exePath":"hoi4.exe","exeArgs":["-gdpr-compliant"]}""")
        assertEquals("hoi4.exe", OeziDirectStart.directExe(game, "dowser.exe") { error("not needed") })
        assertEquals("hoi4.exe", OeziDirectStart.directExe(game, "") { error("not needed") })
        assertNull("a chosen exe stays", OeziDirectStart.directExe(game, "hoi4.exe") { error("not needed") })
    }

    @Test fun `a game beside its launcher folder is found`() {
        exe("binaries/ck3.exe")
        exe("launcher/dowser.exe", 3_000_000)
        text("launcher/launcher-settings.json", "\uFEFF" + """{"exePath":"../binaries/ck3.exe"}""")
        assertEquals("binaries/ck3.exe", OeziDirectStart.directExe(game, "launcher/dowser.exe") { error("not needed") })
    }

    @Test fun `broken or foreign paradox settings are no trap`() {
        exe("stellaris.exe")
        text("launcher-settings.json", "{ this is not json")
        assertEquals("stellaris.exe", OeziDirectStart.paradoxExe(game))
        text("launcher-settings.json", """{"exePath":"../../outside.exe"}""")
        assertEquals("stellaris.exe", OeziDirectStart.paradoxExe(game))
        File(game, "stellaris.exe").delete()
        assertNull(OeziDirectStart.paradoxExe(game))
    }

    @Test fun `other launchers are passed over too`() {
        exe("LaunchPad/LaunchPad.exe", 4_000_000)
        exe("Base/Binaries/Win64Steam/CivilizationVI.exe")
        assertEquals(
            "Base/Binaries/Win64Steam/CivilizationVI.exe",
            OeziDirectStart.directExe(game, "LaunchPad\\LaunchPad.exe") { onDisk("launchpad\\launchpad.exe", name = "sid meier's civilization vi") },
        )
        exe("SkyrimSELauncher.exe", 4_000_000)
        exe("SkyrimSE.exe", 38_000_000)
        assertEquals("SkyrimSE.exe", OeziDirectStart.directExe(game, "SkyrimSELauncher.exe") { onDisk("skyrimselauncher.exe", name = "skyrim special edition") })
    }

    @Test fun `a game that has nothing but its launcher keeps it`() {
        exe("GameLauncher.exe")
        assertNull(OeziDirectStart.directExe(game, "GameLauncher.exe") { onDisk("gamelauncher.exe") })
        assertNull(OeziDirectStart.directExe(game, "GameLauncher.exe") { "" })
        assertTrue(OeziDirectStart.isLauncher("bin\\REDprelauncher.exe"))
        assertFalse(OeziDirectStart.isLauncher("Launcher/bin/bg3.exe"))
    }

    @Test fun `the menu button makes room for the mouse switch`() {
        val switch = RectF(1031f, 11f, 1309f, 103f)
        assertEquals(1031f - 28f - 124f, clearOf(switch, 1108f, 19f, 124f, 28f), 0.5f)
        assertEquals("far enough away", 300f, clearOf(switch, 300f, 19f, 124f, 28f), 0f)
        assertEquals("below it", 1108f, clearOf(switch, 1108f, 400f, 124f, 28f), 0f)
        assertEquals("no switch", 1108f, clearOf(null, 1108f, 19f, 124f, 28f), 0f)
        assertEquals("no room on the left", 338f, clearOf(RectF(60f, 0f, 310f, 90f), 100f, 5f, 124f, 28f), 0.5f)
    }
}
