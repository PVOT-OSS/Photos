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

    /** The system's confirmation for marking [uris] favourites or not; null below Android 11. */
    suspend fun favoriteRequest(uris: List<String>, favorite: Boolean): IntentSender?

    /**
     * The system's confirmation for moving [uris] to the trash. Android 10 has neither trash nor
     * bulk requests: there what the app may delete is deleted outright, and the request asks for
     * the first item the user must allow, or is null when none needs it.
     */
    suspend fun deleteRequest(uris: List<String>): IntentSender?
}
