package com.nxplayer.app.ui.playlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxplayer.app.data.repository.VideoRepository
import com.nxplayer.app.domain.model.Playlist
import com.nxplayer.app.domain.model.VideoItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlaylistsViewModel @Inject constructor(
    private val repository: VideoRepository
) : ViewModel() {

    val playlists: StateFlow<List<Playlist>> = repository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun observePlaylistVideos(playlistId: Long): Flow<List<VideoItem>> =
        combine(
            repository.observePlaylistMediaIds(playlistId),
            repository.observeVideos()
        ) { ids, videos ->
            val byId = videos.associateBy { it.id }
            ids.mapNotNull { byId[it] }
        }

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repository.createPlaylist(name) }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch { repository.renamePlaylist(playlistId, newName) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { repository.deletePlaylist(playlistId) }
    }

    fun removeFromPlaylist(playlistId: Long, mediaId: Long) {
        viewModelScope.launch { repository.removeFromPlaylist(playlistId, mediaId) }
    }

    fun moveItem(playlistId: Long, currentList: List<VideoItem>, fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex || fromIndex !in currentList.indices || toIndex !in currentList.indices) return
        val mutable = currentList.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        viewModelScope.launch {
            repository.reorderPlaylist(playlistId, mutable.map { it.id })
        }
    }
}
