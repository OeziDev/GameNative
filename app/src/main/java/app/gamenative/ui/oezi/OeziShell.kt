/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gamenative.R
import app.gamenative.data.LibraryItem
import app.gamenative.ui.component.focusRing
import app.gamenative.ui.theme.PluviaTheme
import app.gamenative.ui.util.gamepadHintSpace

/** The places the bar leads to. Downloads open on a screen of their own. */
internal enum class OeziPlace { HOME, LIBRARY, YOU }

internal val oeziLandscape: Boolean
    @Composable get() = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

private val BarHeight = 66.dp
private val RailWidth = 84.dp

/**
 * The frame around home, library and profile: a bar at the bottom when the phone is upright, a
 * rail at the left when it lies on its side. The large Ö starts the game played last.
 */
@Composable
internal fun OeziShell(
    place: OeziPlace,
    onPlace: (OeziPlace) -> Unit,
    onDownloads: () -> Unit,
    lastGame: LibraryItem?,
    onContinue: (LibraryItem) -> Unit,
    modifier: Modifier = Modifier,
    barModifier: Modifier = Modifier,
    content: @Composable BoxScope.(bottomSpace: Dp) -> Unit,
) {
    val systemBottom = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()
    if (oeziLandscape) {
        Row(modifier.fillMaxSize()) {
            Column(
                modifier = barModifier
                    .fillMaxHeight()
                    .width(RailWidth)
                    .focusGroup()
                    .padding(top = 10.dp, bottom = 10.dp + systemBottom + gamepadHintSpace()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly,
            ) {
                Slots(place, onPlace, onDownloads, lastGame, onContinue, Modifier.fillMaxWidth())
            }
            Box(Modifier.weight(1f).fillMaxHeight()) { content(systemBottom + 12.dp + gamepadHintSpace()) }
        }
    } else {
        Box(modifier.fillMaxSize()) {
            content(BarHeight + systemBottom + 28.dp)
            val shape = RoundedCornerShape(topStart = PluviaTheme.radius(26.dp), topEnd = PluviaTheme.radius(26.dp))
            Box(barModifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .shadow(18.dp, shape)
                        .clip(shape)
                        .background(PluviaTheme.colors.surfaceElevated)
                        // Between the buttons a tap must not reach the game behind the bar
                        .pointerInput(Unit) { detectTapGestures {} }
                        .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                        .height(BarHeight),
                ) {}
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .focusGroup()
                        .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Slots(place, onPlace, onDownloads, lastGame, onContinue, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Slots(
    place: OeziPlace,
    onPlace: (OeziPlace) -> Unit,
    onDownloads: () -> Unit,
    lastGame: LibraryItem?,
    onContinue: (LibraryItem) -> Unit,
    slot: Modifier,
) {
    Slot(Icons.Rounded.Home, stringResource(R.string.oezi_nav_home), place == OeziPlace.HOME, { onPlace(OeziPlace.HOME) }, slot)
    Slot(
        Icons.Rounded.GridView, stringResource(R.string.oezi_nav_library), place == OeziPlace.LIBRARY,
        { onPlace(OeziPlace.LIBRARY) }, slot,
    )
    if (lastGame != null) {
        Box(slot, contentAlignment = Alignment.Center) { ContinueButton(lastGame, onContinue) }
    }
    Slot(Icons.Rounded.Download, stringResource(R.string.oezi_nav_downloads), false, onDownloads, slot)
    Slot(Icons.Rounded.Person, stringResource(R.string.oezi_nav_you), place == OeziPlace.YOU, { onPlace(OeziPlace.YOU) }, slot)
}

/** The mark itself as a button: one tap back into the last game. */
@Composable
private fun ContinueButton(game: LibraryItem, onContinue: (LibraryItem) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val description = stringResource(R.string.oezi_play_named, game.name)
    Box(
        modifier = Modifier
            .padding(bottom = if (oeziLandscape) 0.dp else 14.dp)
            .size(62.dp)
            .shadow(10.dp, CircleShape)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .focusRing(source, CircleShape, width = 3.dp)
            .clickable(interactionSource = source, indication = null, role = Role.Button) { onContinue(game) }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        OeziMark(
            size = 36.dp,
            ring = MaterialTheme.colorScheme.onPrimary,
            play = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.padding(bottom = 2.dp),
        )
    }
}

/** The two dots of the Ö sit above the place that is open. */
@Composable
private fun Slot(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val source = remember { MutableInteractionSource() }
    val shape = PluviaTheme.shape(16.dp)
    val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .height(if (oeziLandscape) 58.dp else BarHeight)
            .padding(horizontal = 2.dp, vertical = 3.dp)
            .clip(shape)
            .focusRing(source, shape, width = 2.dp)
            .selectable(selected = selected, interactionSource = source, indication = null, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(2) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(if (selected) color else Color.Transparent))
            }
        }
        Spacer(Modifier.height(2.dp))
        Icon(icon, null, tint = color, modifier = Modifier.size(25.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                lineHeight = 14.sp,
                letterSpacing = 0.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
