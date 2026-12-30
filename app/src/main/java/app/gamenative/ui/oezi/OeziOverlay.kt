/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.graphics.RectF
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gamenative.PluviaApp
import app.gamenative.R
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

private val Glass = Color(0xFF0B1B22)

private val ButtonSize = 44.dp
private val ItemWidth = 50.dp
private const val HOLD_MS = 420L

/** Everything OeziPlay puts over the running game. The button comes last, so a window never buries it. */
@Composable
internal fun OeziGameOverlay(visible: Boolean, onOpenMenu: () -> Unit, onKeyboard: () -> Unit) {
    OeziKeyboardHost(visible)
    OeziTrainerHost(visible)
    OeziFloatingMenu(
        visible = visible,
        onOpenMenu = {
            // An open window would take the back press for itself
            OeziKeyboard.close()
            OeziTrainer.close()
            onOpenMenu()
        },
        onKeyboard = onKeyboard,
    )
    OeziGameSession()
}

/**
 * Small button that floats over the running game. A tap unfolds a short menu beside it (keyboard,
 * commands, home page, full menu), which stays until the next tap. Holding it opens the keyboard. Dragging moves
 * it to any place, also after a hold. It fades when left alone so it never hides the game.
 */
@Composable
internal fun OeziFloatingMenu(
    visible: Boolean,
    onOpenMenu: () -> Unit,
    onKeyboard: () -> Unit,
) {
    val openMenu by rememberUpdatedState(onOpenMenu)
    val openKeyboard by rememberUpdatedState(onKeyboard)
    val haptics = LocalHapticFeedback.current
    var x by remember { mutableFloatStateOf(OeziPrefs.menuButtonX) }
    var y by remember { mutableFloatStateOf(OeziPrefs.menuButtonY) }
    var touches by remember { mutableIntStateOf(0) }
    var awake by remember { mutableStateOf(true) }
    var dragging by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf(false) }
    var mouseSwitch by remember { mutableStateOf<RectF?>(null) }

    // The controls draw a mouse switch of their own at the top while shooter mode is on.
    LaunchedEffect(visible) {
        while (visible) {
            mouseSwitch = PluviaApp.inputControlsView?.shooterToggleBounds
            delay(500)
        }
    }
    LaunchedEffect(touches, visible) {
        awake = true
        delay(3_000)
        awake = false
    }
    // The loading screen covers the game for a while: count a hint only once the player can see it.
    LaunchedEffect(Unit) {
        delay(3_000)
        while (PluviaApp.isBootingSplashShowing) delay(500)
        if (OeziPrefs.menuButton && OeziPrefs.takeHint()) {
            hint = true
            delay(10_000)
            hint = false
        }
    }

    if (!visible || !OeziPrefs.menuButton) return

    val alpha by animateFloatAsState(if (awake || hint) 0.95f else if (OeziPrefs.menuOpen) 0.7f else 0.42f, label = "menuButtonAlpha")
    val label = stringResource(R.string.oezi_menu_button)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val buttonPx = with(density) { ButtonSize.toPx() }
        val freeX = (constraints.maxWidth - buttonPx).coerceAtLeast(1f)
        val freeY = (constraints.maxHeight - buttonPx).coerceAtLeast(1f)
        val gap = with(density) { 10.dp.toPx() }
        val shownX = clearOf(mouseSwitch, x * freeX, y * freeY, buttonPx, gap)
        val currentShownX by rememberUpdatedState(shownX)

        AnimatedVisibility(
            visible = hint,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.offset {
                val width = 250.dp.toPx()
                val edge = 8.dp.toPx()
                val left = (shownX + buttonPx / 2 - width / 2)
                    .coerceIn(edge, (constraints.maxWidth - width - edge).coerceAtLeast(edge))
                val top = if (y < 0.5f) y * freeY + buttonPx + edge else y * freeY - 76.dp.toPx()
                IntOffset(left.roundToInt(), top.roundToInt())
            },
        ) {
            Text(
                text = stringResource(R.string.oezi_menu_button_hint),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White,
                modifier = Modifier
                    .width(250.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Glass.copy(alpha = 0.92f))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            )
        }

        // Beside the button, on the side with more room. Out of the way while the button is on the move.
        if (OeziPrefs.menuOpen && !dragging) {
            val menuWidth = ItemWidth * 4 + 8.dp
            val menuPx = with(density) { menuWidth.toPx() }
            val space = with(density) { 2.dp.toPx() }
            val menuLeft = if (shownX + buttonPx / 2 < constraints.maxWidth / 2f) shownX + buttonPx + space else shownX - space - menuPx
            val shape = RoundedCornerShape(ButtonSize / 2)
            Row(
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .offset { IntOffset(menuLeft.roundToInt(), (y * freeY).roundToInt()) }
                    .size(menuWidth, ButtonSize)
                    .alpha(alpha)
                    .padding(vertical = 2.dp)
                    .clip(shape)
                    .background(Glass.copy(alpha = 0.82f))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), shape),
            ) {
                ShortMenuItem(Icons.Rounded.Keyboard, R.string.oezi_short_keyboard, lit = OeziKeyboard.open) {
                    touches++
                    openKeyboard()
                }
                ShortMenuItem(Icons.Rounded.Bolt, R.string.oezi_short_trainer, lit = OeziTrainer.open) {
                    touches++
                    OeziTrainer.toggle()
                }
                ShortMenuItem(Icons.Rounded.Home, R.string.oezi_nav_home, lit = false) { OeziRunning.leave() }
                ShortMenuItem(Icons.Rounded.Menu, R.string.oezi_short_menu, lit = false) { openMenu() }
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset { IntOffset(shownX.roundToInt(), (y * freeY).roundToInt()) }
                .size(ButtonSize)
                .alpha(alpha)
                .semantics {
                    contentDescription = label
                    onClick {
                        OeziPrefs.menuOpen = !OeziPrefs.menuOpen
                        true
                    }
                }
                .pointerInput(Unit) {
                    var held = false
                    detectTapGestures(
                        onPress = {
                            touches++
                            held = false
                            // The keyboard waits for the finger to leave, so a hold can still turn into a drag
                            if (withTimeoutOrNull(HOLD_MS) { tryAwaitRelease() } == null) {
                                held = true
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        },
                        onTap = {
                            hint = false
                            if (held) openKeyboard() else OeziPrefs.menuOpen = !OeziPrefs.menuOpen
                        },
                    )
                }
                .pointerInput(freeX, freeY) {
                    val drop = {
                        dragging = false
                        touches++
                        OeziPrefs.menuButtonX = x
                        OeziPrefs.menuButtonY = y
                    }
                    detectDragGestures(
                        onDragStart = {
                            dragging = true
                            touches++
                            x = currentShownX / freeX
                        },
                        onDragEnd = drop,
                        onDragCancel = drop,
                    ) { change, drag ->
                        change.consume()
                        x = (x + drag.x / freeX).coerceIn(0f, 1f)
                        y = (y + drag.y / freeY).coerceIn(0f, 1f)
                    }
                }
                .padding(2.dp)
                .clip(CircleShape)
                .background(Glass.copy(alpha = 0.82f))
                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
        ) {
            OeziMark(size = 24.dp)
        }
    }
}

