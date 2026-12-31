package com.nxplayer.app.player

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import com.nxplayer.app.data.datastore.UserPreferencesRepository
import com.nxplayer.app.data.repository.VideoRepository
import com.nxplayer.app.domain.model.AspectMode
import com.nxplayer.app.domain.model.ExternalSubtitleCue
import com.nxplayer.app.domain.model.PlaybackStateRecord
import com.nxplayer.app.domain.model.SubtitleStyle
import com.nxplayer.app.domain.model.TrackOption
import com.nxplayer.app.domain.model.UserPreferences
import com.nxplayer.app.domain.util.SubtitleParser
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class PlayerUiState(
    val title: String = "",
    val currentUri: Uri? = null,
    val mediaId: Long = -1L,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1.0f,
    val isTemp2x: Boolean = false,
    val aspectMode: AspectMode = AspectMode.FIT,
    val isLocked: Boolean = false,
    val isLooping: Boolean = false,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val showStartOverBanner: Boolean = false,
    val resumePositionMs: Long = 0L,
    val errorMessage: String? = null,
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList(),
    val externalSubCues: List<ExternalSubtitleCue> = emptyList(),
    val externalSubUri: Uri? = null,
    val externalSubName: String? = null,
    val externalSubBytes: ByteArray? = null,
    val activeExternalCueText: String? = null,
    val repeatAMs: Long? = null,
    val repeatBMs: Long? = null,
    val sleepTimerRemainingMs: Long? = null,
    val preferences: UserPreferences = UserPreferences(),
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val videoRotation: Int = 0
)

