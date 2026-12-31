/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import androidx.compose.runtime.mutableStateOf
import app.gamenative.PluviaApp
import app.gamenative.PrefManager
import com.winlator.widget.InputControlsView
import com.winlator.widget.TouchpadView
import com.winlator.xserver.XServer
import java.util.Locale

/** OeziPlay's own in-game settings. Global, not per game. */
internal object OeziPrefs {
    private const val MENU_BUTTON = "oezi_menu_button"
    private const val MENU_BUTTON_X = "oezi_menu_button_x"
    private const val MENU_BUTTON_Y = "oezi_menu_button_y"
    private const val MENU_OPEN = "oezi_short_menu"
    private const val HINTS_SHOWN = "oezi_hints_shown_2"
    private const val CONTROL_SCALE = "oezi_control_scale"
    private const val GLASS_CONTROLS = "oezi_glass_controls"
    private const val KEEP_RUNNING = "oezi_keep_running"
    private const val BEHIND_FPS = "oezi_behind_fps"
    private const val HOLD_RIGHT_CLICK = "oezi_hold_right_click"
    private const val MAX_HINTS = 3f

    // Compose state, so the button over the game follows the switch in the menu at once.
    private val menuButtonState by lazy { mutableStateOf(PrefManager.getBoolean(MENU_BUTTON, true)) }
    var menuButton: Boolean
        get() = menuButtonState.value
        set(value) {
            menuButtonState.value = value
            PrefManager.setBoolean(MENU_BUTTON, value)
        }

    /** Whether the short menu is unfolded beside the button. It stays that way until the button is tapped again. */
    private val menuOpenState by lazy { mutableStateOf(PrefManager.getBoolean(MENU_OPEN, false)) }
    var menuOpen: Boolean
        get() = menuOpenState.value
        set(value) {
            menuOpenState.value = value
            PrefManager.setBoolean(MENU_OPEN, value)
        }

    /** Position of the floating menu button, as a share of the free width and height. */
    var menuButtonX: Float
        get() = PrefManager.getFloat(MENU_BUTTON_X, 0.5f).coerceIn(0f, 1f)
        set(value) = PrefManager.setFloat(MENU_BUTTON_X, value)

    var menuButtonY: Float
        get() = PrefManager.getFloat(MENU_BUTTON_Y, 0.02f).coerceIn(0f, 1f)
        set(value) = PrefManager.setFloat(MENU_BUTTON_Y, value)

    /** True for the first few game sessions, then never again. Counts the call. */
    fun takeHint(): Boolean {
        val shown = PrefManager.getFloat(HINTS_SHOWN, 0f)
        if (shown >= MAX_HINTS) return false
        PrefManager.setFloat(HINTS_SHOWN, shown + 1f)
        return true
    }

    // The panel with console commands
    var trainerX: Float
        get() = PrefManager.getFloat("oezi_trainer_x", 1f).coerceIn(0f, 1f)
        set(value) = PrefManager.setFloat("oezi_trainer_x", value)

    var trainerY: Float
        get() = PrefManager.getFloat("oezi_trainer_y", 1f).coerceIn(0f, 1f)
        set(value) = PrefManager.setFloat("oezi_trainer_y", value)

    var trainerPage: Int
        get() = PrefManager.getFloat("oezi_trainer_page", 0f).toInt()
        set(value) = PrefManager.setFloat("oezi_trainer_page", value.toFloat())

    /** The player's own commands, kept for each game. */
    fun ownCommands(game: String): List<OeziOwnCommand> = OeziOwnCommand.read(PrefManager.getString("oezi_commands_$game", "[]"))

    fun saveOwnCommands(game: String, commands: List<OeziOwnCommand>) =
        PrefManager.setString("oezi_commands_$game", OeziOwnCommand.write(commands))

    // The small keyboard over the game
    var keyboardX: Float
        get() = PrefManager.getFloat("oezi_keyboard_x", 0.5f).coerceIn(0f, 1f)
        set(value) = PrefManager.setFloat("oezi_keyboard_x", value)

