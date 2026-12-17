// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.common.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlin.math.max
import kotlin.math.min
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.prauga.photos.media.model.MediaItem

/**
 * Which items of a grid are selected. A drag from a long-pressed tile selects every item between it
 * and the finger, or deselects them when it started on a selected tile.
 */
@Stable
class SelectionState internal constructor(active: Boolean, selected: Set<Long>) {
    var active by mutableStateOf(active)
        private set

    var selected by mutableStateOf(selected)
        private set

    private var dragAnchor = NO_DRAG
    private var dragAdds = true
    private var beforeDrag = emptySet<Long>()

    fun toggleSelecting() {
        if (active) clear() else active = true
    }

    fun clear() {
        active = false
        selected = emptySet()
        dragAnchor = NO_DRAG
    }

    fun toggle(item: MediaItem) {
        active = true
        selected = if (item.id in selected) selected - item.id else selected + item.id
    }

    fun startDrag(index: Int, items: List<MediaItem>) {
        val item = items.getOrNull(index) ?: return
        active = true
        beforeDrag = selected
        dragAdds = item.id !in selected
        dragAnchor = index
        dragTo(index, items)
    }

    fun dragTo(index: Int, items: List<MediaItem>) {
        if (dragAnchor == NO_DRAG || index !in items.indices) return
        val range = items.subList(min(dragAnchor, index), max(dragAnchor, index) + 1).map { it.id }
        selected = if (dragAdds) beforeDrag + range else beforeDrag - range.toSet()
    }

    fun endDrag() {
        dragAnchor = NO_DRAG
    }

    /** Drops what is no longer among [items], such as photos deleted while selected. */
    fun retain(items: List<MediaItem>) {
        val ids = items.mapTo(HashSet()) { it.id }
        if (!ids.containsAll(selected)) selected = selected.filterTo(HashSet()) { it in ids }
    }

    fun selectedItems(items: List<MediaItem>): ImmutableList<MediaItem> =
        items.filter { it.id in selected }.toImmutableList()

    companion object {
        private const val NO_DRAG = -1

        val Saver: Saver<SelectionState, List<Long>> =
            Saver(
                save = { listOf(if (it.active) 1L else 0L) + it.selected },
                restore = { SelectionState(it.first() == 1L, it.drop(1).toSet()) },
            )
    }
}

@Composable
fun rememberSelectionState(): SelectionState =
    rememberSaveable(saver = SelectionState.Saver) { SelectionState(false, emptySet()) }
