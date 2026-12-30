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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gamenative.PluviaApp
import app.gamenative.R
import app.gamenative.data.SteamFriend
import app.gamenative.events.AndroidEvent
import app.gamenative.events.SteamEvent
import app.gamenative.service.SteamService
import app.gamenative.service.store.StoreAdapters
import app.gamenative.service.store.StoreGames
import app.gamenative.ui.component.RingTextButton
import app.gamenative.ui.component.focusRing
import app.gamenative.ui.screen.settings.ThemeManagerDialog
import app.gamenative.ui.theme.PluviaTheme
import app.gamenative.ui.theme.ThemedAlertDialog
import app.gamenative.ui.util.SteamIconImage
import app.gamenative.utils.LauncherOrientation
import app.gamenative.utils.getAvatarURL
import `in`.dragonbra.javasteam.enums.EPersonaState
import kotlinx.coroutines.launch

/** One store account: connected or not, and what a tap does. */
internal data class OeziStore(val name: String, val connected: Boolean, val onClick: () -> Unit)

/** The user's Steam profile as shown on the page. */
internal data class OeziProfile(val name: String?, val avatarUrl: String?, val state: EPersonaState, val signedIn: Boolean)

/** Profile, stores and settings of the app. */
@Composable
internal fun OeziYou(
    isOffline: Boolean,
    stores: List<OeziStore>,
    bottomSpace: Dp,
    onSettings: () -> Unit,
    onGoOnline: () -> Unit,
    onGoOffline: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var persona by remember { mutableStateOf<SteamFriend?>(null) }
    var themes by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        persona = SteamService.instance?.localPersona?.value
        if (SteamService.userSteamId != null) SteamService.requestUserPersona()
    }
    DisposableEffect(Unit) {
        val onPersona: (SteamEvent.PersonaStateReceived) -> Unit = { persona = it.persona }
        val onLoggedOut: (SteamEvent.LoggedOut) -> Unit = { persona = SteamFriend() }
        PluviaApp.events.on<SteamEvent.PersonaStateReceived, Unit>(onPersona)
        PluviaApp.events.on<SteamEvent.LoggedOut, Unit>(onLoggedOut)
        onDispose {
            PluviaApp.events.off<SteamEvent.PersonaStateReceived, Unit>(onPersona)
            PluviaApp.events.off<SteamEvent.LoggedOut, Unit>(onLoggedOut)
        }
    }

    // EA and Ubisoft come and go with their helper files
    val known by StoreGames.all.collectAsState()
    val more = remember(known) {
        StoreAdapters.all.mapNotNull { store ->
            val connected = store.isSignedIn(context)
            if (!connected && StoreGames.availability(context, store.source) == StoreGames.Availability.UNAVAILABLE) {
                null
            } else {
                OeziStore(store.displayName, connected) {
                    if (connected) scope.launch { StoreGames.signOut(context, store.source) } else StoreGames.startSignIn(context, store.source)
                }
            }
        }
    }

    if (themes) {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            ThemeManagerDialog(open = true, onDismiss = { themes = false })
        }
    }

    OeziYouPage(
        profile = OeziProfile(
            name = persona?.name?.takeIf { it.isNotBlank() },
            avatarUrl = persona?.avatarHash?.takeIf { it.isNotEmpty() }?.getAvatarURL(),
            state = persona?.state ?: EPersonaState.Online,
            signedIn = SteamService.isLoggedIn,
        ),
        isOffline = isOffline,
        stores = stores + more,
        bottomSpace = bottomSpace,
        onState = { state ->
            persona = persona?.copy(state = state)
            scope.launch { SteamService.setPersonaState(state) }
        },
        onSettings = onSettings,
        onThemes = { themes = true },
        onRotate = { PluviaApp.events.emit(AndroidEvent.RotateLauncherOrientation) },
        autoRotate = !LauncherOrientation.isConcrete(LauncherOrientation.stored()),
        onGoOnline = onGoOnline,
        onGoOffline = onGoOffline,
        onLogout = onLogout,
        modifier = modifier,
    )
}

