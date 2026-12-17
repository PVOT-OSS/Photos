// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.common.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import org.prauga.photos.media.model.MediaItem

class MediaShareTest {

    private fun item(id: Long, mime: String, video: Boolean = mime.startsWith("video/")) =
        MediaItem(
            id = id,
            uri = "content://media/external/file/$id",
            isVideo = video,
            mimeType = mime,
            date = id,
            dateModified = id,
            width = 4,
            height = 3,
            durationMs = 0,
            bucketId = 1,
            bucketName = "Camera",
            displayName = "$id",
            size = 1,
            isFavorite = false,
        )

    @Test
    fun oneTypeIsSharedAsItself() {
        assertEquals(
            "image/jpeg",
            shareMimeType(listOf(item(1, "image/jpeg"), item(2, "image/jpeg"))),
        )
    }

    @Test
    fun mixedPhotosAreSharedAsImages() {
        assertEquals("image/*", shareMimeType(listOf(item(1, "image/jpeg"), item(2, "image/png"))))
    }

    @Test
    fun mixedVideosAreSharedAsVideos() {
        assertEquals("video/*", shareMimeType(listOf(item(1, "video/mp4"), item(2, "video/webm"))))
    }

    @Test
    fun photosAndVideosAreSharedAsAnything() {
        assertEquals("*/*", shareMimeType(listOf(item(1, "image/jpeg"), item(2, "video/mp4"))))
    }

    @Test
    fun anUnknownTypeFallsBackToTheKind() {
        assertEquals("image/*", shareMimeType(listOf(item(1, ""))))
    }
}
