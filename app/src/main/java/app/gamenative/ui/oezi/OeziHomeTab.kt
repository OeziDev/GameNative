/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gamenative.R
import app.gamenative.ui.component.PerformanceQuickMenuState
import app.gamenative.ui.component.QuickMenuAction
import app.gamenative.ui.component.focusRing
import app.gamenative.ui.theme.PluviaTheme
import com.winlator.widget.InputControlsView
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Gyro aiming as the home tab needs it; null where the game has no container. */
internal class OeziGyro(val available: Boolean, val enabled: Boolean, val onToggle: () -> Unit)

private val OeziGameMode.icon: ImageVector
    get() = when (this) {
        OeziGameMode.COOL -> Icons.Filled.AcUnit
        OeziGameMode.BALANCED -> Icons.Filled.Balance
        OeziGameMode.SMOOTH -> Icons.Filled.Speed
        OeziGameMode.MAX -> Icons.Filled.RocketLaunch
    }

private val OeziControlStyle.icon: ImageVector
    get() = when (this) {
        OeziControlStyle.GAMEPAD -> Icons.Filled.SportsEsports
        OeziControlStyle.SHOOTER -> Icons.Filled.GpsFixed
        OeziControlStyle.TOUCH -> Icons.Filled.TouchApp
        OeziControlStyle.HIDDEN -> Icons.Filled.VisibilityOff
    }

/**
 * First page of the in-game menu: everything a player changes mid-game, without a second tap.
 * On a phone in landscape the first three groups fit without scrolling.
 */
