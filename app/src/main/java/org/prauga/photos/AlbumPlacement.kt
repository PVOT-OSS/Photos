// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos

/** Where the open album shows: in the pane beside Collections, full screen, or not at all. */
internal data class AlbumPlacement(val beside: Boolean, val fullScreen: String?) {
    fun shown(albumId: String?): Boolean = fullScreen != null || beside && albumId != null
}

internal fun albumPlacement(
    albumId: String?,
    twoPane: Boolean,
    onLibrary: Boolean,
): AlbumPlacement =
    AlbumPlacement(
        // Side by side, an album lives in the pane beside Collections and never covers the tabs.
        // The Library tab leaves it there for when Collections is back.
        beside = twoPane && !onLibrary,
        // Full screen only where it was opened, Collections on a narrow window: a hidden pane
        // album must not cover Library when the window narrows.
        fullScreen = albumId.takeIf { !twoPane && !onLibrary },
    )
