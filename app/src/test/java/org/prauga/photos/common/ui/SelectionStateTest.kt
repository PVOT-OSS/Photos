// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.common.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.prauga.photos.media.model.MediaItem

class SelectionStateTest {

    private val items = (1L..10L).map(::item)

    private fun item(id: Long) =
        MediaItem(
            id = id,
            uri = "content://media/external/images/media/$id",
            isVideo = false,
            mimeType = "image/jpeg",
            date = id,
            dateModified = id,
            width = 4,
            height = 3,
            durationMs = 0,
            bucketId = 1,
            bucketName = "Camera",
            displayName = "$id.jpg",
            size = 1,
            isFavorite = false,
        )

    private fun selection() = SelectionState(false, emptySet())

    @Test
    fun aTapTogglesAnItem() {
        val selection = selection()
        selection.toggle(items[2])
        assertEquals(setOf(3L), selection.selected)
        assertTrue(selection.active)
        selection.toggle(items[2])
        assertEquals(emptySet<Long>(), selection.selected)
    }

    @Test
    fun dragForwardSelectsTheRange() {
        val selection = selection()
        selection.startDrag(2, items)
        selection.dragTo(5, items)
        assertEquals(setOf(3L, 4L, 5L, 6L), selection.selected)
    }

    @Test
    fun draggingBackShrinksTheRangeAndCanCrossTheAnchor() {
        val selection = selection()
        selection.startDrag(4, items)
        selection.dragTo(7, items)
        selection.dragTo(1, items)
        assertEquals(setOf(2L, 3L, 4L, 5L), selection.selected)
    }

    @Test
    fun aDragKeepsWhatWasSelectedBefore() {
        val selection = selection()
        selection.toggle(items[9])
        selection.startDrag(0, items)
        selection.dragTo(1, items)
        assertEquals(setOf(1L, 2L, 10L), selection.selected)
    }

    @Test
    fun aDragFromASelectedTileDeselects() {
        val selection = selection()
        selection.startDrag(0, items)
        selection.dragTo(5, items)
        selection.endDrag()
        selection.startDrag(2, items)
        selection.dragTo(4, items)
        assertEquals(setOf(1L, 2L, 6L), selection.selected)
    }

    @Test
    fun movingAfterTheDragEndedChangesNothing() {
        val selection = selection()
        selection.startDrag(0, items)
        selection.endDrag()
        selection.dragTo(5, items)
        assertEquals(setOf(1L), selection.selected)
    }

    @Test
    fun deletedItemsLeaveTheSelection() {
        val selection = selection()
        selection.startDrag(0, items)
        selection.dragTo(3, items)
        selection.retain(items.drop(2))
        assertEquals(setOf(3L, 4L), selection.selected)
    }

    @Test
    fun clearEndsSelecting() {
        val selection = selection()
        selection.toggle(items[0])
        selection.clear()
        assertFalse(selection.active)
        assertEquals(emptySet<Long>(), selection.selected)
    }
}
