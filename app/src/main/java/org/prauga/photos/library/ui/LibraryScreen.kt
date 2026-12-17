// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.library.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prauga.pvot.designsystem.components.list.PvotFastScrollSection
import com.prauga.pvot.designsystem.components.list.PvotFastScroller
import com.prauga.pvot.designsystem.motion.PvotDurations
import kotlinx.collections.immutable.ImmutableList
import org.prauga.photos.R
import org.prauga.photos.common.format.formatMonthYear
import org.prauga.photos.common.format.formatShortMonthYear
import org.prauga.photos.common.format.formatYear
import org.prauga.photos.common.ui.ConfirmationLauncher
import org.prauga.photos.common.ui.FOOTER_KEY
import org.prauga.photos.common.ui.GridCountFooter
import org.prauga.photos.common.ui.LargeTitleHeader
import org.prauga.photos.common.ui.MediaGrid
import org.prauga.photos.common.ui.SelectButton
import org.prauga.photos.common.ui.SelectionOverlay
import org.prauga.photos.common.ui.SelectionState
import org.prauga.photos.common.ui.TileRegistry
import org.prauga.photos.common.ui.largeTitleClearance
import org.prauga.photos.common.ui.rememberSelectionState
import org.prauga.photos.common.ui.scrolledUnderTop
import org.prauga.photos.common.ui.selectionTitle
import org.prauga.photos.common.ui.stableStatusBars
import org.prauga.photos.media.model.MediaItem

private val BottomGap = 8.dp

@Composable
fun LibraryScreen(
    bottomInset: Dp,
    mode: LibraryMode,
    onModeChange: (LibraryMode) -> Unit,
    gridState: LazyGridState,
    registry: TileRegistry,
    onOpen: (MediaItem) -> Unit,
    banner: @Composable () -> Unit,
    onSelectingChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ConfirmationLauncher(viewModel.effects)
    if (!state.loaded) return
    val selection = rememberSelectionState()
    Box(modifier.fillMaxSize()) {
        LibraryContent(
            state,
            bottomInset,
            mode,
            onModeChange,
            gridState,
            registry,
            onOpen,
            banner,
            selection,
        )
        if (mode == LibraryMode.All) {
            SelectionOverlay(
                selection = selection,
                items = state.items,
                onSelectingChange = onSelectingChange,
                onFavorite = { items, favorite ->
                    viewModel.onEvent(LibraryEvent.FavoriteRequested(items, favorite))
                },
                onDelete = { viewModel.onEvent(LibraryEvent.DeleteRequested(it)) },
            )
        }
    }
}

@Composable
private fun LibraryContent(
    state: LibraryUiState,
    bottomInset: Dp,
    mode: LibraryMode,
    onModeChange: (LibraryMode) -> Unit,
    gridState: LazyGridState,
    registry: TileRegistry,
    onOpen: (MediaItem) -> Unit,
    banner: @Composable () -> Unit,
    selection: SelectionState,
) {
    val context = LocalContext.current
    // Created once the library has loaded: far past the end, they open on the newest row.
    val months = rememberSaveable(saver = LazyGridState.Saver) { LazyGridState(Int.MAX_VALUE / 2) }
    val years = rememberSaveable(saver = LazyGridState.Saver) { LazyGridState(Int.MAX_VALUE / 2) }
    val items = state.items
    val subtitle by rememberTopMonth(items, gridState)
    val top =
        WindowInsets.stableStatusBars.asPaddingValues().calculateTopPadding() +
            largeTitleClearance()
    val padding = PaddingValues(top = top, bottom = bottomInset + BottomGap)

    Box(Modifier.fillMaxSize()) {
        Crossfade(
            targetState = mode,
            animationSpec = tween(PvotDurations.Short),
            label = "libraryMode",
        ) { shown ->
            when (shown) {
                LibraryMode.All ->
                    AllMedia(items, state.months, gridState, registry, onOpen, padding, selection)
                LibraryMode.Months ->
                    MediaGroupList(
                        groups = state.months,
                        state = months,
                        contentPadding = padding,
                        label = { formatMonthYear(context, it.start) },
                        onPick = {
                            gridState.requestScrollToItem(it.firstIndex)
                            onModeChange(LibraryMode.All)
                        },
                    )
                LibraryMode.Years ->
                    MediaGroupList(
                        groups = state.years,
                        state = years,
                        contentPadding = padding,
                        label = { formatYear(it.start) },
                        onPick = { year ->
                            val month = state.months.indexOfLast { it.firstIndex < year.endIndex }
                            if (month >= 0) months.requestScrollToItem(month)
                            onModeChange(LibraryMode.Months)
                        },
                    )
            }
        }
        if (items.isEmpty()) EmptyLibrary(Modifier.align(Alignment.Center))
        LibraryHeader(
            mode = mode,
            subtitle = subtitle,
            empty = items.isEmpty(),
            overMedia = gridState.scrolledUnderTop(),
            selection = selection,
            modifier = Modifier.align(Alignment.TopCenter),
        )
        BelowTitle(Modifier.align(Alignment.TopCenter)) { banner() }
    }
}

@Composable
private fun AllMedia(
    items: ImmutableList<MediaItem>,
    months: ImmutableList<MediaGroup>,
    gridState: LazyGridState,
    registry: TileRegistry,
    onOpen: (MediaItem) -> Unit,
    padding: PaddingValues,
    selection: SelectionState,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val sections =
        remember(months) {
            months.map {
                PvotFastScrollSection(formatShortMonthYear(context, it.start), it.firstIndex)
            }
        }
    Box(modifier.fillMaxSize()) {
        MediaGrid(
            items = items,
            state = gridState,
            registry = registry,
            onOpen = onOpen,
            contentPadding = padding,
            selection = selection,
            footer = if (items.isNotEmpty()) ({ GridCountFooter(items) }) else null,
        )
        PvotFastScroller(
            state = gridState,
            sections = sections,
            modifier =
                Modifier.align(Alignment.TopEnd)
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                    )
                    .padding(padding),
        )
    }
}

@Composable
private fun BelowTitle(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .windowInsetsPadding(WindowInsets.stableStatusBars)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(top = 96.dp)
    ) {
        content()
    }
}

@Composable
private fun EmptyLibrary(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.library_empty),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

/** The month of the first photo fully below the top edge, or of the first visible one. */
@Composable
private fun rememberTopMonth(
    items: ImmutableList<MediaItem>,
    gridState: LazyGridState,
): State<String> {
    val context = LocalContext.current
    return remember(items) {
        derivedStateOf {
            val index =
                gridState.layoutInfo.visibleItemsInfo
                    .firstOrNull { it.key != FOOTER_KEY && it.offset.y >= 0 }
                    ?.index ?: gridState.firstVisibleItemIndex
            items
                .getOrNull(index.coerceAtMost(items.lastIndex))
                ?.let { formatMonthYear(context, it.date) }
                .orEmpty()
        }
    }
}

@Composable
private fun LibraryHeader(
    mode: LibraryMode,
    subtitle: String,
    empty: Boolean,
    overMedia: Boolean,
    selection: SelectionState,
    modifier: Modifier = Modifier,
) {
    val all = mode == LibraryMode.All
    LargeTitleHeader(
        title =
            if (selection.active) selectionTitle(selection.selected.size)
            else stringResource(R.string.tab_library),
        subtitle = if (all && !selection.active) subtitle else "",
        overMedia = all && overMedia,
        modifier = modifier,
        action =
            if (all && !empty) {
                { SelectButton(selection.active, selection::toggleSelecting) }
            } else {
                null
            },
    )
}
