// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.library.ui

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.prauga.photos.media.model.MediaItem

@Immutable
data class LibraryUiState(
    val items: ImmutableList<MediaItem> = persistentListOf(),
    val months: ImmutableList<MediaGroup> = persistentListOf(),
    val years: ImmutableList<MediaGroup> = persistentListOf(),
    val loaded: Boolean = false,
)
