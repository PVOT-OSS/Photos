// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.media.data

import kotlinx.coroutines.flow.Flow
import org.prauga.photos.media.model.MediaItem

interface MediaSource {
    /** Emits when the media the app can see may have changed. */
    fun changes(): Flow<Unit>

    /** Every image and video the app may read, oldest first. */
    suspend fun query(): List<MediaItem>
}