@Composable
internal fun OeziHomeTab(
    performance: PerformanceQuickMenuState,
    activeToggleIds: Set<Int>,
    gyro: OeziGyro?,
    onOpenProfiles: () -> Unit,
    onItemSelected: (Int) -> Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    val scope = rememberCoroutineScope()
    val status by rememberOeziStatus(active = true)
    val mode = OeziGameMode.matching(performance.fpsLimiterEnabled, performance.fpsLimiterTarget)
    val style = OeziControlStyle.from(activeToggleIds)

    fun select(target: OeziGameMode) {
        if (target.fps != null) {
            performance.onFpsLimiterChanged(target.fps)
            performance.onFpsLimiterEnabledChanged(true)
        } else {
            performance.onFpsLimiterEnabledChanged(false)
        }
        scope.launch(Dispatchers.IO) { applyPowerCeilings(target) }
    }

    BoxWithConstraints(modifier = modifier) {
        val wide = maxWidth >= 400.dp
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .focusGroup()
                .padding(horizontal = 8.dp),
        ) {
            if (status.isHot && mode != OeziGameMode.COOL) {
                Notice(
                    icon = Icons.Filled.DeviceThermostat,
                    tint = PluviaTheme.colors.accentWarning,
                    text = stringResource(R.string.oezi_heat_notice),
                    onClick = { select(OeziGameMode.COOL) },
                )
            } else {
                LimitNotice(status, mode, if (performance.fpsLimiterEnabled) performance.fpsLimiterTarget else 0) { select(OeziGameMode.SMOOTH) }
            }

            GroupTitle(R.string.oezi_section_mode)
            Grid(items = OeziGameMode.entries, columns = if (wide) 4 else 2) { index, item ->
                ChoiceCell(
                    icon = item.icon,
                    title = stringResource(item.titleRes),
                    detail = item.fps?.let { stringResource(R.string.performance_hud_fps_limiter_value, it) }
                        ?: stringResource(R.string.oezi_mode_unlimited),
                    selected = item == mode,
                    onClick = { select(item) },
                    focusRequester = if (index == 0) focusRequester else null,
                )
            }

            GroupTitle(R.string.oezi_section_controls)
            Grid(items = OeziControlStyle.entries, columns = if (wide) 4 else 2) { _, item ->
                ChoiceCell(
                    icon = item.icon,
                    title = stringResource(item.titleRes),
                    detail = stringResource(item.hintRes),
                    selected = item == style,
                    onClick = { if (item != style) applyControlStyle(item, activeToggleIds, onItemSelected) },
                )
            }

            GroupTitle(R.string.oezi_section_quick)
            val tiles = buildList {
                add(Tile(Icons.Filled.Keyboard, R.string.keyboard) { if (onItemSelected(QuickMenuAction.KEYBOARD)) onDismiss() })
                add(
                    Tile(Icons.Filled.Bolt, R.string.oezi_short_trainer) {
                        OeziTrainer.toggle()
                        onDismiss()
                    },
                )
                add(
                    Tile(Icons.Filled.Home, R.string.oezi_nav_home) {
                        onDismiss()
                        OeziRunning.leave()
                    },
                )
                add(
                    Tile(Icons.Filled.Speed, R.string.oezi_tile_fps, on = performance.hudEnabled) {
                        onItemSelected(QuickMenuAction.PERFORMANCE_HUD)
                    },
                )
                add(Tile(Icons.Filled.Edit, R.string.oezi_tile_edit) { if (onItemSelected(QuickMenuAction.EDIT_CONTROLS)) onDismiss() })
                add(Tile(Icons.Filled.DashboardCustomize, R.string.oezi_tile_layouts) { onOpenProfiles() })
                if (gyro != null && gyro.available) {
                    add(Tile(Icons.Filled.ScreenRotation, R.string.gyro_aiming, on = gyro.enabled) { gyro.onToggle() })
                }
                add(
                    Tile(Icons.Filled.Mouse, R.string.oezi_tile_right_click, on = OeziPrefs.holdRightClick) {
                        OeziPrefs.holdRightClick = !OeziPrefs.holdRightClick
                    },
                )
                add(
                    Tile(Icons.Filled.RadioButtonChecked, R.string.oezi_tile_menu_button, on = OeziPrefs.menuButton) {
                        OeziPrefs.menuButton = !OeziPrefs.menuButton
                    },
                )
            }
            Grid(items = tiles, columns = if (wide) 3 else 2) { _, tile -> TileCell(tile) }

            GroupTitle(R.string.oezi_behind_title)
            Grid(items = OeziPrefs.BEHIND_CHOICES, columns = 5) { _, fps ->
                TextCell(behindText(fps), selected = fps == OeziPrefs.behindFps) { OeziPrefs.behindFps = fps }
            }
            Text(
                text = stringResource(R.string.oezi_behind_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 2.dp, top = 5.dp),
            )

            GroupTitle(R.string.oezi_section_buttons)
            ButtonLook()

            if (performance.fpsLimiterEnabled) {
                GroupTitle(R.string.oezi_section_fine)
                FpsSlider(performance)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** Opacity and size act on the running overlay while dragging, and are saved on release. */
@Composable
private fun ButtonLook() {
    var opacity by remember { mutableFloatStateOf(OeziPrefs.controlOpacity.coerceIn(0.1f, 1f)) }
    var size by remember { mutableFloatStateOf(OeziPrefs.controlScale) }
    var glass by remember { mutableStateOf(OeziPrefs.glassControls) }

    LabeledSlider(
        title = stringResource(R.string.oezi_button_opacity),
        valueText = percent(opacity),
        value = opacity,
        range = 0.1f..1f,
        onChange = { value ->
            opacity = value
            OeziPrefs.onOverlay { it.setOverlayOpacity(value) }
        },
        onDone = { OeziPrefs.controlOpacity = opacity },
    )
    LabeledSlider(
        title = stringResource(R.string.oezi_button_size),
        valueText = percent(size),
        value = size,
        range = InputControlsView.MIN_CONTROL_SCALE..InputControlsView.MAX_CONTROL_SCALE,
        onChange = { value ->
            size = value
            OeziPrefs.onOverlay { it.setControlScale(value) }
        },
        onDone = { OeziPrefs.controlScale = size },
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .toggleable(value = glass, role = Role.Switch) {
                glass = it
                OeziPrefs.glassControls = it
                InputControlsView.setOeziStyle(it)
                OeziPrefs.onOverlay { }
            },
    ) {
        Text(
            text = stringResource(R.string.oezi_button_glass),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = glass,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedTrackColor = OeziTurquoise, checkedThumbColor = Color(0xFF04211E)),
            modifier = Modifier.scale(0.85f),
        )
    }
}

@Composable
private fun percent(value: Float): String =
    stringResource(R.string.performance_hud_percentage_value, (value * 100).roundToInt())

/** The frame limit in steps of five. The game follows once the thumb is let go. */
@Composable
private fun FpsSlider(performance: PerformanceQuickMenuState) {
    val max = (performance.fpsLimiterMax / 5 * 5).coerceAtLeast(60)
    var dragged by remember(performance.fpsLimiterTarget) { mutableFloatStateOf(performance.fpsLimiterTarget.toFloat()) }
    val fps = (dragged / 5f).roundToInt() * 5
    LabeledSlider(
        title = stringResource(R.string.oezi_fps_limit),
        valueText = "$fps",
        value = dragged,
        range = 20f..max.toFloat(),
        onChange = { dragged = it },
        onDone = { performance.onFpsLimiterChanged(fps.coerceAtMost(performance.fpsLimiterMax)) },
    )
}

@Composable
private fun LabeledSlider(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    onDone: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(44.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(88.dp),
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            onValueChangeFinished = onDone,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = OeziTurquoise,
                activeTrackColor = OeziTurquoise,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
            modifier = Modifier.weight(1f),
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = OeziTurquoise,
            maxLines = 1,
            modifier = Modifier.padding(start = 10.dp).width(44.dp),
        )
    }
}

@Composable
private fun GroupTitle(textRes: Int) {
    Text(
        text = stringResource(textRes),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 2.dp, top = 8.dp, bottom = 5.dp),
    )
}

