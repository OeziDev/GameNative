/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.content.ClipboardManager
import android.content.Context
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PhotoSizeSelectSmall
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gamenative.PluviaApp
import app.gamenative.R
import app.gamenative.ui.theme.PluviaTheme
import app.gamenative.ui.util.SnackbarManager
import com.winlator.xserver.XKeycode
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val WindowGlass = Color(0xFF0B171B)

private enum class KeyboardSize(val width: Dp, val key: Dp) {
    SMALL(376.dp, 27.dp),
    MEDIUM(432.dp, 32.dp),
    LARGE(540.dp, 39.dp),
}

private val Opacities = listOf(0.92f, 0.68f, 0.42f)

/** The keyboard over the running game, while it is wanted. */
@Composable
internal fun OeziKeyboardHost(visible: Boolean) {
    DisposableEffect(Unit) { onDispose { OeziKeyboard.close() } }
    if (!visible || !OeziKeyboard.open) return
    val server = PluviaApp.xServerView?.getxServer() ?: return
    OeziKeyboardWindow(remember(server) { GameKeySink(server) })
}

/**
 * A small window with keys. The bar on top moves it; its place, size, see-through and language are kept
 * for the next time.
 */
@Composable
internal fun OeziKeyboardWindow(sink: OeziKeySink) {
    val logic = remember(sink) { OeziKeyLogic(sink) }
    DisposableEffect(logic) { onDispose { logic.releaseAll() } }

    var x by remember { mutableFloatStateOf(OeziPrefs.keyboardX) }
    var y by remember { mutableFloatStateOf(OeziPrefs.keyboardY) }
    var size by remember { mutableStateOf(KeyboardSize.entries[OeziPrefs.keyboardSize.coerceIn(KeyboardSize.entries.indices)]) }
    var glass by remember { mutableIntStateOf(OeziPrefs.keyboardGlass.coerceIn(Opacities.indices)) }
    var layout by remember { mutableStateOf(OeziKeyLayout.of(OeziPrefs.keyboardLayout)) }
    var symbols by remember { mutableStateOf(false) }
    var functionKeys by remember { mutableStateOf(false) }
    var height by remember { mutableIntStateOf(0) }
    val opacity = Opacities[glass]
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pasting by remember { mutableStateOf<Job?>(null) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = size.width.coerceAtMost(maxWidth - 8.dp)
        val freeX = (constraints.maxWidth - with(LocalDensity.current) { width.toPx() }).coerceAtLeast(1f)
        val freeY = (constraints.maxHeight - height).toFloat().coerceAtLeast(1f)
        val shape = RoundedCornerShape(16.dp)
        Column(
            modifier = Modifier
                .offset { IntOffset((x * freeX).roundToInt(), (y * freeY).roundToInt()) }
                .width(width)
                .onSizeChanged { height = it.height }
                .clip(shape)
                .background(WindowGlass.copy(alpha = opacity))
                .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
                // A touch between two keys must not click in the game behind it
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
                .padding(5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().height(28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // The small window needs the room for its grip
                val tight = width < 400.dp
                BarKey("Esc", if (tight) 32.dp else 38.dp, logic, XKeycode.KEY_ESC)
                BarKey(stringResource(R.string.oezi_key_console), if (tight) 54.dp else 60.dp, logic, XKeycode.KEY_GRAVE)
                BarKey("Tab", if (tight) 32.dp else 38.dp, logic, XKeycode.KEY_TAB)
                BarSwitch(if (tight) "Fn" else "F1-12", if (tight) 28.dp else 44.dp, functionKeys) { functionKeys = !functionKeys }
                Grip(
                    Modifier.weight(1f),
                    onMove = { dx, dy ->
                        x = (x + dx / freeX).coerceIn(0f, 1f)
                        y = (y + dy / freeY).coerceIn(0f, 1f)
                    },
                    onDone = {
                        OeziPrefs.keyboardX = x
                        OeziPrefs.keyboardY = y
                    },
                )
                BarIcon(Icons.Rounded.ContentPaste, R.string.oezi_key_paste, tint = OeziTurquoise) {
                    if (pasting?.isActive != true) {
                        val copied = OeziKeyLogic.forConsole(copiedText(context))
                        if (copied.isEmpty()) {
                            SnackbarManager.show(context.getString(R.string.oezi_paste_empty))
                        } else {
                            pasting = scope.launch { logic.paste(copied) }
                        }
                    }
                }
                BarIcon(Icons.Rounded.PhotoSizeSelectSmall, R.string.oezi_key_size) {
                    size = KeyboardSize.entries[(size.ordinal + 1) % KeyboardSize.entries.size]
                    OeziPrefs.keyboardSize = size.ordinal
                }
                BarIcon(Icons.Rounded.Contrast, R.string.oezi_key_glass) {
                    glass = (glass + 1) % Opacities.size
                    OeziPrefs.keyboardGlass = glass
                }
                BarIcon(Icons.Rounded.Keyboard, R.string.oezi_key_android) { OeziKeyboard.switchToAndroid() }
                BarIcon(Icons.Rounded.Close, R.string.oezi_key_close) { OeziKeyboard.close() }
            }
            remember(layout, symbols, functionKeys) { layout.rows(symbols, functionKeys) }.forEach { row ->
                Row(Modifier.fillMaxWidth().height(size.key), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    row.forEach { key ->
                        KeyCap(
                            key = key,
                            logic = logic,
                            lit = key.action == OeziKeyAction.Symbols && symbols,
                            onSymbols = { symbols = !symbols },
                            onLanguage = {
                                layout = layout.next
                                OeziPrefs.keyboardLayout = layout.id
                            },
                            modifier = Modifier.weight(key.width).fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

/** Calls [onDown] when a finger lands and [onUp] when that finger leaves, wherever it has slid to by then. */
@Composable
private fun Modifier.keyTouch(key: Any, onDown: () -> Unit, onUp: () -> Unit): Modifier {
    val view = LocalView.current
    val down by rememberUpdatedState(onDown)
    val up by rememberUpdatedState(onUp)
    return pointerInput(key) {
        awaitEachGesture {
            val finger = awaitFirstDown(requireUnconsumed = false)
            finger.consume()
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            down()
            try {
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == finger.id } ?: break
                    change.consume()
                    if (!change.pressed) break
                }
            } finally {
                up()
            }
        }
    }
}

@Composable
private fun KeyCap(
    key: OeziKey,
    logic: OeziKeyLogic,
    lit: Boolean,
    onSymbols: () -> Unit,
    onLanguage: () -> Unit,
    modifier: Modifier,
) {
    var pressed by remember { mutableStateOf(false) }
    val action = key.action
    val hold = (action as? OeziKeyAction.Modifier)?.let { logic.hold(it.key) }
    val label = if (logic.shifted) key.shiftedLabel else key.label
    Face(
        label = label,
        icon = iconOf(action),
        pressed = pressed || lit || hold != null,
        quiet = key.quiet,
        locked = hold == OeziKeyLogic.Hold.LOCKED,
        modifier = modifier.keyTouch(
            key = key,
            onDown = {
                pressed = true
                when (action) {
                    is OeziKeyAction.Press -> logic.keyDown(action.key)
                    is OeziKeyAction.Type -> logic.type(if (logic.shifted) action.shifted else action.plain)
                    is OeziKeyAction.Modifier -> logic.modifierDown(action.key)
                    OeziKeyAction.Symbols -> onSymbols()
                    OeziKeyAction.Language -> onLanguage()
                }
            },
            onUp = {
                pressed = false
                when (action) {
                    is OeziKeyAction.Press -> logic.keyUp(action.key)
                    is OeziKeyAction.Modifier -> logic.modifierUp(action.key)
                    else -> Unit
                }
            },
        ),
    )
}

@Composable
private fun BarKey(label: String, width: Dp, logic: OeziKeyLogic, key: XKeycode) {
    var pressed by remember { mutableStateOf(false) }
    Face(
        label = label,
        pressed = pressed,
        quiet = true,
        small = true,
        modifier = Modifier.width(width).fillMaxHeight().keyTouch(
            key = key,
            onDown = {
                pressed = true
                logic.keyDown(key)
            },
            onUp = {
                pressed = false
                logic.keyUp(key)
            },
        ),
    )
}

@Composable
private fun BarSwitch(label: String, width: Dp, on: Boolean, onClick: () -> Unit) = Face(
    label = label,
    pressed = on,
    quiet = true,
    small = true,
    modifier = Modifier.width(width).fillMaxHeight().keyTouch(label, onDown = onClick, onUp = {}),
)

/** Drawn rather than written, because a font may show these signs as emoji. */
private fun iconOf(action: OeziKeyAction): ImageVector? = when (action) {
    OeziKeyAction.Press(XKeycode.KEY_LEFT) -> Icons.AutoMirrored.Rounded.KeyboardArrowLeft
    OeziKeyAction.Press(XKeycode.KEY_RIGHT) -> Icons.AutoMirrored.Rounded.KeyboardArrowRight
    OeziKeyAction.Press(XKeycode.KEY_UP) -> Icons.Rounded.KeyboardArrowUp
    OeziKeyAction.Press(XKeycode.KEY_DOWN) -> Icons.Rounded.KeyboardArrowDown
    OeziKeyAction.Press(XKeycode.KEY_BKSP) -> Icons.AutoMirrored.Rounded.Backspace
    OeziKeyAction.Press(XKeycode.KEY_ENTER) -> Icons.AutoMirrored.Rounded.KeyboardReturn
    OeziKeyAction.Modifier(XKeycode.KEY_SHIFT_L) -> Icons.Rounded.ArrowUpward
    else -> null
}

@Composable
private fun Face(
    label: String,
    pressed: Boolean,
    quiet: Boolean,
    modifier: Modifier,
    icon: ImageVector? = null,
    small: Boolean = false,
    locked: Boolean = false,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(
                when {
                    pressed -> OeziTurquoise.copy(alpha = 0.92f)
                    quiet -> Color.White.copy(alpha = 0.09f)
                    else -> Color.White.copy(alpha = 0.18f)
                },
            )
            .then(if (locked) Modifier.border(2.dp, Color.White, RoundedCornerShape(7.dp)) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        val color = if (pressed) Color(0xFF06231F) else Color.White
        if (icon != null) {
            Icon(icon, label, tint = color, modifier = Modifier.size(20.dp))
            return@Box
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = when {
                    small -> 11.5.sp
                    label.length > 1 -> 12.sp
                    else -> 16.sp
                },
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = color,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun BarIcon(icon: ImageVector, descriptionRes: Int, tint: Color = Color.White.copy(alpha = 0.86f), onClick: () -> Unit) {
    val description = stringResource(descriptionRes)
    Box(
        Modifier.size(28.dp).keyTouch(icon, onDown = {}, onUp = onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
    }
}

/** What was copied last in any app, or nothing. */
private fun copiedText(context: Context): String = runCatching {
    context.getSystemService(ClipboardManager::class.java)?.primaryClip
        ?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
}.getOrNull().orEmpty()

/** The free part of the bar: drag it to move the keyboard. */
@Composable
private fun Grip(modifier: Modifier, onMove: (Float, Float) -> Unit, onDone: () -> Unit) {
    val move by rememberUpdatedState(onMove)
    val done by rememberUpdatedState(onDone)
    val description = stringResource(R.string.oezi_key_move)
    Box(
        modifier
            .fillMaxHeight()
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                detectDragGestures(onDragEnd = { done() }, onDragCancel = { done() }) { change, drag ->
                    change.consume()
                    move(drag.x, drag.y)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(38.dp, 5.dp).clip(CircleShape).background(PluviaTheme.colors.textMuted.copy(alpha = 0.7f)))
    }
}
