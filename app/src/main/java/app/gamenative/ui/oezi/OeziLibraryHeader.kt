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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gamenative.R
import app.gamenative.ui.component.focusRing
import app.gamenative.ui.enums.LibraryTab
import app.gamenative.ui.theme.PluviaTheme

/** Title, search and store choice above the games. */
@Composable
internal fun OeziLibraryHeader(
    tabs: List<LibraryTab>,
    counts: Map<LibraryTab, Int>,
    current: LibraryTab,
    onTab: (LibraryTab) -> Unit,
    shown: Int,
    searching: Boolean,
    query: String,
    onSearching: (Boolean) -> Unit,
    onQuery: (String) -> Unit,
    onFilter: () -> Unit,
    onAdd: () -> Unit,
    onDown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val filter = @Composable { OeziRoundButton(Icons.Rounded.Tune, stringResource(R.string.oezi_library_filter), onFilter) }
    val add = @Composable { OeziRoundButton(Icons.Rounded.Add, stringResource(R.string.oezi_library_add), onAdd) }
    if (oeziLandscape) {
        Row(
            modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SearchField(searching, query, onSearching, onQuery, onDown, Modifier.width(if (searching) 340.dp else 230.dp))
            StoreChips(tabs, counts, current, onTab, Modifier.weight(1f))
            filter()
            add()
        }
    } else {
        Column(modifier.fillMaxWidth().padding(top = 10.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f).padding(start = 2.dp)) {
                    Text(
                        text = stringResource(R.string.oezi_nav_library),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 32.sp),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = pluralStringResource(R.plurals.oezi_library_count, shown, shown),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                add()
                filter()
            }
            SearchField(
                searching, query, onSearching, onQuery, onDown,
                Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).fillMaxWidth(),
            )
            StoreChips(tabs, counts, current, onTab, Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp), edge = 16)
        }
    }
}

@Composable
private fun SearchField(
    searching: Boolean,
    query: String,
    onSearching: (Boolean) -> Unit,
    onQuery: (String) -> Unit,
    onDown: () -> Unit,
    modifier: Modifier,
) {
    val source = remember { MutableInteractionSource() }
    val shape = PluviaTheme.shape(16.dp)
    val keyboard = LocalSoftwareKeyboardController.current
    val field = remember { FocusRequester() }
    var text by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    if (text.text != query) text = TextFieldValue(query, TextRange(query.length))
    LaunchedEffect(searching) {
        if (searching) {
            runCatching { field.requestFocus() }
            keyboard?.show()
        }
    }
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(PluviaTheme.colors.surfaceElevated)
            .focusRing(source, shape, width = 3.dp)
            .then(
                if (searching) {
                    Modifier
                } else {
                    Modifier.clickable(interactionSource = source, indication = null, role = Role.Button) { onSearching(true) }
                },
            )
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (!searching || query.isEmpty()) {
                Text(
                    text = stringResource(R.string.oezi_search_hint),
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (searching) {
                BasicTextField(
                    value = text,
                    onValueChange = {
                        val changed = it.text != text.text
                        text = it
                        if (changed) onQuery(it.text)
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(field)
                        .onPreviewKeyEvent {
                            if (it.key == Key.DirectionDown && it.type == KeyEventType.KeyDown) {
                                keyboard?.hide()
                                onDown()
                                true
                            } else {
                                false
                            }
                        },
                )
            }
        }
        if (searching) {
            OeziRoundButton(
                icon = Icons.Rounded.Close,
                description = stringResource(R.string.library_search_close),
                onClick = {
                    keyboard?.hide()
                    onQuery("")
                    onSearching(false)
                },
                size = 40.dp,
            )
        }
    }
}

@Composable
private fun StoreChips(
    tabs: List<LibraryTab>,
    counts: Map<LibraryTab, Int>,
    current: LibraryTab,
    onTab: (LibraryTab) -> Unit,
    modifier: Modifier,
    edge: Int = 0,
) {
    val list = rememberLazyListState()
    LaunchedEffect(current, tabs) {
        val index = tabs.indexOf(current)
        if (index >= 0) list.animateScrollToItem((index - 1).coerceAtLeast(0))
    }
    LazyRow(
        modifier = modifier,
        state = list,
        contentPadding = PaddingValues(horizontal = edge.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(tabs, key = { it.name }) { tab -> StoreChip(tab, counts[tab] ?: 0, tab == current) { onTab(tab) } }
    }
}

@Composable
private fun StoreChip(tab: LibraryTab, count: Int, selected: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val shape = PluviaTheme.shape(12.dp)
    val container = if (selected) MaterialTheme.colorScheme.primary else PluviaTheme.colors.surfacePanel
    val content = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .height(38.dp)
            .clip(shape)
            .background(container)
            .focusRing(source, shape, width = 3.dp)
            .selectable(selected = selected, interactionSource = source, indication = null, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(tab.labelResId),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
            color = content,
            maxLines = 1,
        )
        if (count > 0) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
                color = content.copy(alpha = 0.7f),
            )
        }
    }
}

/** Said in the middle of the list when nothing fits the search or the filters. */
@Composable
internal fun OeziNothingFound(searching: Boolean, onClearFilters: (() -> Unit)?, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(if (searching) R.string.oezi_search_none else R.string.oezi_library_none),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (onClearFilters != null) {
            Spacer(Modifier.height(16.dp))
            OeziPillButton(stringResource(R.string.oezi_library_filter), onClearFilters, filled = false)
        }
    }
}
