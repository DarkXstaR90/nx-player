package com.nxplayer.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nxplayer.app.data.datastore.UserPreferencesRepository
import com.nxplayer.app.data.repository.VideoRepository
import com.nxplayer.app.domain.model.AppThemeMode
import com.nxplayer.app.domain.model.GestureToggles
import com.nxplayer.app.domain.model.OrientationMode
import com.nxplayer.app.domain.model.SubtitleStyle
import com.nxplayer.app.domain.model.UserPreferences
import com.nxplayer.app.domain.model.VideoItem
import com.nxplayer.app.player.PlayerQueue
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val videoRepository: VideoRepository,
    private val playerQueue: PlayerQueue
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPreferences()
    )

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setOrientationMode(mode: OrientationMode) {
        viewModelScope.launch { preferencesRepository.setOrientationMode(mode) }
    }

    fun setSeekStepSeconds(seconds: Int) {
        viewModelScope.launch { preferencesRepository.setSeekStepSeconds(seconds) }
    }

    fun setAutoplayNext(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoplayNext(enabled) }
    }

    fun setBackgroundPlay(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setBackgroundPlay(enabled) }
    }

    fun updateGestures(toggles: GestureToggles) {
        viewModelScope.launch { preferencesRepository.updateGestures(toggles) }
    }

    fun updateSubtitleStyle(style: SubtitleStyle) {
        viewModelScope.launch { preferencesRepository.updateSubtitleStyle(style) }
    }

    fun clearHistory() {
        viewModelScope.launch { videoRepository.clearHistory() }
    }

    fun prepareQueue(startVideo: VideoItem, queue: List<VideoItem>) {
        playerQueue.setQueue(queue, startVideo.id)
    }
}
