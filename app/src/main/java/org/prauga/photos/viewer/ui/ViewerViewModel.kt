// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.viewer.ui

import android.content.IntentSender
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.prauga.photos.common.ui.WhileUiSubscribed
import org.prauga.photos.media.data.MediaRepository
import org.prauga.photos.media.model.AlbumLookup
import org.prauga.photos.media.model.CaptureDetails
import org.prauga.photos.media.model.MediaItem

/** [source] is [LIBRARY_SOURCE] or an album id. */
@HiltViewModel(assistedFactory = ViewerViewModel.Factory::class)
class ViewerViewModel
@AssistedInject
constructor(@Assisted source: String, private val repository: MediaRepository) : ViewModel() {

    private val details = MutableStateFlow<PersistentMap<Long, CaptureDetails?>>(persistentMapOf())

    val uiState: StateFlow<ViewerUiState> =
        combine(
                if (source == LIBRARY_SOURCE) {
                    repository.media.map { it.orEmpty().toImmutableList() to (it != null) }
                } else {
                    repository.album(source).map {
                        when (it) {
                            AlbumLookup.Loading -> persistentListOf<MediaItem>() to false
                            AlbumLookup.Missing -> persistentListOf<MediaItem>() to true
                            is AlbumLookup.Found -> it.album.items to true
                        }
                    }
                },
                details,
            ) { (items, loaded), details ->
                ViewerUiState(items, loaded, details)
            }
            .stateIn(viewModelScope, WhileUiSubscribed, ViewerUiState())

    private val effectChannel = Channel<ViewerEffect>(Channel.BUFFERED)
    val effects: Flow<ViewerEffect> = effectChannel.receiveAsFlow()

    private suspend fun confirm(request: IntentSender?) {
        if (request != null) effectChannel.send(ViewerEffect.Confirm(request))
    }

    fun onEvent(event: ViewerEvent) {
        when (event) {
            is ViewerEvent.DetailsRequested -> {
                if (event.item.id in details.value) return
                viewModelScope.launch {
                    val read = repository.captureDetails(event.item)
                    details.update { it.put(event.item.id, read) }
                }
            }
            is ViewerEvent.FavoriteToggled ->
                viewModelScope.launch { confirm(repository.favoriteRequest(event.item)) }
            is ViewerEvent.DeleteRequested ->
                viewModelScope.launch { confirm(repository.deleteRequest(event.item)) }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(source: String): ViewerViewModel
    }

    companion object {
        const val LIBRARY_SOURCE: String = "library"
    }
}