@Composable
private fun <T> Grid(
    items: List<T>,
    columns: Int,
    gap: Dp = 7.dp,
    cell: @Composable RowScope.(index: Int, item: T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        items.chunked(columns).forEachIndexed { row, rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(gap), modifier = Modifier.fillMaxWidth()) {
                rowItems.forEachIndexed { column, item -> cell(row * columns + column, item) }
                repeat(columns - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun cellColors(on: Boolean): Pair<Color, Color> = if (on) {
    OeziTurquoise.copy(alpha = 0.18f) to OeziTurquoise.copy(alpha = 0.9f)
} else {
    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f) to Color.Transparent
}

@Composable
private fun RowScope.ChoiceCell(
    icon: ImageVector,
    title: String,
    detail: String,
    selected: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    val shape = PluviaTheme.shape(14.dp)
    val interaction = remember { MutableInteractionSource() }
    val (fill, edge) = cellColors(selected)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 66.dp)
            .clip(shape)
            .background(fill)
            .border(1.5.dp, edge, shape)
            .focusRing(interaction, shape, width = 2.dp)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .selectable(selected = selected, interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 7.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) OeziTurquoise else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = title,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp),
        )
        Text(
            text = detail,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            color = if (selected) OeziTurquoise else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A quick action. [on] null means it has no on/off state. */
private class Tile(val icon: ImageVector, val labelRes: Int, val on: Boolean? = null, val onClick: () -> Unit)

/** One of several short choices next to each other. */
@Composable
private fun RowScope.TextCell(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = PluviaTheme.shape(14.dp)
    val interaction = remember { MutableInteractionSource() }
    val (fill, edge) = cellColors(selected)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(fill)
            .border(1.5.dp, edge, shape)
            .focusRing(interaction, shape, width = 2.dp)
            .selectable(selected = selected, interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) OeziTurquoise else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RowScope.TileCell(tile: Tile) {
    val shape = PluviaTheme.shape(14.dp)
    val interaction = remember { MutableInteractionSource() }
    val on = tile.on == true
    val (fill, edge) = cellColors(on)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 46.dp)
            .clip(shape)
            .background(fill)
            .border(1.5.dp, edge, shape)
            .focusRing(interaction, shape, width = 2.dp)
            .clickable(interactionSource = interaction, indication = null, onClick = tile.onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Icon(
            imageVector = tile.icon,
            contentDescription = null,
            tint = if (on) OeziTurquoise else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(19.dp),
        )
        Text(
            text = stringResource(tile.labelRes),
            fontSize = 13.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LimitNotice(status: OeziStatus, mode: OeziGameMode?, limit: Int, onFaster: () -> Unit) {
    val now = OeziSpeed.limit(status.fps, limit, status.thread, status.graphics)
        // Cool and a limit of the player's own are a choice, and a warm phone has no room
        .takeUnless { it == OeziSpeed.Limit.FRAME_LIMIT && (mode != OeziGameMode.BALANCED || status.isWarm) }
    var shown by remember { mutableStateOf<OeziSpeed.Limit?>(null) }
    // The numbers jump about: only what lasts is worth a line
    LaunchedEffect(now) {
        delay(2_500)
        shown = now
    }
    when (shown) {
        OeziSpeed.Limit.FRAME_LIMIT -> Notice(
            icon = Icons.Filled.Speed,
            tint = MaterialTheme.colorScheme.primary,
            text = stringResource(R.string.oezi_limit_frames, limit, OeziGameMode.SMOOTH.fps ?: 60),
            onClick = onFaster,
        )
        OeziSpeed.Limit.PROCESSOR -> Notice(Icons.Filled.Speed, PluviaTheme.colors.accentWarning, stringResource(R.string.oezi_limit_processor))
        OeziSpeed.Limit.GRAPHICS -> Notice(Icons.Filled.Speed, PluviaTheme.colors.accentWarning, stringResource(R.string.oezi_limit_graphics))
        null -> Unit
    }
}

@Composable
private fun Notice(icon: ImageVector, tint: Color, text: String, onClick: (() -> Unit)? = null) {
    val shape = PluviaTheme.shape(14.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .padding(bottom = 8.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(tint.copy(alpha = 0.14f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
