// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.common.ui

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.prauga.photos.media.model.MediaItem

private val AutoScrollZone = 56.dp
private const val AUTO_SCROLL_FRAME_MS = 16L
private const val AUTO_SCROLL_SPEED = 0.25f

/**
 * Long-press a tile to select it, then drag to select every tile up to the finger; dragging near
 * the top or bottom of the grid, past [padding], scrolls it.
 */
internal fun Modifier.dragToSelect(
    grid: LazyGridState,
    items: () -> List<MediaItem>,
    selection: SelectionState?,
    padding: PaddingValues,
    onStart: () -> Unit,
): Modifier =
    if (selection == null) this else selectByDrag(grid, items, selection, padding, onStart)

private fun Modifier.selectByDrag(
    grid: LazyGridState,
    items: () -> List<MediaItem>,
    selection: SelectionState,
    padding: PaddingValues,
    onStart: () -> Unit,
): Modifier =
    pointerInput(selection, grid) {
        coroutineScope {
            var finger = Offset.Zero
            var speed = 0f
            var scrolling: Job? = null
            // Item offsets start after the top content padding, which viewportStartOffset negates.
            fun indexAt(point: Offset): Int? {
                val info = grid.layoutInfo
                val hit = (point + Offset(0f, info.viewportStartOffset.toFloat())).round()
                return info.visibleItemsInfo
                    .firstOrNull {
                        it.key != FOOTER_KEY && IntRect(it.offset, it.size).contains(hit)
                    }
                    ?.index
            }
            fun stop() {
                selection.endDrag()
                scrolling?.cancel()
                scrolling = null
            }
            detectDragGesturesAfterLongPress(
                onDragStart = { point ->
                    finger = point
                    indexAt(point)?.let {
                        selection.startDrag(it, items())
                        onStart()
                    }
                },
                onDragEnd = ::stop,
                onDragCancel = ::stop,
                onDrag = { change, _ ->
                    change.consume()
                    finger = change.position
                    indexAt(finger)?.let { selection.dragTo(it, items()) }
                    val zone = AutoScrollZone.toPx()
                    val top = padding.calculateTopPadding().toPx() + zone
                    val bottom = size.height - padding.calculateBottomPadding().toPx() - zone
                    speed =
                        when {
                            finger.y < top -> (finger.y - top) * AUTO_SCROLL_SPEED
                            finger.y > bottom -> (finger.y - bottom) * AUTO_SCROLL_SPEED
                            else -> 0f
                        }
                    if (speed != 0f && scrolling == null) {
                        scrolling = launch {
                            while (isActive && speed != 0f) {
                                grid.scrollBy(speed)
                                indexAt(finger)?.let { selection.dragTo(it, items()) }
                                delay(AUTO_SCROLL_FRAME_MS)
                            }
                            scrolling = null
                        }
                    }
                },
            )
        }
    }
