/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gamenative.R
import app.gamenative.ui.component.focusRing
import app.gamenative.ui.theme.PluviaTheme
import app.gamenative.ui.util.gamepadHintSpace

/** The one large button of a game: play, install, pause or resume. */
internal data class OeziMainAction(
    val label: String,
    val enabled: Boolean,
    val installed: Boolean,
    /** 0..1 while a download runs or waits, else null. */
    val progress: Float? = null,
    val running: Boolean = false,
    val amount: String = "",
    val timeLeft: String = "",
    val onClick: () -> Unit,
)

internal data class OeziQuickAction(val icon: ImageVector, val label: String, val onClick: () -> Unit)

/** The page of a game. Upright everything follows the picture; on its side the picture keeps the left half. */
@Composable
internal fun OeziGamePage(
    name: String,
    maker: String,
    action: OeziMainAction,
    quick: List<OeziQuickAction>,
    facts: List<Pair<String, String>>,
    lines: List<Pair<String, String>>,
    scroll: ScrollState,
    playFocus: FocusRequester,
    onBack: () -> Unit,
    onFullscreen: (() -> Unit)?,
    onPictureHeight: (Int) -> Unit,
    onProgressPlaced: (Rect) -> Unit,
    picture: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    notes: @Composable () -> Unit = {},
    details: @Composable () -> Unit = {},
) {
    val background = MaterialTheme.colorScheme.background
    if (oeziLandscape) {
        LaunchedEffect(Unit) { onPictureHeight(Int.MAX_VALUE) }
        Row(modifier.fillMaxSize().background(background)) {
            Box(Modifier.weight(1f).fillMaxHeight()) {
                picture()
                Shade(background, 0.35f)
                TopButtons(onBack, onFullscreen)
                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.navigationBars.union(WindowInsets.displayCutout)
                                .only(WindowInsetsSides.Bottom + WindowInsetsSides.Start),
                        )
                        .padding(start = 20.dp, end = 20.dp, bottom = 18.dp + gamepadHintSpace()),
                ) {
                    Heading(name, maker, small = true)
                    MainButton(action, playFocus, onProgressPlaced, Modifier.padding(top = 14.dp))
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(scroll)
                    .windowInsetsPadding(
                        WindowInsets.statusBars.union(WindowInsets.navigationBars).union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Vertical + WindowInsetsSides.End),
                    )
                    .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 24.dp + gamepadHintSpace()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                notes()
                QuickRow(quick)
                Facts(facts)
                details()
                Lines(lines)
            }
        }
    } else {
        Column(modifier.fillMaxSize().background(background).verticalScroll(scroll)) {
            Box(Modifier.fillMaxWidth().height(320.dp).onSizeChanged { onPictureHeight(it.height) }) {
                Box(Modifier.fillMaxSize().graphicsLayer { translationY = scroll.value * 0.4f }) { picture() }
                Shade(background, 0.45f)
                TopButtons(onBack, onFullscreen)
            }
            Column(
                Modifier
                    .offset(y = (-34).dp)
                    .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Heading(name, maker, small = false)
                MainButton(action, playFocus, onProgressPlaced)
                notes()
                QuickRow(quick)
                Facts(facts)
                details()
                Lines(lines)
            }
        }
    }
}

@Composable
private fun Shade(background: Color, from: Float) {
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.45f),
                0.24f to Color.Transparent,
                from to Color.Transparent,
                1f to background,
            ),
        ),
    )
}

@Composable
private fun TopButtons(onBack: () -> Unit, onFullscreen: (() -> Unit)?) {
    Row(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top + WindowInsetsSides.Start),
            )
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        val glass = Color(0xB3101A1D)
        OeziRoundButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onBack, container = glass, content = Color.White)
        if (onFullscreen != null) {
            OeziRoundButton(
                Icons.Rounded.Fullscreen, stringResource(R.string.library_store_media_fullscreen), onFullscreen,
                container = glass, content = Color.White,
            )
        }
    }
}

