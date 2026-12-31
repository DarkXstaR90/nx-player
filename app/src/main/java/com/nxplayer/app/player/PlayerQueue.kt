package com.nxplayer.app.player

import android.net.Uri
import com.nxplayer.app.domain.model.VideoItem
import javax.inject.Inject
import javax.inject.Singleton

data class QueueEntry(
    val mediaId: Long,
    val uri: Uri,
    val title: String,
    val width: Int = 0,
    val height: Int = 0
)

@Singleton
class PlayerQueue @Inject constructor() {
    var entries: List<QueueEntry> = emptyList()
        private set

    var currentIndex: Int = 0
        private set

    fun setQueue(videos: List<VideoItem>, startVideoId: Long) {
        entries = videos.map {
            QueueEntry(
                mediaId = it.id,
                uri = it.uri,
                title = it.title,
                width = it.width,
                height = it.height
            )
        }
        currentIndex = entries.indexOfFirst { it.mediaId == startVideoId }.coerceAtLeast(0)
    }

    fun setSingleExternal(uri: Uri, title: String) {
        entries = listOf(QueueEntry(mediaId = -1L, uri = uri, title = title))
        currentIndex = 0
    }

    val current: QueueEntry?
        get() = entries.getOrNull(currentIndex)

    fun moveNext(): QueueEntry? {
        if (currentIndex + 1 < entries.size) {
            currentIndex++
            return current
        }
        return null
    }

    fun movePrevious(): QueueEntry? {
        if (currentIndex - 1 >= 0) {
            currentIndex--
            return current
        }
        return null
    }

    val hasNext: Boolean get() = currentIndex + 1 < entries.size
    val hasPrevious: Boolean get() = currentIndex - 1 >= 0
}
