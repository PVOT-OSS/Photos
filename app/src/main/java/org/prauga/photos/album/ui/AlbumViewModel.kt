// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: Apache-2.0

package org.prauga.photos.album.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.prauga.photos.common.ui.MediaChangeRequests
import org.prauga.photos.common.ui.MediaEffect
import org.prauga.photos.common.ui.WhileUiSubscribed
import org.prauga.photos.media.data.MediaRepository
import org.prauga.photos.media.model.AlbumLookup

@HiltViewModel(assistedFactory = AlbumViewModel.Factory::class)
class AlbumViewModel
@AssistedInject
constructor(@Assisted albumId: String, repository: MediaRepository) : ViewModel() {

    val uiState: StateFlow<AlbumUiState> =
        repository
            .album(albumId)
            .map {
                when (it) {
                    AlbumLookup.Loading -> AlbumUiState()
                    AlbumLookup.Missing -> AlbumUiState(missing = true)
                    is AlbumLookup.Found -> AlbumUiState(it.album)
                }
            }
            .stateIn(viewModelScope, WhileUiSubscribed, AlbumUiState())

    private val changes = MediaChangeRequests(repository, viewModelScope)
    val effects: Flow<MediaEffect> = changes.effects

    fun onEvent(event: AlbumEvent) {
        when (event) {
            is AlbumEvent.FavoriteRequested -> changes.favorite(event.items, event.favorite)
            is AlbumEvent.DeleteRequested -> changes.delete(event.items)
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(albumId: String): AlbumViewModel
    }
}
