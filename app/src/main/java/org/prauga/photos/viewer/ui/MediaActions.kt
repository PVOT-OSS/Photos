// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.viewer.ui

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import org.prauga.photos.common.ui.shareMedia
import org.prauga.photos.media.model.MediaItem

@Stable
class MediaActions(
    private val context: Context,
    private val onFavorite: (MediaItem) -> Unit,
    private val onDelete: (MediaItem) -> Unit,
) {

    val canFavorite: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    fun share(item: MediaItem) = context.shareMedia(listOf(item))

    fun toggleFavorite(item: MediaItem) = onFavorite(item)

    fun delete(item: MediaItem) = onDelete(item)
}

@Composable
fun rememberMediaActions(
    onFavorite: (MediaItem) -> Unit,
    onDelete: (MediaItem) -> Unit,
): MediaActions {
    val context = LocalContext.current
    val currentOnFavorite by rememberUpdatedState(onFavorite)
    val currentOnDelete by rememberUpdatedState(onDelete)
    return remember(context) {
        MediaActions(context, { currentOnFavorite(it) }, { currentOnDelete(it) })
    }
}
