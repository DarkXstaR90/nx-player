package com.nxplayer.app.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.nxplayer.app.R

enum class NxDestination(
    val route: String,
    @param:StringRes val labelRes: Int,
    val icon: ImageVector
) {
    VIDEOS("videos", R.string.nav_videos, Icons.Rounded.PlayCircle),
    FOLDERS("folders", R.string.nav_folders, Icons.Rounded.Folder),
    PLAYLISTS("playlists", R.string.nav_playlists, Icons.AutoMirrored.Rounded.QueueMusic),
    SETTINGS("settings", R.string.nav_settings, Icons.Rounded.Settings)
}
