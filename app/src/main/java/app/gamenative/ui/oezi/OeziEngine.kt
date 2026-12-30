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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.gamenative.PrefManager
import app.gamenative.R
import app.gamenative.ui.util.SnackbarManager
import app.gamenative.utils.ContainerUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import kotlin.system.exitProcess

/**
 * The engine is the native part that takes the frames of a game and puts them on the screen. There are two: the
 * classic one as GameNative ships it, and OeziPlay's own build (cpp/oezi_engine). The player chooses.
 */
object OeziEngine {
    private const val CLASSIC = "vulkan_renderer"
    private const val OWN = "oezi_engine"

    // A file and not a setting: it is written before the app restarts, and it can be read before the settings are up
    private var mark: File? = null

    /** Called once when the app starts, before anything needs the engine. */
    @JvmStatic
    fun prepare(context: Context) {
        mark = File(context.filesDir, "oezi_engine_on")
    }

    /** Whether the player chose our own engine. */
    var own: Boolean
        get() = mark?.exists() ?: false
        set(value) {
            runCatching { if (value) mark?.createNewFile() else mark?.delete() }.onFailure { Timber.w(it, "Could not keep the engine") }
        }

    /** What this run of the app uses. A library stays once it is loaded, so another choice counts after a restart. */
    @Volatile
    private var loaded: String? = null

    val needsRestart: Boolean get() = loaded.let { it != null && it != if (own) OWN else CLASSIC }

    val name: String get() = loaded ?: if (own) OWN else CLASSIC

    /** Called by the classes whose native functions are in the engine. */
    @JvmStatic
    @Synchronized
    fun load() {
        if (loaded != null) return
        if (own) {
            try {
                System.loadLibrary(OWN)
                loaded = OWN
                return
            } catch (e: UnsatisfiedLinkError) {
                Timber.e(e, "Our engine does not load on this phone, taking the classic one")
            }
        }
        System.loadLibrary(CLASSIC)
        loaded = CLASSIC
    }

    /** Whether our engine draws the games in this run of the app. They then go through it instead of Gamescope. */
    val draws: Boolean
        get() {
            if (own) load()
            return loaded == OWN
        }

    /** Remembers how fast the last game ran with the engine in use, to compare the two. */
    internal fun measured(appId: String, fps: Int) = PrefManager.setString("oezi_fps_$name", "$fps $appId")

    /** Frames per second and the game of the last measurement. */
    internal fun lastMeasured(own: Boolean): Pair<Int, String>? =
        PrefManager.getString("oezi_fps_${if (own) OWN else CLASSIC}", "").split(' ', limit = 2)
            .takeIf { it.size == 2 }?.let { (fps, appId) -> fps.toIntOrNull()?.to(appId) }

    internal fun restart(context: Context) {
        val start = context.packageManager.getLaunchIntentForPackage(context.packageName)?.component ?: return
        context.startActivity(Intent.makeRestartActivityTask(start))
        exitProcess(0)
    }
}

/** The line on the profile page that shows the engine and leads to the choice. */
@Composable
internal fun OeziEngineRow() {
    var own by remember { mutableStateOf(OeziEngine.own) }
    var choosing by remember { mutableStateOf(false) }
    YouRow(
        text = stringResource(R.string.oezi_engine_row),
        icon = Icons.Rounded.Memory,
        detail = stringResource(if (own) R.string.oezi_engine_own else R.string.oezi_engine_classic),
        highlight = own,
        onClick = { choosing = true },
    )
    if (choosing) {
        OeziEngineDialog(
            own = own,
            needsRestart = OeziEngine.needsRestart,
            measured = { measuredText(it) },
            onChoose = {
                OeziEngine.own = it
                own = it
            },
            onDone = { choosing = false },
        )
    }
}

@Composable
private fun measuredText(own: Boolean): String? {
    val last = remember(own) { OeziEngine.lastMeasured(own) } ?: return null
    val game by produceState("", last) {
        value = withContext(Dispatchers.IO) { runCatching { ContainerUtils.resolveGameName(last.second) }.getOrDefault("") }
    }
    return stringResource(R.string.oezi_engine_fps, last.first, game)
}

@Composable
internal fun OeziEngineDialog(
    own: Boolean,
    needsRestart: Boolean,
    measured: @Composable (own: Boolean) -> String?,
    onChoose: (Boolean) -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(stringResource(R.string.oezi_engine_row)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Choice(R.string.oezi_engine_classic, R.string.oezi_engine_classic_text, !own, measured(false)) { onChoose(false) }
                Choice(R.string.oezi_engine_own, R.string.oezi_engine_own_text, own, measured(true)) { onChoose(true) }
                if (needsRestart) {
                    Text(
                        text = stringResource(R.string.oezi_engine_restart_text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 10.dp, start = 12.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onDone()
                    if (needsRestart) {
                        if (OeziRunning.game.isEmpty()) {
                            OeziEngine.restart(context)
                        } else {
                            SnackbarManager.show(context.getString(R.string.oezi_running_close_first))
                        }
                    }
                },
            ) { Text(stringResource(if (needsRestart) R.string.oezi_engine_restart else R.string.close)) }
        },
    )
}

@Composable
private fun Choice(name: Int, about: Int, chosen: Boolean, measured: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.RadioButton, onClick = onClick).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        RadioButton(selected = chosen, onClick = null, modifier = Modifier.padding(end = 8.dp))
        Column {
            Text(stringResource(name), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(stringResource(about), style = MaterialTheme.typography.bodySmall)
            if (measured != null) Text(measured, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}
