/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import app.gamenative.PrefManager
import app.gamenative.R
import app.gamenative.ui.util.SnackbarManager
import app.gamenative.utils.LocaleHelper
import com.winlator.box86_64.Box86_64Preset
import com.winlator.fexcore.FEXCorePreset

/**
 * Choices kept as text. Writing them runs in the background, so one read right after it was made would still be
 * the old one; this remembers it, and screens that show it follow.
 */
internal object OeziSaved {
    private val latest = mutableStateMapOf<String, String>()

    fun get(key: String): String = latest[key] ?: PrefManager.getString(key, "")

    fun set(key: String, value: String) {
        latest[key] = value
        PrefManager.setString(key, value)
    }
}

/**
 * How boldly the processor part is translated, for each game. "Fast" leaves out the checks that keep threads in
 * step. Many games never notice, some crash, so a game that ends with an error goes back to "safe" by itself.
 */
internal object OeziSpeed {
    /** A share of one core, in percent, from which on a thread keeps its core busy. */
    const val FULL = 85

    private val careful = setOf(FEXCorePreset.STABILITY, FEXCorePreset.COMPATIBILITY, FEXCorePreset.INTERMEDIATE)
    private val carefulBox = setOf(Box86_64Preset.STABILITY, Box86_64Preset.COMPATIBILITY, Box86_64Preset.INTERMEDIATE)

    private fun key(game: String) = "oezi_speed_$game"

    fun isFast(game: String): Boolean = OeziSaved.get(key(game)) == "fast"

    /** Whether the game went back to safe because it ended with an error. */
    fun fellBack(game: String): Boolean = OeziSaved.get(key(game)) == "fell"

    fun choose(game: String, fast: Boolean) = OeziSaved.set(key(game), if (fast) "fast" else "")

    /** The setting to start with. One the player made in the game's own settings stays as it is. */
    fun fex(own: String): String = if (own in careful && isFast(OeziGameService.appId)) FEXCorePreset.PERFORMANCE else own

    fun box(own: String): String = if (own in carefulBox && isFast(OeziGameService.appId)) Box86_64Preset.PERFORMANCE else own

    /** [status] is what the game's program ended with; 137 means Android ended it, which says nothing about the speed. */
    fun gameEnded(context: Context, game: String, status: Int) {
        if (status == 0 || status == 137 || !isFast(game)) return
        OeziSaved.set(key(game), "fell")
        OeziSessionLog.note(context, "speed: back to safe after status $status")
        SnackbarManager.show(LocaleHelper.applyLanguage(context, PrefManager.appLanguage).getString(R.string.oezi_speed_fell))
    }

    enum class Limit { FRAME_LIMIT, PROCESSOR, GRAPHICS }

    /**
     * What keeps the game from more frames, or null when that is not clear. [limit] is the frame limit or 0,
     * [thread] and [graphics] how busy the busiest thread and the graphics chip are, in percent, -1 when unknown.
     */
    fun limit(fps: Int, limit: Int, thread: Int, graphics: Int): Limit? = when {
        fps <= 0 -> null
        limit > 0 && fps >= limit - 2 -> Limit.FRAME_LIMIT.takeIf { thread in 0..60 && graphics <= 70 }
        graphics >= 90 -> Limit.GRAPHICS
        thread >= FULL -> Limit.PROCESSOR
        else -> null
    }
}
