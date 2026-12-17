// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.library.ui

import org.prauga.photos.media.model.MediaItem

sealed interface LibraryEvent {
    data class FavoriteRequested(val items: List<MediaItem>, val favorite: Boolean) : LibraryEvent

    data class DeleteRequested(val items: List<MediaItem>) : LibraryEvent
}
