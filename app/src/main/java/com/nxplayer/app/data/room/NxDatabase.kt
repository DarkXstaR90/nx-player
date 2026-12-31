package com.nxplayer.app.data.room

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        PlaybackStateEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NxDatabase : RoomDatabase() {
    abstract fun playbackStateDao(): PlaybackStateDao
    abstract fun playlistDao(): PlaylistDao
}
