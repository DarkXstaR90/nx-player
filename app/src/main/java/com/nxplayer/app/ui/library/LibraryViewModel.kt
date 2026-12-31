package com.nxplayer.app.ui.library

import android.content.IntentSender
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxplayer.app.data.datastore.UserPreferencesRepository
import com.nxplayer.app.data.repository.VideoRepository
import com.nxplayer.app.domain.model.PlaybackStateRecord
import com.nxplayer.app.domain.model.Playlist
import com.nxplayer.app.domain.model.SortOption
import com.nxplayer.app.domain.model.UserPreferences
import com.nxplayer.app.domain.model.VideoFolder
import com.nxplayer.app.domain.model.VideoItem
import com.nxplayer.app.domain.util.NaturalSortComparator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LibraryUiState(
    val videos: List<VideoItem> = emptyList(),
    val continueWatching: List<Pair<VideoItem, PlaybackStateRecord>> = emptyList(),
    val folders: List<VideoFolder> = emptyList(),
    val playbackStates: Map<Long, PlaybackStateRecord> = emptyMap(),
    val playlists: List<Playlist> = emptyList(),
    val searchQuery: String = "",
    val preferences: UserPreferences = UserPreferences(),
    val selectedIds: Set<Long> = emptySet(),
    val isLoading: Boolean = true
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: VideoRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedIds = MutableStateFlow<Set<Long>>(emptySet())

    val uiState: StateFlow<LibraryUiState> = combine(
        repository.observeVideos(),
        repository.observePlaybackStates(),
        repository.observeFolders(),
        repository.observePlaylists(),
        preferencesRepository.preferences,
        searchQuery,
        selectedIds
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        val allVideos = args[0] as List<VideoItem>
        @Suppress("UNCHECKED_CAST")
        val playbackStates = args[1] as Map<Long, PlaybackStateRecord>
        @Suppress("UNCHECKED_CAST")
        val folders = args[2] as List<VideoFolder>
        @Suppress("UNCHECKED_CAST")
        val playlists = args[3] as List<Playlist>
        val prefs = args[4] as UserPreferences
        val query = args[5] as String
        @Suppress("UNCHECKED_CAST")
        val selected = args[6] as Set<Long>

        val filtered = if (query.isBlank()) {
            allVideos
        } else {
            val q = query.trim().lowercase()
            allVideos.filter {
                it.title.lowercase().contains(q) ||
                    it.displayName.lowercase().contains(q) ||
                    it.folderName.lowercase().contains(q)
            }
        }

        val sorted = sortVideos(filtered, prefs.sortOption, prefs.sortAscending)

        val videoById = allVideos.associateBy { it.id }
        val continueList = playbackStates.values
            .filter { it.positionMs > 5_000L && it.progressFraction < 0.95f }
            .sortedByDescending { it.lastPlayedAt }
            .mapNotNull { record -> videoById[record.mediaId]?.let { it to record } }
            .take(12)

        LibraryUiState(
            videos = sorted,
            continueWatching = continueList,
            folders = folders,
            playbackStates = playbackStates,
            playlists = playlists,
            searchQuery = query,
            preferences = prefs,
            selectedIds = selected,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState()
    )

    fun videosForFolder(folderId: Long): List<VideoItem> {
        val state = uiState.value
        val list = state.videos.filter { it.folderId == folderId }
        return sortVideos(list, state.preferences.sortOption, state.preferences.sortAscending)
    }

    fun onSearchChange(query: String) {
        searchQuery.value = query
    }

    fun toggleGridLayout() {
        viewModelScope.launch {
            preferencesRepository.setGridLayout(!uiState.value.preferences.isGridLayout)
        }
    }

    fun setSort(option: SortOption) {
        viewModelScope.launch {
            val current = uiState.value.preferences
            val ascending = if (current.sortOption == option) !current.sortAscending else true
            preferencesRepository.setSortOption(option, ascending)
        }
    }

    fun toggleSelection(videoId: Long) {
        val current = selectedIds.value
        selectedIds.value = if (videoId in current) current - videoId else current + videoId
    }

    fun clearSelection() {
        selectedIds.value = emptySet()
    }

    fun createDeleteRequest(uris: List<Uri>): IntentSender? = repository.createDeleteRequest(uris)
    fun createRenameRequest(uri: Uri): IntentSender? = repository.createRenameRequest(uri)

    fun deleteLegacy(uris: List<Uri>) {
        viewModelScope.launch {
            repository.deleteLegacy(uris)
            clearSelection()
        }
    }

    fun renameVideo(uri: Uri, newName: String) {
        viewModelScope.launch {
            repository.renameVideo(uri, newName)
            clearSelection()
        }
    }

    fun addToPlaylist(playlistId: Long, mediaIds: List<Long>) {
        viewModelScope.launch {
            repository.addToPlaylist(playlistId, mediaIds)
            clearSelection()
        }
    }

    fun createPlaylistAndAdd(name: String, mediaIds: List<Long>) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repository.createPlaylist(name)
            repository.addToPlaylist(id, mediaIds)
            clearSelection()
        }
    }

    private fun sortVideos(
        list: List<VideoItem>,
        option: SortOption,
        ascending: Boolean
    ): List<VideoItem> {
        val comparator = when (option) {
            SortOption.NAME -> Comparator<VideoItem> { a, b ->
                NaturalSortComparator.compare(a.displayName, b.displayName)
            }
            SortOption.DATE -> compareBy<VideoItem> { it.dateAddedSec }
            SortOption.SIZE -> compareBy<VideoItem> { it.sizeBytes }
            SortOption.DURATION -> compareBy<VideoItem> { it.durationMs }
        }
        return if (ascending) list.sortedWith(comparator) else list.sortedWith(comparator.reversed())
    }
}
