// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.media.data

import android.content.IntentSender
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.prauga.photos.media.model.AlbumLookup
import org.prauga.photos.media.model.CaptureDetails
import org.prauga.photos.media.model.MediaItem

@OptIn(ExperimentalCoroutinesApi::class)
class MediaRepositoryTest {

    private class FakeSource(var items: List<MediaItem>) : MediaSource {
        var queries = 0
        val deleted = mutableListOf<List<String>>()
        val favorited = mutableListOf<Pair<List<String>, Boolean>>()

        override fun changes(): Flow<Unit> = emptyFlow()

        override suspend fun query(): List<MediaItem> {
            queries++
            return items
        }

        override suspend fun favoriteRequest(uris: List<String>, favorite: Boolean): IntentSender? {
            favorited += uris to favorite
            return null
        }

        override suspend fun deleteRequest(uris: List<String>): IntentSender? {
            deleted += uris
            return null
        }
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
            bucketId = 1,
            bucketName = "Camera",
            displayName = "$id.jpg",
            size = 1,
            isFavorite = false,
        )

    private fun TestScope.repository(source: MediaSource) =
        MediaRepository(source, NoDetails, backgroundScope)

    @Test
    fun reloadReadsPhotosGrantedLaterUnderPartialAccess() =
        runTest(UnconfinedTestDispatcher()) {
            val source = FakeSource(emptyList())
            val repository = repository(source)
            backgroundScope.launch { repository.media.collect {} }
            repository.setCanRead(true)
            assertEquals(emptyList<MediaItem>(), repository.media.filterNotNull().first())

            source.items = listOf(item(1), item(2))
            repository.reload()
            advanceUntilIdle()

            assertEquals(listOf(item(1), item(2)), repository.media.value)
        }

    @Test
    fun nothingIsReadWithoutAccess() =
        runTest(UnconfinedTestDispatcher()) {
            val source = FakeSource(listOf(item(1)))
            val repository = repository(source)
            backgroundScope.launch { repository.media.collect {} }
            repository.reload()
            advanceUntilIdle()

            assertEquals(null, repository.media.value)
            assertEquals(0, source.queries)
        }

    @Test
    fun anAlbumGoesFromLoadingToFoundToMissingWhenItsLastItemGoes() =
        runTest(UnconfinedTestDispatcher()) {
            val source = FakeSource(listOf(item(1)))
            val repository = repository(source)
            val lookups = mutableListOf<AlbumLookup>()
            backgroundScope.launch { repository.album("bucket:1").collect { lookups += it } }
            assertEquals(listOf(AlbumLookup.Loading), lookups)

            repository.setCanRead(true)
            advanceUntilIdle()
            source.items = emptyList()
            repository.reload()
            advanceUntilIdle()

            assertEquals(AlbumLookup.Loading, lookups[0])
            assertEquals(listOf(item(1)), (lookups[1] as AlbumLookup.Found).album.items)
            assertEquals(AlbumLookup.Missing, lookups[2])
        }

    @Test
    fun aBulkRequestAsksForEveryItemAtOnce() =
        runTest(UnconfinedTestDispatcher()) {
            val source = FakeSource(emptyList())
            val repository = repository(source)
            val items = listOf(item(1), item(2), item(3))

            repository.deleteRequest(items)
            repository.favoriteRequest(items, favorite = true)

            assertEquals(listOf(items.map { it.uri }), source.deleted)
            assertEquals(listOf(items.map { it.uri } to true), source.favorited)
        }
}
