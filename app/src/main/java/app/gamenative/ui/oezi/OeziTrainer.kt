/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.DirectionsBoat
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import app.gamenative.R
import com.winlator.xserver.XKeycode
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

/** The panel with ready-made console commands: whether it is open, and what is known about the game's console. */
internal object OeziTrainer {
    var open by mutableStateOf(false)
        private set

    /**
     * The game does not tell whether its console is open, so this follows the keys that go to it. The
     * player can put it right in the panel.
     */
    var consoleOpen by mutableStateOf(false)

    /** Commands that stay on until they are sent again, as far as this panel sent them. */
    val on = mutableStateMapOf<String, Boolean>()

    fun toggle() {
        open = !open
        if (open) OeziKeyboard.close()
    }

    /** True when it was open, so a back press ends here. */
    fun close(): Boolean {
        val was = open
        open = false
        return was
    }

    fun onKey(key: XKeycode) {
        when (key) {
            OeziConsole.KEY -> consoleOpen = !consoleOpen
            XKeycode.KEY_ESC -> consoleOpen = false
            else -> Unit
        }
    }

    /** A new game starts with everything off. */
    fun reset() {
        open = false
        consoleOpen = false
        on.clear()
    }
}

/** Opens the game's console, types what it is given, and closes it again. */
internal class OeziConsole(private val sink: OeziKeySink) {
    private val waiting = ArrayDeque<String>()
    private var busy = false

    /** A command that comes while another is being typed goes next, with the console still open. */
    suspend fun run(command: String) {
        waiting += command
        if (busy) return
        busy = true
        try {
            // A Shift or Ctrl left down on the small keyboard would turn the letters into shortcuts
            HELD.forEach(sink::release)
            val wasOpen = OeziTrainer.consoleOpen
            if (!wasOpen) {
                tap(KEY)
                delay(OPENING_MS)
            }
            while (waiting.isNotEmpty()) {
                waiting.removeFirst().codePoints().toArray().forEach {
                    sink.type(it)
                    delay(LETTER_MS)
                }
                delay(ENTER_AFTER_MS)
                tap(XKeycode.KEY_ENTER)
                delay(ANSWER_MS)
            }
            if (!wasOpen) tap(KEY)
        } finally {
            waiting.clear()
            busy = false
        }
    }

    private suspend fun tap(key: XKeycode) {
        sink.press(key)
        delay(PRESS_MS)
        sink.release(key)
    }

    companion object {
        val KEY = XKeycode.KEY_GRAVE
        private val HELD = listOf(XKeycode.KEY_SHIFT_L, XKeycode.KEY_CTRL_L, XKeycode.KEY_ALT_L)

        // Long enough for a game that runs at 15 frames a second
        private const val PRESS_MS = 70L
        private const val OPENING_MS = 350L
        private const val LETTER_MS = 10L
        private const val ENTER_AFTER_MS = 90L
        private const val ANSWER_MS = 160L
    }
}

/** One button of the panel. */
internal data class OeziCheat(
    val titleRes: Int,
    val icon: ImageVector,
    val command: String,
    /** What one press gives, or null for a command that switches something on and off. */
    val gives: String? = null,
    /** Works for the computer's countries too. */
    val everyone: Boolean = false,
    /** Cannot be taken back, so it wants a second tap. */
    val careful: Boolean = false,
)

internal data class OeziCheatPage(val titleRes: Int, val cheats: List<OeziCheat>)

/** A command the player added. */
internal data class OeziOwnCommand(val name: String, val command: String) {
    companion object {
        fun read(saved: String): List<OeziOwnCommand> = runCatching {
            val all = JSONArray(saved)
            (0 until all.length()).map { all.getJSONObject(it) }.map { OeziOwnCommand(it.getString("name"), it.getString("command")) }
        }.getOrDefault(emptyList())

        fun write(commands: List<OeziOwnCommand>): String =
            JSONArray(commands.map { JSONObject().put("name", it.name).put("command", it.command) }).toString()
    }
}

/** The ready-made commands for [game], an id of the library. Other games start with the player's own page. */
internal fun oeziCheatPages(game: String): List<OeziCheatPage> = if (game == HEARTS_OF_IRON_4) HeartsOfIron4 else emptyList()