    var keyboardY: Float
        get() = PrefManager.getFloat("oezi_keyboard_y", 1f).coerceIn(0f, 1f)
        set(value) = PrefManager.setFloat("oezi_keyboard_y", value)

    /** Position in the list of sizes; the middle one to begin with. */
    var keyboardSize: Int
        get() = PrefManager.getFloat("oezi_keyboard_size", 1f).toInt()
        set(value) = PrefManager.setFloat("oezi_keyboard_size", value.toFloat())

    var keyboardGlass: Int
        get() = PrefManager.getFloat("oezi_keyboard_glass", 0f).toInt()
        set(value) = PrefManager.setFloat("oezi_keyboard_glass", value.toFloat())

    /** Language of the keys: the one of the app until the player picks another. */
    var keyboardLayout: String
        get() = PrefManager.getString("oezi_keyboard_layout", "")
            .ifEmpty { PrefManager.appLanguage }
            .ifEmpty { Locale.getDefault().language }
        set(value) = PrefManager.setString("oezi_keyboard_layout", value)

    /** What [behindFps] can be. */
    val BEHIND_CHOICES = listOf(0, 5, 10, 15, 30)

    /** Frames per second of a game while another app is in front. 0 stops it until the player is back. */
    private val behindFpsState by lazy {
        mutableStateOf(if (PrefManager.getBoolean(KEEP_RUNNING, true)) PrefManager.getFloat(BEHIND_FPS, 5f).toInt() else 0)
    }
    var behindFps: Int
        get() = behindFpsState.value
        set(value) {
            behindFpsState.value = value
            PrefManager.setBoolean(KEEP_RUNNING, value > 0)
            if (value > 0) PrefManager.setFloat(BEHIND_FPS, value.toFloat())
            applyBehindFps()
            // The home page is in front of the game right now
            if (OeziRunning.away) PluviaApp.xServerView?.getxServer()?.setHidden(true)
        }

    /** Whether a game goes on while another app is in front. */
    val keepRunning: Boolean get() = behindFps > 0

    /** Behind the home page even a game that is to stop behind other apps goes on, so it gets the least there is. */
    private fun applyBehindFps() = XServer.setHiddenFrameRate(if (behindFps > 0) behindFps else 5)

    /** Whether one finger held still on the game is a right click. */
    private val holdRightClickState by lazy { mutableStateOf(PrefManager.getBoolean(HOLD_RIGHT_CLICK, true)) }
    var holdRightClick: Boolean
        get() = holdRightClickState.value
        set(value) {
            holdRightClickState.value = value
            PrefManager.setBoolean(HOLD_RIGHT_CLICK, value)
            TouchpadView.setHoldRightClick(value)
        }

    var controlScale: Float
        get() = PrefManager.getFloat(CONTROL_SCALE, 1f)
        set(value) = PrefManager.setFloat(CONTROL_SCALE, value)

    var glassControls: Boolean
        get() = PrefManager.getBoolean(GLASS_CONTROLS, true)
        set(value) = PrefManager.setBoolean(GLASS_CONTROLS, value)

    var controlOpacity: Float
        get() = PrefManager.getFloat("controls_opacity", InputControlsView.DEFAULT_OVERLAY_OPACITY)
        set(value) = PrefManager.setFloat("controls_opacity", value)

    /** Applies the saved look to a freshly created overlay. */
    @JvmStatic
    fun applyTo(view: InputControlsView) {
        TouchpadView.setHoldRightClick(holdRightClick)
        applyBehindFps()
        InputControlsView.setOeziStyle(glassControls)
        view.setControlScale(controlScale)
    }

    /** Redraws the running game's overlay, if there is one. */
    fun onOverlay(block: (InputControlsView) -> Unit) {
        PluviaApp.inputControlsView?.let {
            block(it)
            it.invalidate()
        }
    }
}
