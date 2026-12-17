// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.media.data

import android.content.IntentSender
import kotlinx.coroutines.flow.Flow
import org.prauga.photos.media.model.MediaItem

interface MediaSource {
    /** Emits when the media the app can see may have changed. */
    fun changes(): Flow<Unit>

    /** Every image and video the app may read, oldest first. */
    suspend fun query(): List<MediaItem>

    /** The system's confirmation for marking [uri] a favourite or not; null below Android 11. */
    suspend fun favoriteRequest(uri: String, favorite: Boolean): IntentSender?

    /**
     * The system's confirmation for moving [uri] to the trash. Android 10 has no trash: there the
     * item is deleted outright, and the request is null unless the user must allow it.
     */
    suspend fun deleteRequest(uri: String): IntentSender?
}
