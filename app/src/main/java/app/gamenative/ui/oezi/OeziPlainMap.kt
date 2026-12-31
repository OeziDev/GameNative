/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import app.gamenative.PrefManager
import com.winlator.container.Container
import com.winlator.xenvironment.ImageFs
import java.io.File

/**
 * Hearts of Iron IV keeps the look of its map in a text file. This turns the parts off that only decorate it and
 * remembers how they were, so one tap brings them back. Lines the game has not written itself are never added.
 */
internal object OeziPlainMap {
    const val GAME = "STEAM_394360"
    private const val KEPT = "oezi_plain_map"

    private val off = listOf(
        "draw_trees", "draw_postfx", "draw_bloom", "draw_citysprawl", "draw_shadows", "draw_weather_effects", "draw_weather",
        "draw_water_reflections", "draw_reflections", "draw_hires_terrain", "draw_ambient_objects", "high_gfx_shaders",
        "advanced_shaders", "shadows", "multi_sampling",
    )

    val active: Boolean get() = PrefManager.getString(KEPT, "").isNotEmpty()

    /** The files the game has written so far. */
    fun files(container: Container): List<File> {
        val folder = File(container.rootDir, ".wine/drive_c/users/${ImageFs.USER}/Documents/Paradox Interactive/Hearts of Iron IV")
        return listOf("settings.txt", "pdx_settings.txt").map { File(folder, it) }.filter { it.isFile }
    }

    /** Blocking. Returns how many settings changed. */
    fun set(container: Container, plain: Boolean): Int {
        var changed = 0
        if (plain) {
            val kept = ArrayList<String>()
            for (file in files(container)) {
                val (text, old) = plain(file.readText())
                if (old.isEmpty()) continue
                file.writeText(text)
                kept += old.map { "${file.name}|${it.first}|${it.second}" }
            }
            changed = kept.size
            if (kept.isNotEmpty()) PrefManager.setString(KEPT, kept.joinToString("\n"))
        } else {
            val kept = PrefManager.getString(KEPT, "").lines().map { it.split('|') }.filter { it.size == 3 }
            for (file in files(container)) {
                val mine = kept.filter { it[0] == file.name }.map { it[1] to it[2] }
                if (mine.isNotEmpty()) file.writeText(restored(file.readText(), mine))
                changed += mine.size
            }
            PrefManager.setString(KEPT, "")
        }
        return changed
    }

    /** `draw_trees=yes`, and the newer way `"draw_trees"={ version=0 enabled=yes }`. */
    private fun line(key: String) =
        Regex("(?m)(^\\s*\"?${Regex.escape(key)}\"?\\s*=\\s*(?:\\{[^{}]*?\\b(?:enabled|value)\\s*=\\s*)?)(yes|no|\\d+)\\b")

    /** The text with everything decorative off, and what was on before. */
    internal fun plain(text: String): Pair<String, List<Pair<String, String>>> {
        var now = text
        val old = ArrayList<Pair<String, String>>()
        for (key in off) {
            val match = line(key).find(now) ?: continue
            val value = match.groupValues[2]
            val none = if (value == "yes" || value == "no") "no" else "0"
            if (value == none) continue
            old += key to value
            now = now.replaceRange(match.groups[2]!!.range, none)
        }
        return now to old
    }

    internal fun restored(text: String, old: List<Pair<String, String>>): String = old.fold(text) { now, (key, value) ->
        line(key).find(now)?.let { now.replaceRange(it.groups[2]!!.range, value) } ?: now
    }
}
