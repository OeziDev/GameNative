/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gamenative.R
import app.gamenative.data.LibraryItem
import app.gamenative.ui.component.focusRing
import app.gamenative.ui.theme.PluviaTheme

/** What the home page shows: the games on the phone, the last played one first. */
internal data class OeziHomeState(
    val games: List<LibraryItem>,
    val lastPlayed: Map<String, Long>,
    val librarySize: Int,
    val loading: Boolean,
    val signedIn: Boolean,
    val offline: Boolean,
    val refresh: Long = 0L,
)

@Composable
internal fun OeziHome(
    state: OeziHomeState,
    bottomSpace: Dp,
    onPlay: (LibraryItem) -> Unit,
    onOpen: (LibraryItem) -> Unit,
    onLibrary: () -> Unit,
    onSearch: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    firstFocus: FocusRequester = remember { FocusRequester() },
) {
    val first = state.games.firstOrNull()
    if (oeziLandscape) {
        Column(modifier.fillMaxSize().padding(start = 8.dp, end = 16.dp)) {
            HomeHeader(state.offline, onSearch)
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.weight(1.15f).fillMaxHeight().padding(bottom = bottomSpace)) {
                    if (first != null) {
                        ContinueCard(first, state, onPlay, onOpen, firstFocus, Modifier.fillMaxSize())
                    } else {
                        EmptyHome(state, onLibrary, onSignIn, firstFocus, Modifier.fillMaxSize())
                    }
                }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = bottomSpace),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) { installed(state, onPlay, onOpen, onLibrary) }
            }
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomSpace),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "header") { HomeHeader(state.offline, onSearch) }
            item(key = "continue") {
                if (first != null) {
                    ContinueCard(first, state, onPlay, onOpen, firstFocus, Modifier.fillMaxWidth().height(306.dp))
                } else {
                    EmptyHome(state, onLibrary, onSignIn, firstFocus, Modifier.fillMaxWidth())
                }
            }
            installed(state, onPlay, onOpen, onLibrary)
        }
    }
}

private fun LazyListScope.installed(
    state: OeziHomeState,
    onPlay: (LibraryItem) -> Unit,
    onOpen: (LibraryItem) -> Unit,
    onLibrary: () -> Unit,
) {
    val others = state.games.drop(1)
    if (others.isNotEmpty()) {
        item(key = "installed-title") {
            OeziSectionTitle(
                text = stringResource(R.string.oezi_home_installed),
                trailing = others.size.toString(),
                modifier = Modifier.padding(top = if (oeziLandscape) 2.dp else 18.dp, bottom = 4.dp, start = 2.dp),
            )
        }
        items(others, key = { it.appId }) { game ->
            val played = oeziLastPlayed(state.lastPlayed[game.appId] ?: 0L)
            OeziGameRow(
                item = game,
                onClick = { onOpen(game) },
                onPlay = { onPlay(game) },
                detail = played?.let { stringResource(R.string.oezi_last_played, it) } ?: oeziSize(LocalContext.current, game.sizeBytes),
                refresh = state.refresh,
            )
        }
    }
    if (state.librarySize > 0) {
        item(key = "library") { AllGamesRow(state.librarySize, onLibrary) }
    }
}

@Composable
private fun HomeHeader(offline: Boolean, onSearch: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = if (oeziLandscape) 8.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OeziBrandRow(markSize = 28.dp, fontSize = 22.sp, modifier = Modifier.padding(start = 2.dp))
        Spacer(Modifier.weight(1f))
        if (offline) {
            Icon(
                Icons.Rounded.CloudOff,
                stringResource(R.string.oezi_offline),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 12.dp).size(22.dp),
            )
        }
        OeziRoundButton(Icons.Rounded.Search, stringResource(R.string.search), onSearch)
    }
}

/** The last played game, large. The picture opens its page, the round button starts it. */
@Composable
private fun ContinueCard(
    game: LibraryItem,
    state: OeziHomeState,
    onPlay: (LibraryItem) -> Unit,
    onOpen: (LibraryItem) -> Unit,
    firstFocus: FocusRequester,
    modifier: Modifier,
) {
    val source = remember { MutableInteractionSource() }
    val shape = PluviaTheme.cardShape(28.dp)
    val played = oeziLastPlayed(state.lastPlayed[game.appId] ?: 0L)
    Box(
        modifier
            .clip(shape)
            .focusRing(source, shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button) { onOpen(game) },
    ) {
        OeziArt(game, OeziArtKind.SCENE, Modifier.fillMaxSize(), state.refresh, nameWhenMissing = false)
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.42f to Color(0x33060C0E),
                    1f to Color(0xF2060C0E),
                ),
            ),
        )
        Row(
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = game.name,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 30.sp,
                    ),
                    color = Color.White,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = played?.let { stringResource(R.string.oezi_last_played, it) } ?: stringResource(R.string.oezi_ready),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            OeziRoundButton(
                icon = Icons.Rounded.PlayArrow,
                description = stringResource(R.string.oezi_play_named, game.name),
                onClick = { onPlay(game) },
                size = 68.dp,
                filled = true,
                modifier = Modifier.focusRequester(firstFocus),
            )
        }
    }
}

@Composable
private fun EmptyHome(
    state: OeziHomeState,
    onLibrary: () -> Unit,
    onSignIn: () -> Unit,
    firstFocus: FocusRequester,
    modifier: Modifier,
) {
    val shape = PluviaTheme.cardShape(28.dp)
    Column(
        modifier.clip(shape).background(PluviaTheme.colors.surfacePanel).padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        OeziMark(size = 52.dp)
        Text(
            text = stringResource(
                when {
                    state.loading -> R.string.oezi_home_loading
                    state.signedIn -> R.string.oezi_home_empty_title
                    else -> R.string.oezi_home_signed_out_title
                },
            ),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 18.dp),
        )
        if (!state.loading) {
            Text(
                text = stringResource(if (state.signedIn) R.string.oezi_home_empty_text else R.string.oezi_home_signed_out_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp, bottom = 18.dp),
            )
            OeziPillButton(
                text = stringResource(if (state.signedIn) R.string.oezi_home_pick else R.string.steam_sign_in),
                onClick = if (state.signedIn) onLibrary else onSignIn,
                modifier = Modifier.focusRequester(firstFocus),
            )
        }
    }
}

@Composable
private fun AllGamesRow(count: Int, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val shape = PluviaTheme.shape(18.dp)
    Row(
        modifier = Modifier
            .padding(top = 6.dp)
            .fillMaxWidth()
            .clip(shape)
            .focusRing(source, shape, width = 3.dp)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = pluralStringResource(R.plurals.oezi_home_all_games, count, count),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        Box(Modifier.width(24.dp).height(24.dp).clip(CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
    }
}
