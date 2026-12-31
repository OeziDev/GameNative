/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.gamenative.R
import app.gamenative.utils.ContainerUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

/** Row on a game's page that leads to everything about its speed. */
@Composable
internal fun OeziSpeedRow(game: String) {
    var choosing by remember { mutableStateOf(false) }
    var fast by remember(game) { mutableStateOf(OeziSpeed.isFast(game)) }
    OeziPanel {
        YouRow(
            text = stringResource(R.string.oezi_speed_title),
            icon = Icons.Rounded.Speed,
            detail = stringResource(if (fast) R.string.oezi_speed_fast else R.string.oezi_speed_safe),
            highlight = true,
            onClick = { choosing = true },
        )
    }
    if (!choosing) return
    val context = LocalContext.current.applicationContext
    val facts by produceState<OeziGameFacts?>(null, game) { value = withContext(Dispatchers.IO) { readGameFacts(context, game) } }
    OeziSpeedDialog(
        facts = facts,
        fast = fast,
        fellBack = OeziSpeed.fellBack(game),
        onFast = {
            OeziSpeed.choose(game, it)
            fast = it
        },
        onDone = { choosing = false },
        extra = { if (game == OeziPlainMap.GAME) PlainMapSwitch(context, game) },
    )
}

/** Null for a game that was never started, or one whose program is somewhere else. */
internal fun readGameFacts(context: Context, game: String): OeziGameFacts? = runCatching {
    if (ContainerUtils.hasContainer(context, game)) {
        OeziGameScan.program(ContainerUtils.getContainer(context, game))?.let(OeziGameScan::read)
    } else {
        null
    }
}.onFailure { Timber.w(it, "Could not read the game's program") }.getOrNull()

@Composable
internal fun OeziSpeedDialog(
    facts: OeziGameFacts?,
    fast: Boolean,
    fellBack: Boolean,
    onFast: (Boolean) -> Unit,
    onDone: () -> Unit,
    extra: @Composable () -> Unit = {},
) {
    var guide by remember { mutableStateOf(OeziThreadGuide.enabled) }
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val small = MaterialTheme.typography.bodySmall
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(stringResource(R.string.oezi_speed_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (facts != null) {
                    Text(
                        listOf(stringResource(R.string.oezi_speed_bits, facts.bits), facts.graphics).filter { it.isNotEmpty() }.joinToString(" • "),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        stringResource(if (facts.marked) R.string.oezi_speed_marked else R.string.oezi_speed_unmarked),
                        style = small,
                        color = quiet,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                if (fellBack) {
                    Text(stringResource(R.string.oezi_speed_fell), style = small, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 8.dp))
                }
                listOf(false, true).forEach { choice ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = choice == fast, role = Role.RadioButton) { onFast(choice) }
                            .padding(vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = choice == fast, onClick = null, modifier = Modifier.padding(end = 12.dp))
                        Column {
                            Text(
                                stringResource(if (choice) R.string.oezi_speed_fast else R.string.oezi_speed_safe),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(stringResource(if (choice) R.string.oezi_speed_fast_hint else R.string.oezi_speed_safe_hint), style = small, color = quiet)
                        }
                    }
                }
                SwitchLine(R.string.oezi_speed_guide, stringResource(R.string.oezi_speed_guide_hint), guide) {
                    guide = it
                    OeziThreadGuide.enabled = it
                }
                extra()
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
internal fun SwitchLine(title: Int, hint: String, on: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = on, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = on, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun PlainMapSwitch(context: Context, game: String) {
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(OeziPlainMap.active) }
    var changed by remember { mutableStateOf<Int?>(null) }
    val ready by produceState(false) {
        value = withContext(Dispatchers.IO) {
            runCatching { ContainerUtils.hasContainer(context, game) && OeziPlainMap.files(ContainerUtils.getContainer(context, game)).isNotEmpty() }
                .getOrDefault(false)
        }
    }
    // An open game writes its own settings over ours when it closes
    val open = OeziRunning.game == game
    val hint = when {
        open -> stringResource(R.string.oezi_speed_map_open)
        !ready -> stringResource(R.string.oezi_speed_map_missing)
        changed == 0 -> stringResource(R.string.oezi_speed_map_nothing)
        changed != null -> stringResource(R.string.oezi_speed_map_changed, changed ?: 0)
        else -> stringResource(R.string.oezi_speed_map_hint)
    }
    SwitchLine(R.string.oezi_speed_map, hint, on, enabled = ready && !open) { wanted ->
        scope.launch {
            changed = withContext(Dispatchers.IO) {
                runCatching { OeziPlainMap.set(ContainerUtils.getContainer(context, game), wanted) }
                    .onFailure { Timber.w(it, "Could not change the map settings") }.getOrDefault(0)
            }
            on = OeziPlainMap.active
        }
    }
}
