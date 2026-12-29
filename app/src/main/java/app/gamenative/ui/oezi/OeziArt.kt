/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import android.content.Context
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gamenative.R
import app.gamenative.data.GameSource
import app.gamenative.data.LibraryItem
import app.gamenative.ui.component.focusRing
import app.gamenative.ui.enums.PaneType
import app.gamenative.ui.screen.library.components.GridImageUrls
import app.gamenative.ui.screen.library.components.getGridImageUrl
import app.gamenative.ui.screen.library.components.rememberFavoriteCardIndicator
import app.gamenative.ui.screen.library.components.toggleFavorite
import app.gamenative.ui.theme.PluviaTheme
import com.skydoves.landscapist.ImageOptions
import com.skydoves.landscapist.coil.CoilImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Which picture of a game a place asks for. */
internal enum class OeziArtKind(val pane: PaneType) {
    /** The upright cover. */
    COVER(PaneType.GRID_CAPSULE),

    /** The wide store banner with the title on it. */
    BANNER(PaneType.GRID_HERO),

    /** The large scene without a title. */
    SCENE(PaneType.CAROUSEL),
}

/** A quiet two-tone fill that stays the same for a game, shown until its picture is there. */
private fun placeholder(name: String): Brush {
    val hue = Math.floorMod(name.hashCode(), 360).toFloat()
    return Brush.linearGradient(
        listOf(Color.hsl(hue, 0.32f, 0.34f), Color.hsl((hue + 38f) % 360f, 0.36f, 0.17f)),
    )
}

/** The picture of a game, or its name on a plain fill while there is none. */
@Composable
internal fun OeziArt(
    item: LibraryItem,
    kind: OeziArtKind,
    modifier: Modifier = Modifier,
    refresh: Long = 0L,
    nameWhenMissing: Boolean = true,
) {
    val context = LocalContext.current
    val urls: GridImageUrls? = if (item.gameSource == GameSource.CUSTOM_GAME) {
        // The pictures of an added game are looked up in its folder
        produceState<GridImageUrls?>(null, item.appId, kind, refresh) {
            value = withContext(Dispatchers.IO) { getGridImageUrl(context, item, kind.pane) }
        }.value
    } else {
        remember(item, kind) { getGridImageUrl(context, item, kind.pane) }
    }
    val choices = listOfNotNull(urls?.primary, urls?.fallback, item.headerImageUrl).filter { it.isNotBlank() }.distinct()
    Box(modifier.background(placeholder(item.name))) {
        if (choices.isEmpty()) {
            MissingArtName(item.name, kind, nameWhenMissing)
        } else {
            key(refresh) { Picture(choices, item.name, kind, nameWhenMissing) }
        }
    }
}

@Composable
private fun Picture(choices: List<String>, name: String, kind: OeziArtKind, nameWhenMissing: Boolean) {
    CoilImage(
        imageModel = { choices.first() },
        modifier = Modifier.fillMaxSize(),
        imageOptions = ImageOptions(contentScale = ContentScale.Crop, contentDescription = null),
        failure = {
            if (choices.size > 1) {
                Picture(choices.drop(1), name, kind, nameWhenMissing)
            } else {
                MissingArtName(name, kind, nameWhenMissing)
            }
        },
    )
}