@HiltViewModel
class PlayerViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val queue: PlayerQueue,
    private val repository: VideoRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    var player: ExoPlayer? = null
        private set

    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var loadJob: Job? = null
    private var lastSavedSpeed: Float = 1.0f
    private var lastAudioTrackId: String? = null
    private var lastSubtitleTrackId: String? = null
    private var appliedSavedTracksForCurrent = false
    private var isInitialized = false

    init {
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                _uiState.update { state ->
                    val cue = SubtitleParser.findActiveCue(
                        state.externalSubCues,
                        state.positionMs,
                        prefs.subtitleStyle.delayMs
                    )
                    state.copy(
                        preferences = prefs,
                        activeExternalCueText = cue?.text
                    )
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    fun initializeIfNeeded(externalUri: Uri?) {
        if (isInitialized) return
        isInitialized = true

        if (externalUri != null) {
            queue.setSingleExternal(externalUri, queryDisplayName(externalUri) ?: "Video")
        }

        val renderersFactory = DefaultRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)

        val exo = ExoPlayer.Builder(context, renderersFactory)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()

        exo.addListener(playerListener)
        player = exo

        val entry = queue.current
        if (entry != null) {
            loadEntry(entry)
        } else {
            _uiState.update { it.copy(errorMessage = "No playable video selected.") }
        }
        startPositionTicker()
    }

    fun openExternalUri(uri: Uri) {
        queue.setSingleExternal(uri, queryDisplayName(uri) ?: "Video")
        queue.current?.let { loadEntry(it) }
    }

    fun retryPlayback() {
        val entry = queue.current ?: return
        loadEntry(entry)
    }

    private fun loadEntry(entry: QueueEntry) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val prefs = runCatching { preferencesRepository.preferences.first() }
                .getOrDefault(UserPreferences())
            val saved = runCatching { repository.getPlaybackState(entry.mediaId, entry.uri.toString()) }
                .getOrNull()
            val resumeMs = if (saved != null && saved.positionMs > 5_000L && saved.progressFraction < 0.95f) {
                saved.positionMs
            } else 0L
            val startSpeed = (saved?.speed ?: 1.0f).coerceIn(0.25f, 3.0f)
            lastSavedSpeed = startSpeed
            lastAudioTrackId = saved?.audioTrackId
            lastSubtitleTrackId = saved?.subtitleTrackId
            appliedSavedTracksForCurrent = false

            _uiState.update {
                it.copy(
                    title = entry.title,
                    currentUri = entry.uri,
                    mediaId = entry.mediaId,
                    errorMessage = null,
                    speed = startSpeed,
                    hasNext = queue.hasNext,
                    hasPrevious = queue.hasPrevious,
                    showStartOverBanner = resumeMs > 5_000L,
                    resumePositionMs = resumeMs,
                    externalSubCues = emptyList(),
                    externalSubUri = null,
                    externalSubName = null,
                    externalSubBytes = null,
                    activeExternalCueText = null,
                    repeatAMs = null,
                    repeatBMs = null,
                    videoWidth = entry.width,
                    videoHeight = entry.height,
                    preferences = prefs
                )
            }

            player?.let { exo ->
                runCatching {
                    exo.setMediaItem(MediaItem.fromUri(entry.uri))
                    exo.playbackParameters = PlaybackParameters(startSpeed, 1.0f)
                    if (resumeMs > 0L) {
                        exo.seekTo(resumeMs)
                    }
                    exo.prepare()
                    exo.playWhenReady = true
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            errorMessage = "Unable to open this video: ${err.localizedMessage ?: "Unknown error"}",
                            isPlaying = false
                        )
                    }
                }
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (!isPlaying) saveCurrentPosition()
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                _uiState.update {
                    it.copy(videoWidth = videoSize.width, videoHeight = videoSize.height)
                }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val exo = player ?: return
            _uiState.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    durationMs = exo.duration.coerceAtLeast(0L)
                )
            }
            if (playbackState == Player.STATE_ENDED) {
                if (_uiState.value.isLooping) {
                    exo.seekTo(0L)
                    exo.play()
                } else if (_uiState.value.preferences.autoplayNext && queue.hasNext) {
                    playNext()
                } else {
                    saveCurrentPosition()
                }
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            extractTracks(tracks)
            if (!appliedSavedTracksForCurrent && tracks.groups.isNotEmpty()) {
                appliedSavedTracksForCurrent = true
                restoreSavedTrackPreferences()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val friendly = when (error.errorCode) {
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                PlaybackException.ERROR_CODE_DECODING_FAILED ->
                    "Unsupported codec or decoding error (${error.errorCodeName}). Try another file or check FFmpeg audio extension availability."
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                    "Video file could not be found or was moved."
                PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
                    "Permission denied while opening this video."
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ->
                    "Unsupported container format (${error.errorCodeName})."
                else ->
                    "Unable to play this video: ${error.localizedMessage ?: error.errorCodeName}"
            }
            _uiState.update { it.copy(errorMessage = friendly, isPlaying = false, isBuffering = false) }
        }
    }

    private fun restoreSavedTrackPreferences() {
        val state = _uiState.value
        val savedAudio = lastAudioTrackId
        if (savedAudio != null) {
            state.audioTracks.firstOrNull { it.id == savedAudio }?.let { selectAudioTrack(it) }
        }
        val savedSub = lastSubtitleTrackId
        if (savedSub != null) {
            state.subtitleTracks.firstOrNull { it.id == savedSub }?.let { selectSubtitleTrack(it) }
        }
    }

    private fun extractTracks(tracks: Tracks) {
        val audio = mutableListOf<TrackOption>()
        val subs = mutableListOf<TrackOption>()

        tracks.groups.forEachIndexed { gIdx, group ->
            for (tIdx in 0 until group.length) {
                val format = group.getTrackFormat(tIdx)
                val lang = format.language
                val label = format.label
                    ?: lang?.uppercase()
                    ?: "Track ${tIdx + 1}"
                val option = TrackOption(
                    id = "${group.type}_${gIdx}_$tIdx",
                    label = label,
                    language = lang,
                    groupIndex = gIdx,
                    trackIndex = tIdx,
                    isSelected = group.isTrackSelected(tIdx)
                )
                when (group.type) {
                    C.TRACK_TYPE_AUDIO -> audio.add(option)
                    C.TRACK_TYPE_TEXT -> subs.add(option)
                }
            }
        }

        _uiState.update {
            it.copy(
                audioTracks = audio,
                subtitleTracks = subs
            )
        }
    }

    fun selectAudioTrack(option: TrackOption) {
        val exo = player ?: return
        val group = exo.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        exo.trackSelectionParameters = exo.trackSelectionParameters
            .buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
        lastAudioTrackId = option.id
    }

    fun selectSubtitleTrack(option: TrackOption?) {
        val exo = player ?: return
        val builder = exo.trackSelectionParameters.buildUpon()
        if (option == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            _uiState.update {
                it.copy(
                    externalSubCues = emptyList(),
                    externalSubUri = null,
                    externalSubName = null,
                    activeExternalCueText = null
                )
            }
            lastSubtitleTrackId = null
        } else {
            val group = exo.currentTracks.groups.getOrNull(option.groupIndex) ?: return
            builder
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            _uiState.update {
                it.copy(
                    externalSubCues = emptyList(),
                    externalSubUri = null,
                    externalSubName = null,
                    activeExternalCueText = null
                )
            }
            lastSubtitleTrackId = option.id
        }
        exo.trackSelectionParameters = builder.build()
    }

    fun loadExternalSubtitle(uri: Uri) {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: return@runCatching null
                    val name = queryDisplayName(uri) ?: "subtitle.srt"
                    bytes to name
                }.getOrNull()
            } ?: return@launch

            val (bytes, name) = loaded
            val charset = _uiState.value.preferences.subtitleStyle.charsetName
            val text = SubtitleParser.decodeBytes(bytes, charset)
            val ext = name.substringAfterLast('.', "srt")
            val cues = SubtitleParser.parse(text, ext)

            player?.let { exo ->
                exo.trackSelectionParameters = exo.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
            }

            _uiState.update { state ->
                state.copy(
                    externalSubUri = uri,
                    externalSubName = name,
                    externalSubBytes = bytes,
                    externalSubCues = cues,
                    activeExternalCueText = SubtitleParser.findActiveCue(
                        cues,
                        state.positionMs,
                        state.preferences.subtitleStyle.delayMs
                    )?.text
                )
            }
        }
    }

    fun updateSubtitleStyle(style: SubtitleStyle) {
        val stateBefore = _uiState.value
        val previousCharset = stateBefore.preferences.subtitleStyle.charsetName
        val bytes = stateBefore.externalSubBytes

        viewModelScope.launch {
            preferencesRepository.updateSubtitleStyle(style)
            if (bytes != null && style.charsetName != previousCharset) {
                val decoded = SubtitleParser.decodeBytes(bytes, style.charsetName)
                val ext = stateBefore.externalSubName?.substringAfterLast('.', "srt")
                val cues = SubtitleParser.parse(decoded, ext)
                _uiState.update {
                    it.copy(
                        externalSubCues = cues,
                        activeExternalCueText = SubtitleParser.findActiveCue(cues, it.positionMs, style.delayMs)?.text
                    )
                }
            }
        }
    }

    fun togglePlayPause() {
        val exo = player ?: return
        if (exo.isPlaying) exo.pause() else exo.play()
    }

    fun seekTo(positionMs: Long) {
        val exo = player ?: return
        val dur = exo.duration.coerceAtLeast(0L)
        val clamped = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
        exo.seekTo(clamped)
        _uiState.update { state ->
            state.copy(
                positionMs = clamped,
                activeExternalCueText = SubtitleParser.findActiveCue(
                    state.externalSubCues,
                    clamped,
                    state.preferences.subtitleStyle.delayMs
                )?.text
            )
        }
    }

    fun seekBy(deltaMs: Long) {
        val exo = player ?: return
        seekTo(exo.currentPosition + deltaMs)
    }

    fun startOver() {
        seekTo(0L)
        _uiState.update { it.copy(showStartOverBanner = false) }
    }

    fun dismissStartOver() {
        _uiState.update { it.copy(showStartOverBanner = false) }
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 3.0f)
        lastSavedSpeed = clamped
        player?.playbackParameters = PlaybackParameters(clamped, 1.0f)
        _uiState.update { it.copy(speed = clamped, isTemp2x = false) }
    }

    fun setTemp2x(active: Boolean) {
        val target = if (active) 2.0f else lastSavedSpeed
        player?.playbackParameters = PlaybackParameters(target, 1.0f)
        _uiState.update { it.copy(isTemp2x = active) }
    }

    fun cycleAspectMode() {
        _uiState.update { it.copy(aspectMode = it.aspectMode.next()) }
    }

    fun setAspectMode(mode: AspectMode) {
        _uiState.update { it.copy(aspectMode = mode) }
    }

    fun toggleLock() {
        _uiState.update { it.copy(isLocked = !it.isLocked) }
    }

    fun toggleLoop() {
        _uiState.update { it.copy(isLooping = !it.isLooping) }
    }

    fun setRepeatA() {
        _uiState.update { it.copy(repeatAMs = it.positionMs, repeatBMs = null) }
    }

    fun setRepeatB() {
        val a = _uiState.value.repeatAMs ?: return
        val b = _uiState.value.positionMs
        if (b > a + 500L) {
            _uiState.update { it.copy(repeatBMs = b) }
        }
    }

    fun clearRepeatAB() {
        _uiState.update { it.copy(repeatAMs = null, repeatBMs = null) }
    }

    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _uiState.update { it.copy(sleepTimerRemainingMs = null) }
            return
        }
        val totalMs = minutes * 60_000L
        _uiState.update { it.copy(sleepTimerRemainingMs = totalMs) }
        sleepTimerJob = viewModelScope.launch {
            var remaining = totalMs
            while (remaining > 0L && isActive) {
                delay(1_000L)
                remaining -= 1_000L
                _uiState.update { it.copy(sleepTimerRemainingMs = remaining.coerceAtLeast(0L)) }
            }
            if (isActive) {
                player?.pause()
                _uiState.update { it.copy(sleepTimerRemainingMs = null) }
            }
        }
    }

    fun playNext() {
        saveCurrentPosition()
        val next = queue.moveNext() ?: return
        loadEntry(next)
    }

    fun playPrevious() {
        saveCurrentPosition()
        val prev = queue.movePrevious() ?: return
        loadEntry(prev)
    }

    fun saveCurrentPosition() {
        val exo = player ?: return
        val state = _uiState.value
        val uri = state.currentUri ?: return
        val pos = exo.currentPosition.coerceAtLeast(0L)
        val dur = exo.duration.coerceAtLeast(0L)
        if (dur <= 0L) return

        viewModelScope.launch {
            runCatching {
                repository.savePlaybackState(
                    PlaybackStateRecord(
                        mediaId = state.mediaId,
                        uri = uri.toString(),
                        positionMs = pos,
                        durationMs = dur,
                        audioTrackId = lastAudioTrackId,
                        subtitleTrackId = lastSubtitleTrackId,
                        speed = lastSavedSpeed,
                        lastPlayedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = viewModelScope.launch {
            var tick = 0
            while (isActive) {
                val exo = player
                if (exo != null) {
                    val pos = exo.currentPosition.coerceAtLeast(0L)
                    val buf = exo.bufferedPosition.coerceAtLeast(0L)
                    val dur = exo.duration.coerceAtLeast(0L)
                    val state = _uiState.value

                    val repA = state.repeatAMs
                    val repB = state.repeatBMs
                    if (repA != null && repB != null && pos >= repB) {
                        exo.seekTo(repA)
                    }

                    val cue = SubtitleParser.findActiveCue(
                        state.externalSubCues,
                        pos,
                        state.preferences.subtitleStyle.delayMs
                    )

                    _uiState.update {
                        it.copy(
                            positionMs = pos,
                            bufferedPositionMs = buf,
                            durationMs = dur,
                            activeExternalCueText = cue?.text
                        )
                    }

                    tick++
                    if (tick % 6 == 0 && exo.isPlaying) {
                        saveCurrentPosition()
                    }
                }
                delay(500L)
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment
    }

    override fun onCleared() {
        saveCurrentPosition()
        loadJob?.cancel()
        positionTickerJob?.cancel()
        sleepTimerJob?.cancel()
        player?.removeListener(playerListener)
        player?.release()
        player = null
        super.onCleared()
    }

    companion object {
        fun readVideoDimensionsSync(context: Context, uri: Uri): Triple<Int, Int, Int> {
            val retriever = MediaMetadataRetriever()
            return try {
                retriever.setDataSource(context, uri)
                val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                val r = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                Triple(w, h, r)
            } catch (_: Exception) {
                Triple(0, 0, 0)
            } finally {
                runCatching { retriever.release() }
            }
        }
    }
}
