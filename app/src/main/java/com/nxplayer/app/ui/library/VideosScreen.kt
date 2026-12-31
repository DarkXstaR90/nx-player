package com.nxplayer.app.ui.library

import android.app.Activity
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nxplayer.app.R
import com.nxplayer.app.domain.model.SortOption
import com.nxplayer.app.domain.model.VideoItem
import com.nxplayer.app.ui.components.NxEmptyState

@Composable
fun VideosScreen(
    uiState: LibraryUiState,
    viewModel: LibraryViewModel,
    onVideoClick: (VideoItem, List<VideoItem>) -> Unit,
    modifier: Modifier = Modifier,
    titleOverride: String? = null,
    videosOverride: List<VideoItem>? = null,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val displayVideos = videosOverride ?: uiState.videos
    val isSelectionMode = uiState.selectedIds.isNotEmpty()

    var showSortMenu by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    var showNewPlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<VideoItem?>(null) }
    var renameText by remember { mutableStateOf("") }

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.clearSelection()
        }
    }

    val renameWriteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            renameTarget?.let { target ->
                val ext = target.displayName.substringAfterLast('.', "")
                val finalName = if (ext.isNotEmpty() && !renameText.endsWith(".$ext", ignoreCase = true)) {
                    "$renameText.$ext"
                } else renameText
                viewModel.renameVideo(target.uri, finalName)
            }
        }
        renameTarget = null
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header / Selection Bar
        if (isSelectionMode) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = viewModel::clearSelection) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel selection")
                    }
                    Text(
                        text = "${uiState.selectedIds.size} selected",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    if (uiState.selectedIds.size == 1) {
                        val single = displayVideos.firstOrNull { it.id in uiState.selectedIds }
                        if (single != null) {
                            IconButton(onClick = {
                                renameTarget = single
                                renameText = single.displayName.substringBeforeLast('.')
                            }) {
                                Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = "Rename")
                            }
                        }
                    }
                    IconButton(onClick = {
                        val selectedUris = ArrayList(
                            displayVideos.filter { it.id in uiState.selectedIds }.map { it.uri }
                        )
                        if (selectedUris.isNotEmpty()) {
                            val shareIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                                type = "video/*"
                                putParcelableArrayListExtra(Intent.EXTRA_STREAM, selectedUris)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share videos"))
                        }
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share selected")
                    }
                    IconButton(onClick = { showAddToPlaylist = true }) {
                        Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "Add to playlist")
                    }
                    IconButton(onClick = {
                        val selectedUris = displayVideos.filter { it.id in uiState.selectedIds }.map { it.uri }
                        if (selectedUris.isNotEmpty()) {
                            val sender = viewModel.createDeleteRequest(selectedUris)
                            if (sender != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                            } else {
                                viewModel.deleteLegacy(selectedUris)
                            }
                        }
                    }) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Delete selected",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = "Back" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Back to folders")
                    }
                }
                Text(
                    text = titleOverride ?: stringResource(R.string.nav_videos),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showSearch = !showSearch }) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search videos")
                }
                Box {
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort videos")
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        SortOption.entries.forEach { opt ->
                            val indicator = if (uiState.preferences.sortOption == opt) {
                                if (uiState.preferences.sortAscending) " ↑" else " ↓"
                            } else ""
                            DropdownMenuItem(
                                text = { Text("${opt.label}$indicator") },
                                onClick = {
                                    viewModel.setSort(opt)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
                IconButton(onClick = viewModel::toggleGridLayout) {
                    Icon(
                        imageVector = if (uiState.preferences.isGridLayout) {
                            Icons.AutoMirrored.Rounded.ViewList
                        } else {
                            Icons.Rounded.GridView
                        },
                        contentDescription = "Toggle grid or list view"
                    )
                }
            }
        }

        if (showSearch) {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = viewModel::onSearchChange,
                placeholder = { Text("Search videos or folders...") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        when {
            uiState.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                }
            }
            displayVideos.isEmpty() -> {
                NxEmptyState(
                    icon = Icons.Rounded.PlayCircle,
                    title = if (uiState.searchQuery.isNotBlank()) "No matching videos" else stringResource(R.string.empty_videos_title),
                    subtitle = if (uiState.searchQuery.isNotBlank()) "Try a different keyword." else stringResource(R.string.empty_videos_body)
                )
            }
            uiState.preferences.isGridLayout -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 164.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(displayVideos, key = { it.id }) { video ->
                        VideoGridCard(
                            video = video,
                            playbackState = uiState.playbackStates[video.id],
                            selected = video.id in uiState.selectedIds,
                            onClick = {
                                if (isSelectionMode) viewModel.toggleSelection(video.id)
                                else onVideoClick(video, displayVideos)
                            },
                            onLongClick = { viewModel.toggleSelection(video.id) }
                        )
                    }
                }
            }
            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (titleOverride == null && uiState.searchQuery.isBlank() && uiState.continueWatching.isNotEmpty()) {
                        item(key = "continue_header") {
                            Text(
                                text = "Continue watching",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                            )
                        }
                        item(key = "continue_row") {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(uiState.continueWatching, key = { "cw_${it.first.id}" }) { (vid, state) ->
                                    ContinueWatchingCard(
                                        video = vid,
                                        playbackState = state,
                                        onClick = { onVideoClick(vid, displayVideos) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                        item(key = "all_header") {
                            Text(
                                text = "All videos (${displayVideos.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                    }

                    items(displayVideos, key = { it.id }) { video ->
                        VideoListCard(
                            video = video,
                            playbackState = uiState.playbackStates[video.id],
                            selected = video.id in uiState.selectedIds,
                            onClick = {
                                if (isSelectionMode) viewModel.toggleSelection(video.id)
                                else onVideoClick(video, displayVideos)
                            },
                            onLongClick = { viewModel.toggleSelection(video.id) }
                        )
                    }
                }
            }
        }
    }

    // Add to playlist dialog
    if (showAddToPlaylist) {
        AlertDialog(
            onDismissRequest = { showAddToPlaylist = false },
            title = { Text("Add to playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showAddToPlaylist = false
                                newPlaylistName = ""
                                showNewPlaylistDialog = true
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("New playlist", style = MaterialTheme.typography.bodyLarge)
                    }
                    uiState.playlists.forEach { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.addToPlaylist(playlist.id, uiState.selectedIds.toList())
                                    showAddToPlaylist = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${playlist.name} (${playlist.itemCount})",
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddToPlaylist = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showNewPlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showNewPlaylistDialog = false },
            title = { Text("Create playlist") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("Playlist name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.createPlaylistAndAdd(newPlaylistName, uiState.selectedIds.toList())
                    showNewPlaylistDialog = false
                }) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewPlaylistDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename video") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("File name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = renameText.trim()
                    if (trimmed.isNotEmpty()) {
                        val sender = viewModel.createRenameRequest(target.uri)
                        if (sender != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            renameWriteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                        } else {
                            val ext = target.displayName.substringAfterLast('.', "")
                            val finalName = if (ext.isNotEmpty() && !trimmed.endsWith(".$ext", ignoreCase = true)) {
                                "$trimmed.$ext"
                            } else trimmed
                            viewModel.renameVideo(target.uri, finalName)
                            renameTarget = null
                        }
                    }
                }) {
                    Text("Rename")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
