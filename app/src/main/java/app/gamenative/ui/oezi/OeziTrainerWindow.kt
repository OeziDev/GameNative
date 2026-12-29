/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gamenative.PluviaApp
import app.gamenative.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val COLUMNS = 3
private val CellHeight = 44.dp
private val Gap = 4.dp
private val Amber = Color(0xFFFFB547)

/** The panel with commands over the running game, while it is wanted. */
@Composable
internal fun OeziTrainerHost(visible: Boolean) {
    DisposableEffect(Unit) { onDispose { OeziTrainer.reset() } }
    // Lives as long as the game: closing the panel must not stop a command halfway
    val scope = rememberCoroutineScope()
    val server = PluviaApp.xServerView?.getxServer()
    val console = remember(server) { server?.let { OeziConsole(GameKeySink(it)) } }
    if (!visible || !OeziTrainer.open || console == null) return
    OeziTrainerWindow(OeziGameService.appId) { command -> scope.launch { console.run(command) } }
}

/** A small window with a button for each command. [onRun] sends one to the game. */
@Composable
internal fun OeziTrainerWindow(game: String, onRun: (String) -> Unit) {
    val pages = remember(game) { oeziCheatPages(game) }
    var own by remember(game) { mutableStateOf(OeziPrefs.ownCommands(game)) }
    // The player's own page comes after the ready-made ones
    var page by remember(game) { mutableIntStateOf(OeziPrefs.trainerPage.coerceIn(0, pages.size)) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var asked by remember { mutableStateOf<String?>(null) }
    var x by remember { mutableFloatStateOf(OeziPrefs.trainerX) }
    var y by remember { mutableFloatStateOf(OeziPrefs.trainerY) }
    var height by remember { mutableIntStateOf(0) }

    LaunchedEffect(asked) {
        delay(3_000)
        asked = null
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = 400.dp.coerceAtMost(maxWidth - 8.dp)
        val freeX = (constraints.maxWidth - with(LocalDensity.current) { width.toPx() }).coerceAtLeast(1f)
        val freeY = (constraints.maxHeight - height).toFloat().coerceAtLeast(1f)
        val shape = RoundedCornerShape(16.dp)
        Column(
            modifier = Modifier
                .offset { IntOffset((x * freeX).roundToInt(), (y * freeY).roundToInt()) }
                .width(width)
                .onSizeChanged { height = it.height }
                .clip(shape)
                .background(WindowGlass.copy(alpha = 0.88f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
                // A touch between two buttons must not click in the game behind it
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(Gap),
        ) {
            Row(
                Modifier.fillMaxWidth().height(28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Gap),
            ) {
                Text(
                    text = stringResource(R.string.oezi_short_trainer),
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
                Grip(
                    Modifier.weight(1f),
                    onMove = { dx, dy ->
                        x = (x + dx / freeX).coerceIn(0f, 1f)
                        y = (y + dy / freeY).coerceIn(0f, 1f)
                    },
                    onDone = {
                        OeziPrefs.trainerX = x
                        OeziPrefs.trainerY = y
                    },
                )
                ConsoleState()
                BarIcon(Icons.Rounded.Close, R.string.oezi_trainer_close) { OeziTrainer.close() }
            }
            if (pages.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().height(28.dp), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                    (pages.map { it.titleRes } + R.string.oezi_cheats_own).forEachIndexed { index, title ->
                        Tab(stringResource(title), selected = index == page, Modifier.weight(1f)) {
                            page = index
                            OeziPrefs.trainerPage = index
                        }
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().heightIn(max = CellHeight * 3 + Gap * 2).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Gap),
            ) {
                val cheats = pages.getOrNull(page)?.cheats
                if (cheats != null) {
                    Cells(cheats.size) { index, modifier ->
                        val cheat = cheats[index]
                        val asking = asked == cheat.command
                        CheatCell(
                            title = stringResource(cheat.titleRes),
                            detail = when {
                                asking -> stringResource(R.string.oezi_trainer_again)
                                cheat.gives != null -> cheat.gives
                                cheat.everyone -> stringResource(R.string.oezi_trainer_everyone)
                                else -> stringResource(R.string.oezi_trainer_switch)
                            },
                            icon = cheat.icon,
                            lit = OeziTrainer.on[cheat.command] == true,
                            warn = asking,
                            modifier = modifier,
                        ) {
                            if (cheat.careful && !asking) {
                                asked = cheat.command
                            } else {
                                asked = null
                                if (cheat.gives == null) OeziTrainer.on[cheat.command] = OeziTrainer.on[cheat.command] != true
                                onRun(cheat.command)
                            }
                        }
                    }
                } else {
                    Cells(own.size + 1) { index, modifier ->
                        val command = own.getOrNull(index)
                        CheatCell(
                            title = command?.name ?: stringResource(R.string.oezi_trainer_add),
                            detail = command?.command.orEmpty(),
                            icon = if (command != null) Icons.Rounded.Terminal else Icons.Rounded.Add,
                            modifier = modifier,
                            onHold = { editing = index },
                        ) {
                            if (command != null) onRun(command.command) else editing = index
                        }
                    }
                }
            }
            Text(
                text = stringResource(if (page < pages.size) R.string.oezi_trainer_ironman else R.string.oezi_trainer_own_hint),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, lineHeight = 13.sp),
                color = Color.White.copy(alpha = 0.62f),
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }

    editing?.let { index ->
        CommandDialog(
            start = own.getOrNull(index),
            onSave = { command ->
                own = if (index < own.size) own.toMutableList().also { it[index] = command } else own + command
                OeziPrefs.saveOwnCommands(game, own)
                editing = null
            },
            onDelete = {
                own = own.filterIndexed { at, _ -> at != index }
                OeziPrefs.saveOwnCommands(game, own)
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

/** Shows what the panel believes about the console; a tap puts it right. */
@Composable
private fun ConsoleState() {
    val open = OeziTrainer.consoleOpen
    Tab(
        label = stringResource(if (open) R.string.oezi_trainer_console_open else R.string.oezi_trainer_console_closed),
        selected = open,
        modifier = Modifier.width(104.dp),
    ) { OeziTrainer.consoleOpen = !open }
}

@Composable
private fun Cells(count: Int, cell: @Composable (index: Int, modifier: Modifier) -> Unit) {
    (0 until count).chunked(COLUMNS).forEach { row ->
        Row(Modifier.fillMaxWidth().height(CellHeight), horizontalArrangement = Arrangement.spacedBy(Gap)) {
            row.forEach { cell(it, Modifier.weight(1f).fillMaxHeight()) }
            repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun Tab(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) OeziTurquoise.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.09f))
            .touch(onTap = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium),
            color = if (selected) OnTurquoise else Color.White,
            maxLines = 1,
        )
    }
}

@Composable
private fun CheatCell(
    title: String,
    detail: String,
    icon: ImageVector,
    modifier: Modifier,
    lit: Boolean = false,
    warn: Boolean = false,
    onHold: (() -> Unit)? = null,
    onTap: () -> Unit,
) {
    var taps by remember(title) { mutableIntStateOf(0) }
    var flash by remember(title) { mutableStateOf(false) }
    LaunchedEffect(taps) {
        if (taps == 0) return@LaunchedEffect
        flash = true
        delay(220)
        flash = false
    }
    val face = when {
        warn -> Amber
        lit || flash -> OeziTurquoise
        else -> null
    }
    val ink = if (face != null) OnTurquoise else Color.White
    Row(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(face?.copy(alpha = 0.92f) ?: Color.White.copy(alpha = 0.11f))
            .touch(onHold) {
                taps++
                onTap()
            }
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, tint = if (face != null) ink else OeziTurquoise, modifier = Modifier.size(18.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium),
                color = ink,
                maxLines = if (detail.isEmpty()) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail.isNotEmpty()) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, lineHeight = 13.sp),
                    color = ink.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** A tap that leaves the game its keyboard focus, so an open console keeps listening. */
@Composable
private fun Modifier.touch(onHold: (() -> Unit)? = null, onTap: () -> Unit): Modifier {
    val view = LocalView.current
    val tap by rememberUpdatedState(onTap)
    val hold by rememberUpdatedState(onHold)
    return semantics {
        role = Role.Button
        onClick {
            tap()
            true
        }
    }.pointerInput(onHold != null) {
        detectTapGestures(
            onLongPress = if (onHold == null) {
                null
            } else {
                {
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    hold?.invoke()
                }
            },
            onTap = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                tap()
            },
        )
    }
}

/** Adds or changes a command of the player's own. A new one starts with what was copied last. */
@Composable
private fun CommandDialog(
    start: OeziOwnCommand?,
    onSave: (OeziOwnCommand) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(start?.name.orEmpty()) }
    var command by remember {
        mutableStateOf(start?.command ?: OeziKeyLogic.forConsole(copiedText(context)).takeIf { '\n' !in it && it.length <= 80 }.orEmpty())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.oezi_trainer_edit_title)) },
        text = {
            // Side by side, so both stay above the keyboard on a phone held sideways
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text(stringResource(R.string.oezi_trainer_name)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = command,
                    onValueChange = { command = it.take(200) },
                    label = { Text(stringResource(R.string.oezi_trainer_command)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = command.isNotBlank(),
                onClick = { onSave(OeziOwnCommand(name.trim().ifEmpty { command.trim() }, command.trim())) },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            if (start != null) {
                TextButton(onClick = onDelete) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            }
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