@Composable
private fun Heading(name: String, maker: String, small: Boolean) {
    Column {
        Text(
            text = name,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = if (small) 26.sp else 31.sp,
                lineHeight = if (small) 30.sp else 35.sp,
                letterSpacing = (-0.3).sp,
            ),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        if (maker.isNotBlank()) {
            Text(
                text = maker,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** Fills up from the left while a download runs, so the button shows how far it is. */
@Composable
private fun MainButton(
    action: OeziMainAction,
    focus: FocusRequester,
    onProgressPlaced: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val shape = PluviaTheme.shape(20.dp)
    val primary = MaterialTheme.colorScheme.primary
    val share by animateFloatAsState((action.progress ?: 1f).coerceIn(0f, 1f), label = "share")
    val onButton = if (action.progress == null) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(60.dp)
                .scale(if (pressed) 0.985f else 1f)
                .clip(shape)
                .background(if (action.progress == null) primary.copy(alpha = if (action.enabled) 1f else 0.35f) else PluviaTheme.colors.surfaceElevated)
                .focusRing(source, shape)
                .focusRequester(focus)
                .selectable(
                    selected = false,
                    enabled = action.enabled,
                    role = Role.Button,
                    interactionSource = source,
                    indication = null,
                    onClick = action.onClick,
                )
                .onGloballyPositioned { if (action.progress != null) onProgressPlaced(it.boundsInRoot()) },
            contentAlignment = Alignment.Center,
        ) {
            if (action.progress != null) {
                Box(
                    Modifier.align(Alignment.CenterStart).fillMaxHeight().fillMaxWidth(share)
                        .background(primary.copy(alpha = if (action.running) 0.42f else 0.22f)),
                )
            }
            Row(
                Modifier.padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = when {
                        action.running -> Icons.Rounded.Pause
                        action.installed -> Icons.Rounded.PlayArrow
                        else -> Icons.Rounded.Download
                    },
                    contentDescription = null,
                    tint = onButton,
                    modifier = Modifier.size(if (action.installed) 32.dp else 26.dp),
                )
                Text(
                    text = action.label,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 18.sp),
                    color = onButton,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (action.progress != null) {
                    Text(
                        text = stringResource(R.string.oezi_percent, (action.progress * 100).toInt().coerceIn(0, 100)),
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                        color = primary,
                    )
                }
            }
        }
        if (action.progress != null && (action.amount.isNotBlank() || action.timeLeft.isNotBlank())) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp, end = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(action.amount, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Text(action.timeLeft, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun QuickRow(actions: List<OeziQuickAction>) {
    if (actions.isEmpty()) return
    Row(Modifier.fillMaxWidth().focusGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.forEach { action ->
            val source = remember { MutableInteractionSource() }
            val shape = PluviaTheme.shape(18.dp)
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = 72.dp)
                    .clip(shape)
                    .background(PluviaTheme.colors.surfacePanel)
                    .focusRing(source, shape, width = 3.dp)
                    .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = action.onClick)
                    .padding(horizontal = 4.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(action.icon, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp))
                Spacer(Modifier.height(6.dp))
                Text(
                    text = action.label,
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Two or three numbers side by side. */
@Composable
private fun Facts(facts: List<Pair<String, String>>) {
    if (facts.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        facts.forEach { (label, value) ->
            Column(Modifier.weight(1f)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 21.sp),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun Lines(lines: List<Pair<String, String>>) {
    if (lines.isEmpty()) return
    Column {
        OeziSectionTitle(stringResource(R.string.oezi_game_info), Modifier.padding(start = 2.dp, bottom = 8.dp))
        OeziPanel {
            lines.forEach { (label, value) ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(0.42f),
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.58f),
                    )
                }
            }
        }
    }
}

/**
 * Where a game lies, in words: the folders of the app read as "OeziPlay", the phone's storage and
 * a memory card by their names.
 */
internal fun oeziInstallPlace(path: String, packageName: String, phone: String, card: String): String {
    val parts = path.trim().trimEnd('/').split('/').filter { it.isNotEmpty() }
    if (parts.isEmpty()) return phone
    val app = parts.indexOf(packageName)
    val onCard = parts[0] == "storage" && parts.getOrNull(1) != "emulated" && parts.size > 1 && parts[1] != "self"
    val where = if (onCard) card else phone
    if (app >= 0) return listOf(where, "OeziPlay", parts.last()).distinct().joinToString(" › ")
    val rest = when {
        onCard -> parts.drop(2)
        parts[0] == "storage" -> parts.drop(3)
        parts[0] == "sdcard" -> parts.drop(1)
        else -> parts
    }
    return (listOf(where) + rest).joinToString(" › ")
}