@Composable
internal fun OeziYouPage(
    profile: OeziProfile,
    isOffline: Boolean,
    stores: List<OeziStore>,
    bottomSpace: Dp,
    onState: (EPersonaState) -> Unit,
    onSettings: () -> Unit,
    onThemes: () -> Unit,
    onRotate: () -> Unit,
    autoRotate: Boolean,
    onGoOnline: () -> Unit,
    onGoOffline: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    // Leaving an account takes a second tap, connecting one does not
    var leaving by remember { mutableStateOf<OeziStore?>(null) }
    leaving?.let { store ->
        ThemedAlertDialog(
            onDismissRequest = { leaving = null },
            title = { Text(stringResource(R.string.store_sign_out_of, store.name)) },
            confirmButton = {
                RingTextButton(
                    onClick = {
                        leaving = null
                        store.onClick()
                    },
                ) { Text(stringResource(R.string.oezi_store_leave)) }
            },
            dismissButton = { RingTextButton(onClick = { leaving = null }) { Text(stringResource(R.string.cancel)) } },
            containerColor = PluviaTheme.dialogContainerColor,
            titleContentColor = PluviaTheme.dialogTitleColor,
            textContentColor = PluviaTheme.dialogTextColor,
        )
    }
    val online = profile.signedIn && !isOffline

    val card = @Composable { ProfileCard(profile, online, onState, onGoOnline) }
    val accounts = @Composable {
        OeziSectionTitle(stringResource(R.string.oezi_you_stores), Modifier.padding(start = 2.dp, bottom = 8.dp))
        OeziPanel {
            stores.forEach { store ->
                YouRow(
                    text = store.name,
                    detail = stringResource(if (store.connected) R.string.oezi_store_connected else R.string.oezi_store_connect),
                    highlight = store.connected,
                    onClick = { if (store.connected) leaving = store else store.onClick() },
                )
            }
        }
    }
    val app = @Composable {
        OeziSectionTitle(stringResource(R.string.oezi_you_app), Modifier.padding(start = 2.dp, bottom = 8.dp))
        OeziPanel {
            YouRow(stringResource(R.string.settings_text), Icons.Rounded.Settings, onClick = onSettings, modifier = Modifier.focusRequester(first))
            YouRow(stringResource(R.string.themes_title), Icons.Rounded.Palette, onClick = onThemes)
            YouRow(
                text = stringResource(R.string.oezi_you_rotation),
                icon = Icons.Rounded.ScreenRotation,
                detail = stringResource(if (autoRotate) R.string.oezi_rotation_auto else R.string.oezi_rotation_fixed),
                highlight = autoRotate,
                onClick = onRotate,
            )
            OeziEngineRow()
            OeziBackgroundRows()
            if (online) {
                YouRow(stringResource(R.string.oezi_go_offline), Icons.Rounded.CloudOff, onClick = onGoOffline)
            } else if (profile.signedIn) {
                YouRow(stringResource(R.string.oezi_go_online), Icons.Rounded.Cloud, onClick = onGoOnline)
            }
            if (profile.signedIn) {
                YouRow(
                    stringResource(R.string.steam_sign_out), Icons.AutoMirrored.Rounded.Logout,
                    color = MaterialTheme.colorScheme.error,
                    onClick = { leaving = OeziStore("Steam", true, onLogout) },
                )
            }
        }
    }

    if (oeziLandscape) {
        Row(
            modifier.fillMaxSize().padding(start = 8.dp, end = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(top = 12.dp, bottom = bottomSpace)) {
                card()
                Spacer(Modifier.height(18.dp))
                accounts()
            }
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(top = 12.dp, bottom = bottomSpace)) {
                app()
            }
        }
    } else {
        Column(
            modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomSpace),
        ) {
            card()
            Spacer(Modifier.height(24.dp))
            app()
            Spacer(Modifier.height(24.dp))
            accounts()
        }
    }
}

@Composable
private fun ProfileCard(profile: OeziProfile, online: Boolean, onState: (EPersonaState) -> Unit, onGoOnline: () -> Unit) {
    val shape = PluviaTheme.shape(28.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(PluviaTheme.colors.surfacePanel).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                Modifier
                    .size(68.dp)
                    .border(3.dp, if (online) MaterialTheme.colorScheme.primary else PluviaTheme.colors.borderDefault, CircleShape)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(PluviaTheme.colors.surfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                if (profile.avatarUrl != null) {
                    SteamIconImage(size = 56.dp, image = { profile.avatarUrl })
                } else {
                    Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(30.dp))
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = profile.name ?: stringResource(if (profile.signedIn) R.string.default_user_name else R.string.oezi_you_guest),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, fontSize = 22.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        when {
                            !profile.signedIn -> R.string.oezi_you_signed_out
                            !online -> R.string.oezi_offline
                            else -> R.string.oezi_you_signed_in
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (online) {
            Row(
                Modifier.padding(top = 16.dp).fillMaxWidth().clip(PluviaTheme.shape(14.dp)).background(PluviaTheme.colors.surfaceElevated).padding(4.dp),
            ) {
                StatusChoice(R.string.status_online, profile.state != EPersonaState.Away && profile.state != EPersonaState.Invisible, Modifier.weight(1f)) {
                    onState(EPersonaState.Online)
                }
                StatusChoice(R.string.status_away, profile.state == EPersonaState.Away, Modifier.weight(1f)) { onState(EPersonaState.Away) }
                StatusChoice(R.string.status_invisible, profile.state == EPersonaState.Invisible, Modifier.weight(1f)) {
                    onState(EPersonaState.Invisible)
                }
            }
        } else if (!profile.signedIn) {
            OeziPillButton(stringResource(R.string.steam_sign_in), onGoOnline, Modifier.padding(top = 16.dp).fillMaxWidth())
        }
    }
}

@Composable
private fun StatusChoice(label: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val shape = PluviaTheme.shape(11.dp)
    Box(
        modifier
            .height(38.dp)
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .focusRing(source, shape, width = 2.dp)
            .selectable(selected = selected, interactionSource = source, indication = null, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.sp),
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A line of a panel. */
@Composable
internal fun YouRow(
    text: String,
    icon: ImageVector? = null,
    detail: String? = null,
    highlight: Boolean = false,
    color: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val shape = PluviaTheme.shape(14.dp)
    val alpha = if (enabled) 1f else 0.4f
    Row(
        modifier = modifier
            .padding(horizontal = 6.dp)
            .fillMaxWidth()
            .clip(shape)
            .focusRing(source, shape, width = 3.dp)
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = color.copy(alpha = 0.86f * alpha), modifier = Modifier.size(23.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.5.sp),
            color = color.copy(alpha = alpha),
            modifier = Modifier.weight(1f),
        )
        if (detail != null) {
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = (if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = alpha),
            )
        } else {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight, null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha), modifier = Modifier.size(22.dp),
            )
        }
    }
}
