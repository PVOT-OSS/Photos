// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.album.ui

import android.content.IntentSender
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.prauga.photos.media.data.CaptureDetailsSource
import org.prauga.photos.media.data.MediaRepository
import org.prauga.photos.media.data.MediaSource
import org.prauga.photos.media.model.CaptureDetails
import org.prauga.photos.media.model.MediaItem

@OptIn(ExperimentalCoroutinesApi::class)
class AlbumViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    private class FakeSource(var items: List<MediaItem>) : MediaSource {
        override fun changes(): Flow<Unit> = emptyFlow()

        override suspend fun query(): List<MediaItem> = items

        override suspend fun favoriteRequest(uris: List<String>, favorite: Boolean): IntentSender? =
            null

        override suspend fun deleteRequest(uris: List<String>): IntentSender? = null
    }

    private object NoDetails : CaptureDetailsSource {
        override suspend fun read(uri: String): CaptureDetails? = null
    }

    private fun item(id: Long) =
        MediaItem(
            id = id,
            uri = "content://media/external/images/media/$id",
            isVideo = false,
            mimeType = "image/jpeg",
            date = id,
            dateModified = id,
            width = 4,
            height = 3,
            durationMs = 0,
            bucketId = 7,
            bucketName = "Trip",
            displayName = "$id.jpg",
            size = 1,
            isFavorite = false,
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun anAlbumWhoseLastItemIsDeletedIsReportedMissing() =
        runTest(dispatcher) {
            val source = FakeSource(listOf(item(1)))
            val repository = MediaRepository(source, NoDetails, backgroundScope)
            repository.setCanRead(true)
            val viewModel = AlbumViewModel("bucket:7", repository)
            backgroundScope.launch { viewModel.uiState.collect {} }
            advanceUntilIdle()
            assertEquals("Trip", viewModel.uiState.value.album?.name)
            assertFalse(viewModel.uiState.value.missing)

            source.items = emptyList()
            repository.reload()
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.missing)
        }
}
