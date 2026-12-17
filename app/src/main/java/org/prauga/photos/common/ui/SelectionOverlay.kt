// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.common.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import org.prauga.photos.media.model.MediaItem

/**
 * The selection bar at the bottom of a grid screen. Back ends selecting, and [onSelectingChange]
 * tells the host, which hides its own bottom bars meanwhile.
 */
@Composable
fun BoxScope.SelectionOverlay(
    selection: SelectionState,
    items: ImmutableList<MediaItem>,
    onSelectingChange: (Boolean) -> Unit,
    onFavorite: (List<MediaItem>, Boolean) -> Unit,
    onDelete: (List<MediaItem>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnSelectingChange by rememberUpdatedState(onSelectingChange)
    LaunchedEffect(selection.active) { currentOnSelectingChange(selection.active) }
    DisposableEffect(Unit) { onDispose { currentOnSelectingChange(false) } }
    BackHandler(enabled = selection.active) { selection.clear() }
    val selected = selection.selectedItems(items)
    SelectionBar(
        selected = selected,
        onFavorite = { favorite ->
            onFavorite(selected, favorite)
            selection.clear()
        },
        onDelete = {
            onDelete(selected)
            selection.clear()
        },
        modifier =
            modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.stableNavigationBars)
                .padding(bottom = 16.dp),
    )
}