internal const val HEARTS_OF_IRON_4 = "STEAM_394360"

// Names and effects as the game's wiki lists them (hoi4.paradoxwikis.com/Console_commands)
private val HeartsOfIron4 = listOf(
    OeziCheatPage(
        R.string.oezi_cheats_supply,
        listOf(
            OeziCheat(R.string.oezi_cheat_political, Icons.Rounded.AccountBalance, "pp 1000", gives = "+1000"),
            OeziCheat(R.string.oezi_cheat_manpower, Icons.Rounded.Groups, "manpower 1000000", gives = "+1 M"),
            OeziCheat(R.string.oezi_cheat_equipment, Icons.Rounded.Inventory2, "add_latest_equipment 1000", gives = "+1000"),
            OeziCheat(R.string.oezi_cheat_stability, Icons.Rounded.Balance, "st 100", gives = "100 %"),
            OeziCheat(R.string.oezi_cheat_war_support, Icons.Rounded.Campaign, "ws 100", gives = "100 %"),
            OeziCheat(R.string.oezi_cheat_command_power, Icons.Rounded.MilitaryTech, "cp 100", gives = "+100"),
            OeziCheat(R.string.oezi_cheat_experience, Icons.Rounded.Star, "xp 500", gives = "+500"),
            OeziCheat(R.string.oezi_cheat_fuel, Icons.Rounded.LocalGasStation, "fuel 100000", gives = "+100 000"),
            OeziCheat(R.string.oezi_cheat_nukes, Icons.Rounded.Warning, "nuke 10", gives = "+10"),
        ),
    ),
    OeziCheatPage(
        R.string.oezi_cheats_instant,
        listOf(
            OeziCheat(R.string.oezi_cheat_construction, Icons.Rounded.Construction, "instantconstruction", everyone = true),
            OeziCheat(R.string.oezi_cheat_training, Icons.Rounded.FitnessCenter, "instanttraining", everyone = true),
            OeziCheat(R.string.oezi_cheat_focus, Icons.Rounded.Flag, "Focus.AutoComplete", everyone = true),
            OeziCheat(R.string.oezi_cheat_decisions, Icons.Rounded.Gavel, "Decision.NoChecks", everyone = true),
            OeziCheat(R.string.oezi_cheat_research_click, Icons.Rounded.TouchApp, "research_on_icon_click"),
            OeziCheat(R.string.oezi_cheat_research_all, Icons.Rounded.Science, "research all", gives = "", careful = true),
            OeziCheat(R.string.oezi_cheat_projects, Icons.Rounded.RocketLaunch, "sp_instant", gives = ""),
            OeziCheat(R.string.oezi_cheat_agency, Icons.Rounded.PersonSearch, "Agency.AutoComplete"),
            OeziCheat(R.string.oezi_cheat_intel, Icons.Rounded.Hub, "IntelNetwork.Instant"),
        ),
    ),
    OeziCheatPage(
        R.string.oezi_cheats_war,
        listOf(
            OeziCheat(R.string.oezi_cheat_fog, Icons.Rounded.Cloud, "fow"),
            OeziCheat(R.string.oezi_cheat_yes, Icons.Rounded.Handshake, "yesman"),
            OeziCheat(R.string.oezi_cheat_no_wargoal, Icons.Rounded.Bolt, "no_wargoal"),
            OeziCheat(R.string.oezi_cheat_teleport, Icons.Rounded.NearMe, "teleport"),
            OeziCheat(R.string.oezi_cheat_traits, Icons.Rounded.School, "allowtraits"),
            OeziCheat(R.string.oezi_cheat_invasion, Icons.Rounded.DirectionsBoat, "bypass_invasion_superiority_check"),
            OeziCheat(R.string.oezi_cheat_ai, Icons.Rounded.SmartToy, "ai"),
            OeziCheat(R.string.oezi_cheat_operations, Icons.Rounded.AutoAwesome, "Operation.Instant"),
            OeziCheat(R.string.oezi_cheat_debug, Icons.Rounded.BugReport, "tdebug"),
        ),
    ),
)
