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

/** OeziPlay's own in-game settings. Global, not per game. */
internal object OeziPrefs {
    private const val MENU_BUTTON = "oezi_menu_button"
    private const val MENU_BUTTON_X = "oezi_menu_button_x"
    private const val MENU_BUTTON_Y = "oezi_menu_button_y"
    private const val HINTS_SHOWN = "oezi_hints_shown"
    private const val CONTROL_SCALE = "oezi_control_scale"
    private const val GLASS_CONTROLS = "oezi_glass_controls"
    private const val MAX_HINTS = 3f

    // Compose state, so the button over the game follows the switch in the menu at once.
    private val menuButtonState by lazy { mutableStateOf(PrefManager.getBoolean(MENU_BUTTON, true)) }
    var menuButton: Boolean
        get() = menuButtonState.value
        set(value) {
            menuButtonState.value = value
            PrefManager.setBoolean(MENU_BUTTON, value)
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
