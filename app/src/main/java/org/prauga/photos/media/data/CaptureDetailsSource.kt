// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.media.data

import org.prauga.photos.media.model.CaptureDetails

interface CaptureDetailsSource {
    /**
     * The camera settings stored in the image at [uri], or null when it has none or can't be read.
     */
    suspend fun read(uri: String): CaptureDetails?
}
