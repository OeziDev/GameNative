/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.gamenative.PrefManager
import app.gamenative.R
import app.gamenative.ui.theme.PluviaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

/** Whether the phone's battery saving leaves the app alone while it is behind another one. */
internal object OeziBattery {
    private const val ASKED = "oezi_battery_asked"

    var asked: Boolean
        get() = PrefManager.getBoolean(ASKED, false)
        set(value) = PrefManager.setBoolean(ASKED, value)

    fun isFree(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) ?: true

    /** Android asks the player itself; the answer shows the next time [isFree] is read. */
    @SuppressLint("BatteryLife")
    fun request(context: Context) {
        val ask = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
        runCatching { context.startActivity(ask) }
            .recoverCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            .onFailure { Timber.w(it, "No battery settings on this phone") }
    }
}

/** Asked once, after the first game: battery saving is a common reason for games that end behind other apps. */
@Composable
internal fun OeziBatteryDialog() {
    val context = LocalContext.current
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        shown = withContext(Dispatchers.IO) {
            !OeziBattery.asked && OeziPrefs.keepRunning && OeziSessionLog.file(context).exists() && !OeziBattery.isFree(context)
        }
    }
    if (!shown) return
    val done = {
        OeziBattery.asked = true
        shown = false
    }
    PluviaTheme {
        AlertDialog(
            onDismissRequest = done,
            title = { Text(stringResource(R.string.oezi_battery_title)) },
            text = { Text(stringResource(R.string.oezi_battery_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        done()
                        OeziBattery.request(context)
                    },
                ) { Text(stringResource(R.string.oezi_battery_allow)) }
            },
            dismissButton = { TextButton(onClick = done) { Text(stringResource(R.string.oezi_battery_later)) } },
        )
    }
}

/** The lines on the profile page about games that end by themselves. */
@Composable
internal fun OeziBackgroundRows() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var free by remember { mutableStateOf(OeziBattery.isFree(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { free = OeziBattery.isFree(context) }
    YouRow(
        text = stringResource(R.string.oezi_battery_row),
        icon = Icons.Rounded.BatteryChargingFull,
        detail = stringResource(if (free) R.string.oezi_battery_on else R.string.oezi_battery_allow),
        highlight = free,
        onClick = { if (!free) OeziBattery.request(context) },
    )
    OeziHelperLimitRow()
    YouRow(
        text = stringResource(R.string.oezi_crash_row),
        icon = Icons.Rounded.BugReport,
        onClick = {
            scope.launch {
                val file = withContext(Dispatchers.IO) { OeziCrashReport.history(context.applicationContext) } ?: return@launch
                runCatching { OeziCrashReport.share(context, file) }.onFailure { Timber.w(it, "Could not share the record") }
            }
        },
    )
}
