/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideIn
import androidx.compose.animation.slideOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.gamenative.R
import app.gamenative.ui.theme.PluviaTheme

/**
 * A sheet over the page: it rises from the bottom when the phone is upright and floats at the
 * right when it lies on its side.
 */
@Composable
internal fun OeziSheet(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val landscape = oeziLandscape
    val height = LocalConfiguration.current.screenHeightDp.dp
    Box(modifier.fillMaxSize()) {
        AnimatedVisibility(isOpen, enter = fadeIn(tween(180)), exit = fadeOut(tween(140))) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .focusProperties { canFocus = false }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            )
        }
        val away: (IntSize) -> IntOffset = {
            if (landscape) IntOffset(it.width, 0) else IntOffset(0, it.height)
        }
        AnimatedVisibility(
            visible = isOpen,
            enter = slideIn(tween(260), away),
            exit = slideOut(tween(180), away),
            modifier = Modifier.align(if (landscape) Alignment.CenterEnd else Alignment.BottomCenter),
        ) {
            val shape = if (landscape) {
                RoundedCornerShape(PluviaTheme.radius(28.dp))
            } else {
                RoundedCornerShape(topStart = PluviaTheme.radius(28.dp), topEnd = PluviaTheme.radius(28.dp))
            }
            Column(
                modifier = if (landscape) {
                    Modifier.windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout)).padding(10.dp).fillMaxHeight().width(372.dp)
                } else {
                    Modifier.fillMaxWidth().heightIn(max = height * 0.86f)
                }
                    .shadow(24.dp, shape)
                    .clip(shape)
                    .background(PluviaTheme.colors.surfacePanel)
                    // A tap between the lines must not close the sheet
                    .pointerInput(Unit) { detectTapGestures {} }
                    .then(if (landscape) Modifier else Modifier.navigationBarsPadding()),
            ) {
                if (!landscape) {
                    Box(
                        Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp).size(width = 40.dp, height = 4.dp)
                            .clip(CircleShape).background(PluviaTheme.colors.borderDefault),
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = if (landscape) 14.dp else 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    OeziRoundButton(Icons.Rounded.Close, stringResource(R.string.options_panel_close), onDismiss, size = 40.dp)
                }
                content()
            }
        }
    }
}
