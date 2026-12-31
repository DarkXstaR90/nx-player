package com.nxplayer.app.domain.model

import android.net.Uri

enum class OrientationMode(val storageKey: String, val label: String) {
    AUTO("auto", "Auto (Match video)"),
    ALWAYS_LANDSCAPE("landscape", "Always landscape"),
    FOLLOW_DEVICE("device", "Follow device");

    companion object {
        fun fromKey(key: String?): OrientationMode =
            entries.firstOrNull { it.storageKey == key } ?: AUTO
    }
}

enum class AspectMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    CROP("Crop"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3");

    fun next(): AspectMode = entries[(ordinal + 1) % entries.size]
}

enum class SortOption(val storageKey: String, val label: String) {
    NAME("name", "Name"),
    DATE("date", "Date added"),
    SIZE("size", "Size"),
    DURATION("duration", "Duration");

    companion object {
        fun fromKey(key: String?): SortOption =
            entries.firstOrNull { it.storageKey == key } ?: NAME
    }
}

data class GestureToggles(
    val brightnessSwipe: Boolean = true,
    val volumeSwipe: Boolean = true,
    val horizontalSeek: Boolean = true,
    val doubleTapSeek: Boolean = true,
    val pinchZoom: Boolean = true,
    val longPressSpeed: Boolean = true
)

data class SubtitleStyle(
    val fontSizeSp: Float = 18f,
    val textColorArgb: Long = 0xFFFFFFFF,
    val backgroundOpacity: Float = 0.55f,
    val bottomOffsetPercent: Float = 8f,
    val delayMs: Long = 0L,
    val charsetName: String = "UTF-8"
)

data class UserPreferences(
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val orientationMode: OrientationMode = OrientationMode.AUTO,
    val seekStepSeconds: Int = 10,
    val gestureToggles: GestureToggles = GestureToggles(),
    val subtitleStyle: SubtitleStyle = SubtitleStyle(),
    val autoplayNext: Boolean = true,
    val backgroundPlay: Boolean = false,
    val isGridLayout: Boolean = false,
    val sortOption: SortOption = SortOption.NAME,
    val sortAscending: Boolean = true
)

data class VideoItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val title: String,
    val folderId: Long,
    val folderName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val mimeType: String
) {
    val isNew: Boolean
        get() {
            val nowSec = System.currentTimeMillis() / 1000L
            return (nowSec - dateAddedSec) in 0L..(7L * 24L * 3600L)
        }
}

data class VideoFolder(
    val id: Long,
    val name: String,
    val videoCount: Int,
    val totalSizeBytes: Long
)

data class PlaybackStateRecord(
    val mediaId: Long,
    val uri: String,
    val positionMs: Long,
    val durationMs: Long,
    val audioTrackId: String?,
    val subtitleTrackId: String?,
    val speed: Float,
    val lastPlayedAt: Long
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

data class Playlist(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val itemCount: Int = 0
)

data class ExternalSubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

data class TrackOption(
    val id: String,
    val label: String,
    val language: String?,
    val groupIndex: Int,
    val trackIndex: Int,
    val isSelected: Boolean,
    val isExternal: Boolean = false
)
