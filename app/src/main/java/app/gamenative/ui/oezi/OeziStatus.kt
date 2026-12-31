/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.gamenative.powercontrol.PowerManager
import app.gamenative.ui.theme.PluviaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Date
import kotlin.math.roundToInt

/** What the menu header shows about the running session. Null or 0 means unknown. */
internal data class OeziStatus(
    val fps: Int = 0,
    val batteryPercent: Int? = null,
    val charging: Boolean = false,
    val temperatureC: Float? = null,
    val clock: String = "",
    /** How busy the busiest thread of the game and the graphics chip are, in percent, -1 when unknown. */
    val thread: Int = -1,
    val graphics: Int = -1,
) {
    val isHot: Boolean get() = (temperatureC ?: 0f) >= HOT_C
    val isWarm: Boolean get() = (temperatureC ?: 0f) >= WARM_C

    companion object {
        const val WARM_C = 40f
        const val HOT_C = 43f
    }
}

private fun readStatus(context: Context): OeziStatus {
    // Sticky broadcast: no receiver is registered.
    val battery: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.takeIf { it > 0 } ?: 100
    val tenths = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
    return OeziStatus(
        fps = PowerManager.currentFps.takeIf { it.isFinite() }?.roundToInt() ?: 0,
        batteryPercent = if (level >= 0) level * 100 / scale else null,
        charging = (battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0,
        temperatureC = if (tenths > 0) tenths / 10f else null,
        clock = DateFormat.getTimeFormat(context).format(Date()),
        thread = OeziThreadGuide.hottest?.load ?: -1,
        graphics = OeziThreadGuide.graphicsLoad(),
    )
}

/** Refreshes once a second, only while [active]. */
@Composable
internal fun rememberOeziStatus(active: Boolean): State<OeziStatus> {
    val context = LocalContext.current.applicationContext
    return produceState(initialValue = OeziStatus(), active) {
        while (active) {
            value = withContext(Dispatchers.IO) { runCatching { readStatus(context) }.getOrDefault(value) }
            delay(1_000)
        }
    }
}

@Composable
internal fun OeziStatusStrip(status: OeziStatus, modifier: Modifier = Modifier) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (status.fps > 0) StatusItem(Icons.Filled.Speed, "${status.fps}", OeziTurquoise)
        status.temperatureC?.let {
            val color = when {
                status.isHot -> PluviaTheme.colors.accentDanger
                status.isWarm -> PluviaTheme.colors.accentWarning
                else -> quiet
            }
            StatusItem(Icons.Filled.DeviceThermostat, "${it.roundToInt()}°", color)
        }
        status.batteryPercent?.let {
            StatusItem(
                icon = if (status.charging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryFull,
                text = "$it%",
                color = if (it <= 15 && !status.charging) PluviaTheme.colors.accentDanger else quiet,
            )
        }
        if (status.clock.isNotEmpty()) {
            Text(
                text = status.clock,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun StatusItem(icon: ImageVector, text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
        )
    }
}
