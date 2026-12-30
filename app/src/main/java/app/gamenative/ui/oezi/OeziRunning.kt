/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import app.gamenative.PluviaApp
import app.gamenative.R
import app.gamenative.data.LibraryItem
import app.gamenative.events.SteamEvent
import app.gamenative.ui.model.LibraryViewModel
import app.gamenative.ui.screen.HomeScreen
import app.gamenative.ui.screen.PluviaScreen
import app.gamenative.ui.util.SnackbarManager
import app.gamenative.utils.ContainerUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The game that is open, and whether the player looks at the home page meanwhile. The game's screen stays
 * where it is under the home page: closing and opening it again would lose the picture.
 */
internal object OeziRunning {
    /** Id of the open game, empty when there is none. */
    var game by mutableStateOf("")
        private set

    var away by mutableStateOf(false)
        private set

    /** Another game was asked for while this one is open: shows the question whether to close it. */
    var asked by mutableStateOf(false)

    fun opened(appId: String) {
        game = appId
    }

    fun ended() {
        game = ""
        away = false
        asked = false
    }

    fun leave() {
        if (game.isEmpty()) return
        OeziKeyboard.close()
        OeziTrainer.close()
        PluviaApp.touchpadView?.releasePointerCapture()
        // The in-game menu stops the game while it is open; behind the home page it goes on, as behind other apps
        if (OeziPrefs.keepRunning) resume()
        PluviaApp.xServerView?.getxServer()?.setHidden(true)
        away = true
    }

    /** Back into the game, also when the in-game menu had stopped it. */
    fun back() {
        away = false
        asked = false
        PluviaApp.xServerView?.getxServer()?.setHidden(false)
        resume()
    }

    /** Lets a stopped game go on. */
    private fun resume() {
        if (!PluviaApp.isOverlayPaused) return
        PluviaApp.xEnvironment?.onResume()
        PluviaApp.isOverlayPaused = false
        PluviaApp.inputControlsView?.setGyroGameplayActive(true)
    }

    /** Whether the open game stands in the way of starting [wanted]. If it is the same one, this leads back to it. */
    fun takes(wanted: String): Boolean {
        if (game.isEmpty()) return false
        if (wanted == game) back() else asked = true
        return true
    }

    /** Ends the open game. Its screen goes with it, and the home page below that screen is what remains. */
    fun close() {
        asked = false
        // A stopped program cannot end itself
        if (PluviaApp.isOverlayPaused) PluviaApp.xEnvironment?.resumeGameProcesses()
        PluviaApp.isOverlayPaused = false
        PluviaApp.events.emit(SteamEvent.ForceCloseApp)
    }
}

/**
 * The home page over the open game. [home] owns the pages the player came from, so they are there at once.
 * What would take the game's screen away has to wait until the game is closed.
 */
@Composable
internal fun OeziHomeWhileRunning(
    home: ViewModelStoreOwner?,
    isOffline: Boolean,
    isSteamConnected: Boolean,
    settings: @Composable (onBack: () -> Unit) -> Unit,
) {
    if (OeziRunning.asked) CloseFirstDialog()
    if (!OeziRunning.away) return
    CompositionLocalProvider(LocalViewModelStoreOwner provides (home ?: checkNotNull(LocalViewModelStoreOwner.current))) {
        val library: LibraryViewModel = hiltViewModel()
        val state by library.state.collectAsStateWithLifecycle()
        var inSettings by rememberSaveable { mutableStateOf(false) }
        val context = LocalContext.current
        val closeFirst = { SnackbarManager.show(context.getString(R.string.oezi_running_close_first)) }
        OeziRunningFrame(
            name = runningName(),
            item = state.homeGames.firstOrNull { it.appId == OeziRunning.game },
            paused = PluviaApp.isOverlayPaused,
            onBack = OeziRunning::back,
            onClose = OeziRunning::close,
        ) {
            if (inSettings) {
                BackHandler { inSettings = false }
                settings { inSettings = false }
            } else {
                HomeScreen(
                    onChat = {},
                    onClickExit = OeziRunning::back,
                    onClickPlay = { appId, _ -> OeziRunning.takes(appId) },
                    onTestGraphics = { OeziRunning.takes(it) },
                    onPlayWithDiagnostics = { OeziRunning.takes(it) },
                    onAiDebugRun = { OeziRunning.takes(it) },
                    onLogout = closeFirst,
                    onNavigateRoute = { if (it == PluviaScreen.Settings.route) inSettings = true else closeFirst() },
                    onGoOnline = closeFirst,
                    isOffline = isOffline,
                    isSteamConnected = isSteamConnected,
                )
            }
        }
    }
}

@Composable
private fun runningName(): String {
    val game = OeziRunning.game
    return produceState("", game) {
        value = withContext(Dispatchers.IO) { runCatching { ContainerUtils.resolveGameName(game) }.getOrNull() }
            ?.takeIf { it != "Unknown" }.orEmpty()
    }.value.ifEmpty { stringResource(R.string.oezi_game_channel) }
}

/** [content] under a bar that says which game is open. A tap on the bar leads back to it. */
@Composable
internal fun OeziRunningFrame(
    name: String,
    item: LibraryItem?,
    paused: Boolean,
    onBack: () -> Unit,
    onClose: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            // Nothing here may click in the game underneath
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .height(54.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                .clickable(role = Role.Button, onClick = onBack)
                .padding(start = 8.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (item != null) {
                OeziArt(item, OeziArtKind.BANNER, Modifier.size(72.dp, 38.dp).clip(RoundedCornerShape(10.dp)), nameWhenMissing = false)
            } else {
                OeziMark(size = 32.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val dot = if (paused) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                    Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
                    Text(
                        text = stringResource(if (paused) R.string.oezi_running_paused else R.string.oezi_game_running),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            OeziExitGuard(ask = true, onExit = onClose) { ask ->
                OeziRoundButton(Icons.Rounded.Close, stringResource(R.string.oezi_game_close), ask, size = 40.dp)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}

/** Two games at once do not fit, so the open one has to go first. */
@Composable
private fun CloseFirstDialog() {
    AlertDialog(
        onDismissRequest = { OeziRunning.asked = false },
        title = { Text(stringResource(R.string.oezi_running_named, runningName())) },
        text = { Text(stringResource(R.string.oezi_running_other)) },
        confirmButton = {
            TextButton(onClick = OeziRunning::close) {
                Text(stringResource(R.string.oezi_game_close), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = OeziRunning::back) { Text(stringResource(R.string.oezi_exit_stay)) } },
    )
}