@Composable
private fun ShortMenuItem(icon: ImageVector, labelRes: Int, lit: Boolean, onClick: () -> Unit) {
    val click by rememberUpdatedState(onClick)
    val haptics = LocalHapticFeedback.current
    val color = if (lit) OeziTurquoise else Color.White
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .size(ItemWidth, ButtonSize)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick {
                    click()
                    true
                }
            }
            .pointerInput(Unit) {
                detectTapGestures {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    click()
                }
            },
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(19.dp))
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, lineHeight = 11.sp, letterSpacing = 0.sp),
            color = color,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** [left], moved beside [blocked] when the button would cover it. All in pixels of the full screen. */
internal fun clearOf(blocked: RectF?, left: Float, top: Float, size: Float, gap: Float): Float {
    if (blocked == null || top >= blocked.bottom + gap / 2 || top + size <= blocked.top - gap / 2) return left
    if (left >= blocked.right + gap || left + size <= blocked.left - gap) return left
    val before = blocked.left - gap - size
    return if (before >= 0f) before else blocked.right + gap
}

/** Puts a question between the exit button and the game's end: a slip must not cost a save. */
@Composable
internal fun OeziExitGuard(
    ask: Boolean,
    onExit: () -> Unit,
    button: @Composable (onClick: () -> Unit) -> Unit,
) {
    var asking by remember { mutableStateOf(false) }
    button { if (ask) asking = true else onExit() }
    if (!asking) return
    AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(stringResource(R.string.oezi_exit_title)) },
        text = { Text(stringResource(R.string.oezi_exit_text)) },
        confirmButton = {
            TextButton(
                onClick = {
                    asking = false
                    onExit()
                },
            ) { Text(stringResource(R.string.exit_game), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = {
            TextButton(onClick = { asking = false }) { Text(stringResource(R.string.oezi_exit_stay)) }
        },
    )
}

/** Short label under a rail icon, or null for a tab OeziPlay does not know. */
internal fun oeziRailLabel(contentDescriptionResId: Int): Int? = when (contentDescriptionResId) {
    R.string.oezi_tab_title -> R.string.oezi_rail_home
    R.string.performance_hud -> R.string.oezi_rail_hud
    R.string.power_control -> R.string.oezi_rail_power
    R.string.gamescope_tab_title -> R.string.oezi_rail_display
    R.string.neuralscale_tab_title -> R.string.oezi_rail_upscale
    R.string.lsfg_tab_title -> R.string.oezi_rail_frames
    R.string.steam_invite_tab_title -> R.string.oezi_rail_invite
    R.string.screen_effects -> R.string.oezi_rail_effects
    R.string.quick_menu_tab_controller -> R.string.oezi_rail_controls
    R.string.task_manager -> R.string.oezi_rail_tasks
    else -> null
}