@Composable
private fun MissingArtName(name: String, kind: OeziArtKind, show: Boolean) {
    if (!show) return
    Box(Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.BottomStart) {
        Text(
            text = name,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = if (kind == OeziArtKind.BANNER) 12.sp else 15.sp,
                lineHeight = if (kind == OeziArtKind.BANNER) 14.sp else 18.sp,
            ),
            color = Color.White.copy(alpha = 0.92f),
            maxLines = if (kind == OeziArtKind.BANNER) 2 else 4,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** "Yesterday", "3 days ago" in the language of the app; null for a game never started here. */
@Composable
internal fun oeziLastPlayed(millis: Long): String? = remember(millis) {
    if (millis <= 0L) {
        null
    } else {
        DateUtils.getRelativeTimeSpanString(millis, System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS).toString()
    }
}

internal fun oeziSize(context: Context, bytes: Long): String? = if (bytes > 0L) Formatter.formatShortFileSize(context, bytes) else null

/** Round button; [filled] is the one main action of a place, the rest stay quiet. */
@Composable
internal fun OeziRoundButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    filled: Boolean = false,
    enabled: Boolean = true,
    container: Color = if (filled) MaterialTheme.colorScheme.primary else PluviaTheme.colors.surfaceElevated,
    content: Color = if (filled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        modifier = modifier
            .size(size)
            .scale(if (pressed) 0.94f else 1f)
            .clip(CircleShape)
            .background(if (enabled) container else container.copy(alpha = 0.4f))
            .focusRing(source, CircleShape, width = 3.dp)
            .selectable(
                selected = false,
                enabled = enabled,
                role = Role.Button,
                interactionSource = source,
                indication = null,
                onClick = onClick,
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = content, modifier = Modifier.size(size * 0.52f))
    }
}

/** Main text button of a place. */
@Composable
internal fun OeziPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = true,
    enabled: Boolean = true,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val shape = PluviaTheme.shape(16.dp)
    val container = if (filled) MaterialTheme.colorScheme.primary else PluviaTheme.colors.surfaceElevated
    val content = if (filled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier
            .height(48.dp)
            .scale(if (pressed) 0.98f else 1f)
            .clip(shape)
            .background(if (enabled) container else container.copy(alpha = 0.4f))
            .focusRing(source, shape, width = 3.dp)
            .selectable(
                selected = false,
                enabled = enabled,
                role = Role.Button,
                interactionSource = source,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) Icon(icon, null, tint = content, modifier = Modifier.size(22.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A game in the library: picture on top, name and state below it. Holding it down marks a favorite. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun OeziGameTile(
    item: LibraryItem,
    wide: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    refresh: Long = 0L,
    onFocus: () -> Unit = {},
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val pressed by source.collectIsPressedAsState()
    LaunchedEffect(focused) { if (focused) onFocus() }
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val favorite = rememberFavoriteCardIndicator(appId = item.appId, isRecommended = item.isRecommended).isFavorite
    val shape = PluviaTheme.cardShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .scale(if (pressed) 0.97f else 1f)
            .then(modifier)
            .combinedClickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onLongClickLabel = stringResource(
                    if (favorite) R.string.favorite_remove_named else R.string.favorite_add_named,
                    item.name,
                ),
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    toggleFavorite(context, item.appId, item.name)
                },
                onClick = onClick,
            )
            .padding(bottom = 14.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(if (wide) 460f / 215f else 2f / 3f)
                .clip(shape)
                .focusRing(source, shape),
        ) {
            OeziArt(item, if (wide) OeziArtKind.BANNER else OeziArtKind.COVER, Modifier.fillMaxSize(), refresh)
            if (favorite) FavoriteMark(Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
        Text(
            text = item.name,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium, lineHeight = 17.sp),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp, start = 2.dp, end = 2.dp),
        )
        GameState(item, Modifier.padding(top = 2.dp, start = 2.dp, end = 2.dp))
    }
}

@Composable
private fun FavoriteMark(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(26.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.62f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Star, null, tint = PluviaTheme.colors.accentWarning, modifier = Modifier.size(18.dp))
    }
}

/** "On this phone", or how much there is to download. */
@Composable
internal fun GameState(item: LibraryItem, modifier: Modifier = Modifier, extra: String? = null) {
    val context = LocalContext.current
    val size = remember(item.sizeBytes) { oeziSize(context, item.sizeBytes) }
    val color = if (item.isInstalled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    val text = extra ?: if (item.isInstalled) stringResource(R.string.oezi_ready) else size ?: return
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 15.sp),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/** A game as a row. With [onPlay] the round button at its end starts it at once. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun OeziGameRow(
    item: LibraryItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onPlay: (() -> Unit)? = null,
    detail: String? = null,
    refresh: Long = 0L,
    onFocus: () -> Unit = {},
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    LaunchedEffect(focused) { if (focused) onFocus() }
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val shape: Shape = PluviaTheme.shape(18.dp)
    val favorite = rememberFavoriteCardIndicator(appId = item.appId, isRecommended = item.isRecommended).isFavorite
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PluviaTheme.colors.surfacePanel)
            .focusRing(source, shape, width = 3.dp)
            .combinedClickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    toggleFavorite(context, item.appId, item.name)
                },
                onClick = onClick,
            )
            .padding(PaddingValues(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 10.dp)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.width(112.dp).aspectRatio(460f / 215f).clip(PluviaTheme.shape(12.dp))) {
            OeziArt(item, OeziArtKind.BANNER, Modifier.fillMaxSize(), refresh, nameWhenMissing = false)
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 18.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (favorite) {
                    Icon(Icons.Rounded.Star, null, tint = PluviaTheme.colors.accentWarning, modifier = Modifier.size(16.dp))
                }
            }
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            } else {
                GameState(item, Modifier.padding(top = 2.dp))
            }
        }
        if (onPlay != null) {
            OeziRoundButton(
                icon = Icons.Rounded.PlayArrow,
                description = stringResource(R.string.oezi_play_named, item.name),
                onClick = onPlay,
                content = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** A block of rows on one surface. */
@Composable
internal fun OeziPanel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(PluviaTheme.radius(20.dp))
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PluviaTheme.colors.surfacePanel)
            .border(1.dp, PluviaTheme.colors.borderDefault.copy(alpha = 0.35f), shape)
            .padding(vertical = 6.dp),
    ) { content() }
}

@Composable
internal fun OeziSectionTitle(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 18.sp),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 1.dp),
            )
        }
    }
}
