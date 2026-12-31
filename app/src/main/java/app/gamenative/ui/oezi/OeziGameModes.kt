/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.view.View
import app.gamenative.PluviaApp
import app.gamenative.R
import app.gamenative.powercontrol.PowerManager
import app.gamenative.powercontrol.PowerProfile
import app.gamenative.powercontrol.profiles.PerformancePreset
import app.gamenative.ui.component.QuickMenuAction
import timber.log.Timber
import java.io.File

/**
 * One-tap game modes. Each mode sets the frame limit and, where the phone's power driver is
 * available (Samsung Performance SDK on Galaxy), how far the CPU and GPU may clock up.
 *
 * The ceilings are fractions of the driver's own range, so they fit any level count.
 * [fps] null means no frame limit.
 */
internal enum class OeziGameMode(
    val titleRes: Int,
    val fps: Int?,
    val cpuCeiling: Float,
    val gpuCeiling: Float,
    val floor: Float,
) {
    COOL(R.string.oezi_mode_cool, 30, 0.5f, 0.5f, 0f),
    // The processor stays free: it does most of the work, and held back it makes the game itself slower
    BALANCED(R.string.oezi_mode_balanced, 45, 1f, 0.75f, 0f),
    SMOOTH(R.string.oezi_mode_smooth, 60, 1f, 1f, 0f),
    MAX(R.string.oezi_mode_max, null, 1f, 1f, 0.5f),
    ;

    companion object {
        /** The mode whose frame limit matches what is running now, or null for a custom limit. */
        fun matching(limiterEnabled: Boolean, target: Int): OeziGameMode? =
            if (!limiterEnabled) MAX else entries.find { it.fps == target }
    }
}

/** Index into a driver range of [size] steps for a 0..1 [fraction]. */
internal fun oeziLevel(size: Int, fraction: Float): Int =
    if (size <= 1) 0 else ((size - 1) * fraction).toInt().coerceIn(0, size - 1)

/**
 * Up to version 36 the balanced mode held the processor back, and that was saved with the game. Takes it back,
 * once for each game: a limit the player sets later stays.
 */
internal fun liftProcessor(saved: PowerProfile, folder: File?, steps: List<Long>): PowerProfile {
    val done = File(folder ?: return saved, ".config/.oezi-processor")
    if (done.exists()) return saved
    runCatching {
        done.parentFile?.mkdirs()
        done.createNewFile()
    }
    val held = steps.getOrNull(oeziLevel(steps.size, 0.75f)) ?: return saved
    return if (saved.name == PerformancePreset.CUSTOM.displayName && saved.maxCpuFreq == held) saved.copy(maxCpuFreq = steps.last()) else saved
}

/** Blocking driver calls: call from a background thread. */
internal fun applyPowerCeilings(mode: OeziGameMode) {
    try {
        if (!PowerManager.isDriverSupported()) return
        if (!PowerManager.isProfilePowerControlEnabled()) PowerManager.setPowerControlEnabled(true)
        PowerManager.setProfileName(PerformancePreset.CUSTOM.displayName)

        // Drop the floor before moving the ceiling, so the floor is never above it.
        val cpuSteps = PowerManager.getAvailableCpuFrequencies()
        if (cpuSteps.isNotEmpty()) {
            PowerManager.setMinCpuValue(cpuSteps.first())
            PowerManager.setMaxCpuValue(cpuSteps[oeziLevel(cpuSteps.size, mode.cpuCeiling)])
            if (mode.floor > 0f) PowerManager.setMinCpuValue(cpuSteps[oeziLevel(cpuSteps.size, mode.floor)])
        }
        val gpuLevels = if (PowerManager.isGpuSupported()) PowerManager.getGpuInfo()?.numGpuPowerLevels ?: 0 else 0
        if (gpuLevels > 1) {
            PowerManager.setMinGpuPowerLevel(0)
            PowerManager.setMaxGpuPowerLevel(oeziLevel(gpuLevels, mode.gpuCeiling))
            if (mode.floor > 0f) PowerManager.setMinGpuPowerLevel(oeziLevel(gpuLevels, mode.floor))
        }
        PowerManager.refreshUiState()
    } catch (e: Exception) {
        Timber.tag("OeziPlay").e(e, "Could not apply power ceilings for $mode")
    }
}

/**
 * How the player touches the game. Three separate switches (on-screen controls, shooter mode,
 * touchscreen mode) become one choice, so they can never contradict each other.
 */
internal enum class OeziControlStyle(val titleRes: Int, val hintRes: Int) {
    GAMEPAD(R.string.oezi_style_gamepad, R.string.oezi_style_gamepad_hint),
    SHOOTER(R.string.oezi_style_shooter, R.string.oezi_style_shooter_hint),
    TOUCH(R.string.oezi_style_touch, R.string.oezi_style_touch_hint),
    HIDDEN(R.string.oezi_style_hidden, R.string.oezi_style_hidden_hint),
    ;

    companion object {
        fun from(activeToggleIds: Set<Int>): OeziControlStyle = when {
            QuickMenuAction.TOUCHSCREEN_MODE in activeToggleIds -> TOUCH
            QuickMenuAction.INPUT_CONTROLS !in activeToggleIds -> HIDDEN
            QuickMenuAction.SHOOTER_MODE in activeToggleIds -> SHOOTER
            else -> GAMEPAD
        }
    }
}

/** The on-screen controls as they are now, not as the last composition saw them. */
private fun controlsShown(): Boolean =
    PluviaApp.inputControlsView?.let { it.isShowTouchscreenControls && it.visibility == View.VISIBLE } == true

/**
 * Reaches [target] through the menu's own toggles. Leaving touchscreen mode may bring the
 * on-screen controls back by itself, so their state is read again before the last step.
 */
internal fun applyControlStyle(target: OeziControlStyle, activeToggleIds: Set<Int>, toggle: (Int) -> Boolean) {
    val touchOn = QuickMenuAction.TOUCHSCREEN_MODE in activeToggleIds
    val shooterOn = QuickMenuAction.SHOOTER_MODE in activeToggleIds
    if (touchOn != (target == OeziControlStyle.TOUCH)) toggle(QuickMenuAction.TOUCHSCREEN_MODE)
    if (target == OeziControlStyle.TOUCH) return
    if (shooterOn != (target == OeziControlStyle.SHOOTER)) toggle(QuickMenuAction.SHOOTER_MODE)
    if (controlsShown() != (target != OeziControlStyle.HIDDEN)) toggle(QuickMenuAction.INPUT_CONTROLS)
}
