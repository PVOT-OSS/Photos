// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.viewer.ui

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import org.prauga.photos.media.model.CaptureDetails
import org.prauga.photos.media.model.MediaItem

@Immutable
data class ViewerUiState(
    val items: ImmutableList<MediaItem> = persistentListOf(),
    val loaded: Boolean = false,
    /** Keyed by item id; an id mapped to null was read and has no details. */
    val details: ImmutableMap<Long, CaptureDetails?> = persistentMapOf(),
)
