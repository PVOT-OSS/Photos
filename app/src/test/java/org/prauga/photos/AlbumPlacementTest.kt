// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumPlacementTest {

    @Test
    fun aNarrowWindowShowsTheAlbumFullScreenOverCollections() {
        val placement = albumPlacement("bucket:1", twoPane = false, onLibrary = false)
        assertEquals("bucket:1", placement.fullScreen)
        assertTrue(placement.shown("bucket:1"))
    }

    @Test
    fun aWideWindowKeepsTheAlbumInItsPaneBesideCollections() {
        val placement = albumPlacement("bucket:1", twoPane = true, onLibrary = false)
        assertTrue(placement.beside)
        assertNull(placement.fullScreen)
        assertTrue(placement.shown("bucket:1"))
    }

    @Test
    fun switchingToLibraryOnAWideWindowNeverShowsThePaneAlbumFullScreen() {
        val placement = albumPlacement("bucket:1", twoPane = true, onLibrary = true)
        assertNull(placement.fullScreen)
        assertFalse(placement.shown("bucket:1"))
    }

    @Test
    fun aPaneAlbumDoesNotCoverLibraryWhenTheWindowNarrows() {
        val placement = albumPlacement("bucket:1", twoPane = false, onLibrary = true)
        assertNull(placement.fullScreen)
        assertFalse(placement.shown("bucket:1"))
    }

    @Test
    fun noAlbumShowsNothing() {
        assertFalse(albumPlacement(null, twoPane = true, onLibrary = false).shown(null))
        assertFalse(albumPlacement(null, twoPane = false, onLibrary = false).shown(null))
    }
}
