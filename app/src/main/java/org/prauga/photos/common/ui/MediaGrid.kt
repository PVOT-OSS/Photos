// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.common.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import java.text.NumberFormat
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch
import org.prauga.photos.R
import org.prauga.photos.common.format.formatDuration
import org.prauga.photos.media.model.MediaItem

/**
 * Tile widths a pinch steps through, largest first: about 1, 3, 5 and 9 columns on a phone, more on
 * a tablet.
 */
private val TileSteps = listOf(360.dp, 120.dp, 72.dp, 40.dp)
private const val DEFAULT_TILE_STEP = 1
private const val LARGE_TILE_STEP = 0
private const val LAST_BADGE_STEP = 2
private const val PINCH_IN_THRESHOLD = 1.35f
private const val PINCH_OUT_THRESHOLD = 0.74f
private const val REVEAL_OFFSET_DIVISOR = 3
private const val SELECTED_SCALE = 0.86f

@Composable
fun MediaGrid(
    items: ImmutableList<MediaItem>,
    state: LazyGridState,
    registry: TileRegistry,
    onOpen: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    selection: SelectionState? = null,
    footer: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var step by rememberSaveable { mutableIntStateOf(DEFAULT_TILE_STEP) }
    RevealFromRegistry(registry, items, state)
    LaunchedEffect(items, selection) { selection?.retain(items) }
    val currentItems by rememberUpdatedState(items)

    LazyVerticalGrid(
        columns = remember(step) { TileWidthCells(TileSteps[step]) },
        state = state,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier =
            modifier
                .fillMaxSize()
                .pinchToStep(
                    step = { step },
                    lastStep = TileSteps.lastIndex,
                    onStep = { next ->
                        val anchor = state.firstVisibleItemIndex
                        step = next
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        scope.launch { state.scrollToItem(anchor) }
                    },
                )
                .dragToSelect(state, { currentItems }, selection, contentPadding) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                },
    ) {
        items(items, key = { it.id }, contentType = { "tile" }) { item ->
            MediaTile(
                item = item,
                hidden = registry.hiddenId == item.id,
                showBadges = step <= LAST_BADGE_STEP,
                selected = selection?.takeIf { it.active }?.let { item.id in it.selected },
                request =
                    remember(item.cacheKey, step == LARGE_TILE_STEP) {
                        thumbnailRequest(context, item, large = step == LARGE_TILE_STEP)
                    },
                modifier =
                    Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)
                        .onGloballyPositioned { registry.place(item.id, it.boundsInRoot()) }
                        .clickable {
                            if (selection?.active == true) selection.toggle(item) else onOpen(item)
                        },
            )
            DisposableEffect(item.id) { onDispose { registry.remove(item.id) } }
        }
        if (footer != null) {
            item(key = FOOTER_KEY, span = { GridItemSpan(maxLineSpan) }, contentType = FOOTER_KEY) {
                footer()
            }
        }
    }
}

const val FOOTER_KEY: String = "footer"

/** As many columns as fit with tiles at least [target] wide, and never fewer than one. */
private class TileWidthCells(private val target: Dp) : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val count = ((availableSize + spacing) / (target.roundToPx() + spacing)).coerceAtLeast(1)
        val cell = (availableSize - spacing * (count - 1)) / count
        val extra = availableSize - spacing * (count - 1) - cell * count
        return List(count) { if (it < extra) cell + 1 else cell }
    }

    override fun equals(other: Any?): Boolean = other is TileWidthCells && other.target == target

    override fun hashCode(): Int = target.hashCode()
}

private fun LazyGridState.isFullyVisible(index: Int): Boolean {
    val info = layoutInfo
    return info.visibleItemsInfo.any {
        it.index == index &&
            it.offset.y >= info.viewportStartOffset &&
            it.offset.y + it.size.height <= info.viewportEndOffset
    }
}

