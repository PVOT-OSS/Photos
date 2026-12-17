// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.common.ui

import android.content.IntentSender
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import org.prauga.photos.media.data.MediaRepository
import org.prauga.photos.media.model.MediaItem

/**
 * Favourite and delete for a view model: asks MediaStore and hands its confirmation to the screen.
 */
class MediaChangeRequests(
    private val repository: MediaRepository,
    private val scope: CoroutineScope,
) {
    private val channel = Channel<MediaEffect>(Channel.BUFFERED)
    val effects: Flow<MediaEffect> = channel.receiveAsFlow()

    fun favorite(items: List<MediaItem>, favorite: Boolean) {
        scope.launch { confirm(repository.favoriteRequest(items, favorite)) }
    }

    fun delete(items: List<MediaItem>) {
        scope.launch { confirm(repository.deleteRequest(items)) }
    }

    private suspend fun confirm(request: IntentSender?) {
        if (request != null) channel.send(MediaEffect.Confirm(request))
    }
}
