/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.content.Context
import app.gamenative.R
import app.gamenative.service.SteamService
import app.gamenative.service.ea.EaLaunchSupport
import app.gamenative.service.rockstar.RockstarLaunchSupport
import app.gamenative.service.ubisoft.UbisoftLaunchSupport
import app.gamenative.ui.util.SnackbarManager
import com.winlator.container.Container
import org.json.JSONObject
import timber.log.Timber
import java.io.File

/**
 * Starts a game's own exe instead of the publisher's launcher in front of it. On a phone the launchers
 * only get in the way: Paradox's, for one, runs its installer again at every start.
 */
object OeziDirectStart {
    private const val DONE = "oeziDirectStart"
    private const val PARADOX_SETTINGS = "launcher-settings.json"
    private val LAUNCHER_NAME = Regex("""dowser|launch(er|pad)|bootstrapper""", RegexOption.IGNORE_CASE)

    /** For Paradox games whose settings file cannot be read. */
    private val PARADOX_GAMES = listOf(
        "hoi4.exe", "eu4.exe", "stellaris.exe", "Cities.exe", "binaries/ck3.exe", "binaries/victoria3.exe",
        "binaries/imperator.exe", "binaries/eu5.exe",
    )

    /**
     * Points [container] at the game itself when it would open a launcher. Done once per game, so a
     * launcher that the player picks by hand afterwards stays. [save] is false for a one-off launch.
     */
    fun prepare(context: Context, appId: Int, container: Container, save: Boolean) {
        if (container.getExtra(DONE).isNotEmpty()) return
        val root = File(SteamService.getAppDirPath(appId))
        // These check the account in their own launcher and have support of their own.
        if (!root.isDirectory || EaLaunchSupport.isEaTitle(appId, root) ||
            RockstarLaunchSupport.isRockstarTitle(root) || UbisoftLaunchSupport.isUbisoftTitle(root)
        ) {
            return
        }
        val before = container.executablePath
        val direct = directExe(root, before) { SteamService.getInstalledExe(appId) } ?: return
        Timber.i("Direct start of app $appId: $direct instead of ${before.ifEmpty { "a detected exe" }}")
        container.executablePath = direct
        if (before.isNotEmpty()) container.setNeedsUnpacking(true)
        if (save) {
            container.putExtra(DONE, "1")
            container.saveData()
        }
        SnackbarManager.show(context.getString(R.string.oezi_direct_start, direct.substringAfterLast('/')))
    }

    internal fun isLauncher(path: String): Boolean =
        LAUNCHER_NAME.containsMatchIn(path.replace('\\', '/').substringAfterLast('/'))

    /** The exe to use instead of [chosen] (empty: nothing chosen yet), or null to leave things as they are. */
    internal fun directExe(root: File, chosen: String, detect: () -> String): String? {
        if (chosen.isNotEmpty() && !isLauncher(chosen)) return null
        paradoxExe(root)?.let { return it }
        // Without a choice the normal detection runs anyway, and it passes over launchers as well.
        if (chosen.isEmpty()) return null
        return detect().replace('\\', '/').trim('/')
            .takeIf { it.isNotEmpty() && !isLauncher(it) && File(root, it).isFile }
    }

    /** The game named in the Paradox launcher's own settings, relative to [root]. */
    internal fun paradoxExe(root: File): String? {
        val settings = listOf(File(root, PARADOX_SETTINGS), File(root, "launcher/$PARADOX_SETTINGS"))
            .firstOrNull { it.isFile } ?: return null
        val named = runCatching { JSONObject(settings.readText().trimStart('\uFEFF')).optString("exePath") }
            .onFailure { Timber.w(it, "Unreadable $settings") }
            .getOrNull().orEmpty().replace('\\', '/').trimStart('/')
        val base = root.canonicalFile
        val candidates = listOfNotNull(named.takeIf { it.isNotEmpty() }?.let { File(settings.parentFile, it) }) +
            PARADOX_GAMES.map { File(root, it) }
        return candidates.map { it.canonicalFile }
            .firstOrNull { it.isFile && it.startsWith(base) && it.extension.equals("exe", ignoreCase = true) && !isLauncher(it.name) }
            ?.relativeTo(base)?.path?.replace(File.separatorChar, '/')
    }
}
