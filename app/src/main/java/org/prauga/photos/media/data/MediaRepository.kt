// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.media.data

import android.content.IntentSender
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import org.prauga.photos.di.ApplicationScope
import org.prauga.photos.media.model.Album
import org.prauga.photos.media.model.AlbumLookup
import org.prauga.photos.media.model.CaptureDetails
import org.prauga.photos.media.model.MediaItem

@Singleton
class MediaRepository
@Inject
constructor(
    private val source: MediaSource,
    private val exif: CaptureDetailsSource,
    @ApplicationScope scope: CoroutineScope,
) {

    private val canRead = MutableStateFlow(false)
    private val reloads = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** The library, oldest first; null until read, or while the app may not read it. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val media: StateFlow<List<MediaItem>?> =
        canRead
            .flatMapLatest { if (it) library() else flowOf(null) }
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val folders: StateFlow<List<Album>> =
        media
            .map { folderAlbums(it.orEmpty()) }
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val mediaTypes: StateFlow<List<Album>> =
        media
            .map { mediaTypeAlbums(it.orEmpty()) }
            .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    fun setCanRead(value: Boolean) {
        canRead.value = value
    }

    /** Reads the library again: granting more photos under partial access notifies no observer. */
    fun reload() {
        reloads.tryEmit(Unit)
    }

    /** Found straight from [media], so it never reads a grouping that lags behind the library. */
    fun album(id: String): Flow<AlbumLookup> =
        media
            .map { items ->
                when (items) {
                    null -> AlbumLookup.Loading
                    else -> albumOf(items, id)?.let(AlbumLookup::Found) ?: AlbumLookup.Missing
                }
            }
            .distinctUntilChanged()

    suspend fun favoriteRequest(items: List<MediaItem>, favorite: Boolean): IntentSender? =
        source.favoriteRequest(items.map { it.uri }, favorite)

    suspend fun deleteRequest(items: List<MediaItem>): IntentSender? =
        source.deleteRequest(items.map { it.uri })

    suspend fun captureDetails(item: MediaItem): CaptureDetails? =
        if (item.isVideo) null else exif.read(item.uri)

    @OptIn(FlowPreview::class)
    private fun library(): Flow<List<MediaItem>> =
        merge(flowOf(Unit), reloads, source.changes().debounce(CHANGE_DEBOUNCE_MS)).conflate().map {
            source.query()
        }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val CHANGE_DEBOUNCE_MS = 250L
    }
}
