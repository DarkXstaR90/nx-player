package com.nxplayer.app.di

import android.content.Context
import androidx.room.Room
import coil3.ImageLoader
import coil3.video.VideoFrameDecoder
import com.nxplayer.app.data.room.NxDatabase
import com.nxplayer.app.data.room.PlaybackStateDao
import com.nxplayer.app.data.room.PlaylistDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): NxDatabase =
        Room.databaseBuilder(context, NxDatabase::class.java, "nx_player.db")
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun providePlaybackStateDao(db: NxDatabase): PlaybackStateDao = db.playbackStateDao()

    @Provides
    fun providePlaylistDao(db: NxDatabase): PlaylistDao = db.playlistDao()

    @Provides
    @Singleton
    fun provideImageLoader(@ApplicationContext context: Context): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .build()
}
