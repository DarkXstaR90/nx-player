package com.nxplayer.app.data.repository

import android.content.IntentSender
import android.net.Uri
import com.nxplayer.app.data.mediastore.MediaStoreVideoScanner
import com.nxplayer.app.data.room.PlaybackStateDao
import com.nxplayer.app.data.room.PlaybackStateEntity
import com.nxplayer.app.data.room.PlaylistDao
import com.nxplayer.app.data.room.PlaylistEntity
import com.nxplayer.app.data.room.PlaylistItemEntity
import com.nxplayer.app.domain.model.PlaybackStateRecord
import com.nxplayer.app.domain.model.Playlist
import com.nxplayer.app.domain.model.VideoFolder
import com.nxplayer.app.domain.model.VideoItem
import com.nxplayer.app.domain.util.NaturalSortComparator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VideoRepository @Inject constructor(
    private val scanner: MediaStoreVideoScanner,
    private val playbackStateDao: PlaybackStateDao,
    private val playlistDao: PlaylistDao
) {
    fun observeVideos(): Flow<List<VideoItem>> = scanner.observeVideos()

    fun observeFolders(): Flow<List<VideoFolder>> = observeVideos().map { videos ->
        videos.groupBy { it.folderId to it.folderName }
            .map { (key, list) ->
                VideoFolder(
                    id = key.first,
                    name = key.second,
                    videoCount = list.size,
                    totalSizeBytes = list.sumOf { it.sizeBytes }
                )
            }
            .sortedWith { a, b -> NaturalSortComparator.compare(a.name, b.name) }
    }

    fun observePlaybackStates(): Flow<Map<Long, PlaybackStateRecord>> =
        playbackStateDao.observeAll().map { rows ->
            rows.associate { it.mediaId to it.toDomain() }
        }

    suspend fun getPlaybackState(mediaId: Long, uri: String): PlaybackStateRecord? {
        val byId = if (mediaId > 0L) playbackStateDao.getByMediaId(mediaId) else null
        return (byId ?: playbackStateDao.getByUri(uri))?.toDomain()
    }

    suspend fun savePlaybackState(record: PlaybackStateRecord) {
        playbackStateDao.upsert(
            PlaybackStateEntity(
                mediaId = record.mediaId,
                uri = record.uri,
                positionMs = record.positionMs.coerceAtLeast(0L),
                durationMs = record.durationMs.coerceAtLeast(0L),
                audioTrackId = record.audioTrackId,
                subtitleTrackId = record.subtitleTrackId,
                speed = record.speed,
                lastPlayedAt = record.lastPlayedAt
            )
        )
    }

    suspend fun clearHistory() = playbackStateDao.clearAll()

    // Playlists
    fun observePlaylists(): Flow<List<Playlist>> = playlistDao.observePlaylists().map { rows ->
        rows.map { Playlist(it.id, it.name, it.createdAt, it.itemCount) }
    }

    fun observePlaylistMediaIds(playlistId: Long): Flow<List<Long>> =
        playlistDao.observeItems(playlistId).map { items -> items.map { it.mediaId } }

    suspend fun createPlaylist(name: String): Long =
        playlistDao.insertPlaylist(
            PlaylistEntity(name = name.trim(), createdAt = System.currentTimeMillis())
        )

    suspend fun renamePlaylist(playlistId: Long, newName: String) =
        playlistDao.renamePlaylist(playlistId, newName.trim())

    suspend fun deletePlaylist(playlistId: Long) =
        playlistDao.deletePlaylist(playlistId)

    suspend fun addToPlaylist(playlistId: Long, mediaIds: List<Long>) {
        var nextOrder = playlistDao.getMaxOrder(playlistId) + 1
        for (id in mediaIds) {
            playlistDao.insertItem(PlaylistItemEntity(playlistId, id, nextOrder++))
        }
    }

    suspend fun removeFromPlaylist(playlistId: Long, mediaId: Long) =
        playlistDao.removeItem(playlistId, mediaId)

    suspend fun reorderPlaylist(playlistId: Long, orderedMediaIds: List<Long>) =
        playlistDao.reorderItems(playlistId, orderedMediaIds)

    // Scoped file management
    fun createDeleteRequest(uris: List<Uri>): IntentSender? = scanner.createDeleteRequestIntentSender(uris)
    fun createRenameRequest(uri: Uri): IntentSender? = scanner.createWriteRequestIntentSender(uri)
    suspend fun deleteLegacy(uris: List<Uri>): Boolean = scanner.deleteLegacy(uris)
    suspend fun renameVideo(uri: Uri, newDisplayName: String): Boolean = scanner.renameVideo(uri, newDisplayName)

    private fun PlaybackStateEntity.toDomain() = PlaybackStateRecord(
        mediaId = mediaId,
        uri = uri,
        positionMs = positionMs,
        durationMs = durationMs,
        audioTrackId = audioTrackId,
        subtitleTrackId = subtitleTrackId,
        speed = speed,
        lastPlayedAt = lastPlayedAt
    )
}
