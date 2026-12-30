/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.app.LocaleManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.gamenative.R
import app.gamenative.ui.theme.PluviaTheme
import timber.log.Timber

/**
 * Android allows all apps together 32 helper programs and ends the ones above that without a word, those of an app
 * in the background first. A Windows game needs more than a dozen of them, and when one goes the game goes too.
 * Since Android 14 the developer options have a switch against it. Only the player can turn it.
 */
internal object OeziHelperLimit {
    private const val SETTING = "settings_enable_monitor_phantom_procs"
    private const val SWITCH = "disable_phantom_process_monitor"
    private const val SETTINGS_APP = "com.android.settings"

    fun isOff(context: Context): Boolean =
        runCatching { Settings.Global.getString(context.contentResolver, SETTING) }.getOrNull() == "false"

    val hasSwitch: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

    fun isInTheWay(context: Context) = hasSwitch && !isOff(context)

    fun hasDeveloperOptions(context: Context): Boolean =
        Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) != 0

    /** Opens the page with the switch, or the one where the developer options are unlocked. */
    fun open(context: Context) {
        val page = if (hasDeveloperOptions(context)) {
            // The settings app scrolls to the line with this name
            Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                .putExtra(":settings:fragment_args_key", SWITCH)
                .putExtra(":settings:show_fragment_args", Bundle().apply { putString(":settings:fragment_args_key", SWITCH) })
        } else {
            Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)
        }
        runCatching { context.startActivity(page) }
            .recoverCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
            .onFailure { Timber.w(it, "No settings on this phone") }
    }

    /** What the switch is called on this phone, in the phone's language, which need not be the app's. */
    fun switchName(context: Context) = settingsText(context, "disable_phantom_process_monitor_title", R.string.oezi_limit_switch)

    fun buildNumberName(context: Context) = settingsText(context, "build_number", R.string.oezi_limit_build)

    private fun settingsText(context: Context, name: String, otherwise: Int): String = runCatching {
        var settings = context.createPackageContext(SETTINGS_APP, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val phone = context.getSystemService(LocaleManager::class.java).systemLocales
            settings = settings.createConfigurationContext(Configuration(settings.resources.configuration).apply { setLocales(phone) })
        }
        settings.resources.getString(settings.resources.getIdentifier(name, "string", SETTINGS_APP))
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: context.getString(otherwise)
}

/** The line on the profile page. */
@Composable
internal fun OeziHelperLimitRow() {
    if (!OeziHelperLimit.hasSwitch) return
    val context = LocalContext.current
    var off by remember { mutableStateOf(OeziHelperLimit.isOff(context)) }
    var explain by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { off = OeziHelperLimit.isOff(context) }
    YouRow(
        text = stringResource(R.string.oezi_limit_row),
        icon = Icons.Rounded.AccountTree,
        detail = stringResource(if (off) R.string.oezi_limit_off else R.string.oezi_limit_more),
        highlight = off,
        onClick = { if (!off) explain = true },
    )
    if (explain) OeziHelperLimitDialog(onDone = { explain = false })
}

/** Says what to turn and leads there. Stays open meanwhile, because it can take two steps. */
@Composable
internal fun OeziHelperLimitDialog(onDone: () -> Unit) {
    val context = LocalContext.current
    var looks by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        looks++
        if (OeziHelperLimit.isOff(context)) onDone()
    }
    val unlocked = remember(looks) { OeziHelperLimit.hasDeveloperOptions(context) }
    val step = if (unlocked) {
        stringResource(R.string.oezi_limit_step_switch, remember { OeziHelperLimit.switchName(context) })
    } else {
        stringResource(R.string.oezi_limit_step_unlock, remember { OeziHelperLimit.buildNumberName(context) })
    }
    PluviaTheme {
        AlertDialog(
            onDismissRequest = onDone,
            title = { Text(stringResource(R.string.oezi_limit_row)) },
            text = { Text(stringResource(R.string.oezi_limit_text) + "\n\n" + step) },
            confirmButton = { TextButton(onClick = { OeziHelperLimit.open(context) }) { Text(stringResource(R.string.oezi_limit_open)) } },
            dismissButton = { TextButton(onClick = onDone) { Text(stringResource(R.string.close)) } },
        )
    }
}
