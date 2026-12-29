/*
 * OeziPlay
 * Copyright (C) 2026 OeziDev
 *
 * This file is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, version 3 or later.
 */
package app.gamenative.ui.oezi

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.gamenative.ui.component.focusRing
import app.gamenative.ui.theme.PluviaTheme

/** A page of a game's settings. [changed] marks values that are not saved yet. */
internal data class ConfigChip(val index: Int, val label: String, val icon: ImageVector, val enabled: Boolean, val changed: Boolean)

/** The pages of a game's settings side by side above their values, each with its name. */
@Composable
internal fun ConfigChips(
    tabs: List<ConfigChip>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    tabModifier: (Int) -> Modifier = { Modifier },
) {
    val list = rememberLazyListState()
    LaunchedEffect(selected) {
        val position = tabs.indexOfFirst { it.index == selected }
        if (position >= 0) list.animateScrollToItem((position - 1).coerceAtLeast(0))
    }
    LazyRow(
        modifier = modifier.fillMaxWidth().padding(bottom = 6.dp),
        state = list,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(tabs, key = { it.index }) { tab ->
            val on = tab.index == selected
            val source = remember { MutableInteractionSource() }
            val shape = PluviaTheme.shape(12.dp)
            val content = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            Row(
                modifier = tabModifier(tab.index)
                    .height(40.dp)
                    .clip(shape)
                    .background(if (on) MaterialTheme.colorScheme.primary else PluviaTheme.colors.surfacePanel)
                    .focusRing(source, shape, width = 3.dp)
                    .selectable(
                        selected = on, enabled = tab.enabled, interactionSource = source, indication = null, role = Role.Tab,
                        onClick = { onSelect(tab.index) },
                    )
                    .alpha(if (tab.enabled) 1f else 0.4f)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(tab.icon, null, tint = content, modifier = Modifier.size(19.dp))
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = content,
                    maxLines = 1,
                )
                if (tab.changed) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(if (on) content else PluviaTheme.colors.accentWarning))
                }
            }
        }
    }
}