@Composable
private fun MediaTile(
    item: MediaItem,
    hidden: Boolean,
    showBadges: Boolean,
    request: ImageRequest,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
) {
    val overlay = colorResource(R.color.media_overlay_content)
    val badgeStyle =
        MaterialTheme.typography.labelMedium.copy(
            color = overlay,
            fontWeight = FontWeight.SemiBold,
            shadow = Shadow(colorResource(R.color.media_scrim).copy(alpha = 0.6f), blurRadius = 6f),
        )
    Box(
        modifier
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
    ) {
        AsyncImage(
            model = request,
            contentDescription = item.displayName,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier.fillMaxSize().graphicsLayer {
                    alpha = if (hidden) 0f else 1f
                    val scale = if (selected == true) SELECTED_SCALE else 1f
                    scaleX = scale
                    scaleY = scale
                },
        )
        if (selected != null)
            SelectionMark(selected, Modifier.align(Alignment.TopEnd).padding(6.dp))
        if (showBadges && !hidden) {
            if (item.isVideo) {
                Text(
                    text = formatDuration(item.durationMs),
                    style = badgeStyle,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                )
            }
            if (item.isFavorite) {
                Icon(
                    painter = painterResource(R.drawable.ic_heart_filled),
                    contentDescription = null,
                    tint = overlay,
                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).size(14.dp),
                )
            }
        }
    }
}

@Composable
fun GridCountFooter(items: ImmutableList<MediaItem>, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
        Text(
            text = mediaCountText(items),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun mediaCountText(items: ImmutableList<MediaItem>): String {
    val videos = items.count { it.isVideo }
    val photos = items.size - videos
    val format = NumberFormat.getIntegerInstance()
    val parts = buildList {
        if (photos > 0)
            add(pluralStringResource(R.plurals.photo_count, photos, format.format(photos)))
        if (videos > 0)
            add(pluralStringResource(R.plurals.video_count, videos, format.format(videos)))
    }
    return when (parts.size) {
        2 -> stringResource(R.string.count_pair, parts[0], parts[1])
        else -> parts.firstOrNull().orEmpty()
    }
}

/** Whether the grid has scrolled, so its photos are under a header drawn over its top padding. */
@Composable
fun LazyGridState.scrolledUnderTop(): Boolean {
    val scrolled by
        remember(this) {
            derivedStateOf { firstVisibleItemIndex > 0 || firstVisibleItemScrollOffset > 0 }
        }
    return scrolled
}

/** Lets [registry] scroll an item into view, so a closing viewer can land on its tile. */
@Composable
private fun RevealFromRegistry(
    registry: TileRegistry,
    items: ImmutableList<MediaItem>,
    state: LazyGridState,
) {
    val currentItems by rememberUpdatedState(items)

    SideEffect {
        registry.reveal = { item ->
            val index = currentItems.indexOfFirst { it.id == item.id }
            if (index >= 0 && !state.isFullyVisible(index)) {
                state.scrollToItem(
                    index,
                    -state.layoutInfo.viewportSize.height / REVEAL_OFFSET_DIVISOR,
                )
                withFrameNanos {}
            }
        }
    }
}

/** Pinching in moves to a lower step (bigger tiles), out to a higher one, a step per threshold. */
private fun Modifier.pinchToStep(step: () -> Int, lastStep: Int, onStep: (Int) -> Unit): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var zoom = 1f
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } >= 2) {
                    zoom *= event.calculateZoom()
                    event.changes.forEach { it.consume() }
                    val current = step()
                    val next =
                        when {
                            zoom > PINCH_IN_THRESHOLD && current > 0 -> current - 1
                            zoom < PINCH_OUT_THRESHOLD && current < lastStep -> current + 1
                            else -> current
                        }
                    if (next != current) {
                        zoom = 1f
                        onStep(next)
                    }
                }
            } while (event.changes.any { it.pressed })
        }
    }

@Composable
private fun SelectionMark(selected: Boolean, modifier: Modifier = Modifier) {
    val overlay = colorResource(R.color.media_overlay_content)
    if (selected) {
        Box(
            modifier.size(22.dp).background(overlay, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_circle_check_filled),
                contentDescription = stringResource(R.string.selected),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
        }
    } else {
        Box(
            modifier
                .size(22.dp)
                .background(colorResource(R.color.media_scrim).copy(alpha = 0.2f), CircleShape)
                .border(1.5.dp, overlay, CircleShape)
        )
    }
}
