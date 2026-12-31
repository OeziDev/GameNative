/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.gamenative.R

/** What a game does behind other apps, in a word: "5 FPS", or that it stops. */
@Composable
internal fun behindText(fps: Int): String =
    if (fps > 0) stringResource(R.string.performance_hud_fps_limiter_value, fps) else stringResource(R.string.oezi_behind_pause)

/** The same choice as in the in-game menu, on the profile page. */
@Composable
internal fun OeziBehindRow() {
    var choosing by remember { mutableStateOf(false) }
    YouRow(
        text = stringResource(R.string.oezi_behind_row),
        icon = Icons.Rounded.Layers,
        detail = behindText(OeziPrefs.behindFps),
        highlight = true,
        onClick = { choosing = true },
    )
    if (choosing) OeziBehindDialog(onDone = { choosing = false })
}

@Composable
internal fun OeziBehindDialog(onDone: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(stringResource(R.string.oezi_behind_row)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.oezi_behind_hint), modifier = Modifier.padding(bottom = 6.dp))
                OeziPrefs.BEHIND_CHOICES.forEach { fps ->
                    val chosen = fps == OeziPrefs.behindFps
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = chosen, role = Role.RadioButton) { OeziPrefs.behindFps = fps }
                            .padding(vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = chosen, onClick = null, modifier = Modifier.padding(end = 12.dp))
                        Text(behindText(fps), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text(stringResource(R.string.close)) } },
    )
}
