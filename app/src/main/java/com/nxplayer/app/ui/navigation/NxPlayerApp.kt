package com.nxplayer.app.ui.navigation

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.nxplayer.app.R
import com.nxplayer.app.domain.model.AppThemeMode
import com.nxplayer.app.ui.components.NxEmptyState
import com.nxplayer.app.ui.permissions.MediaPermissionHelper
import com.nxplayer.app.ui.permissions.MediaPermissionState
import com.nxplayer.app.ui.permissions.PartialAccessBanner
import com.nxplayer.app.ui.permissions.PermissionRequestScreen
import com.nxplayer.app.ui.settings.SettingsScreen

@Composable
fun NxPlayerApp(
    themeMode: AppThemeMode,
    onThemeChange: (AppThemeMode) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current

    var permissionState by remember { mutableStateOf(MediaPermissionHelper.getPermissionState(context)) }
    var hasRequestedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasRequestedOnce = true
        permissionState = MediaPermissionHelper.getPermissionState(context)
    }

    // Re-check permissions when returning from system Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionState = MediaPermissionHelper.getPermissionState(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isPermanentlyDenied = permissionState == MediaPermissionState.DENIED &&
        hasRequestedOnce &&
        activity != null &&
        MediaPermissionHelper.requiredPermissions().none { perm ->
            ActivityCompat.shouldShowRequestPermissionRationale(activity, perm)
        }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    if (permissionState == MediaPermissionState.DENIED && currentRoute != NxDestination.SETTINGS.route) {
        PermissionRequestScreen(
            isPermanentlyDenied = isPermanentlyDenied,
            onRequestPermission = {
                permissionLauncher.launch(MediaPermissionHelper.requiredPermissions())
            },
            onOpenSettings = {
                MediaPermissionHelper.openAppSettings(context)
            }
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                NxDestination.entries.forEach { dest ->
                    val selected = currentRoute == dest.route
                    val label = stringResource(dest.labelRes)
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(dest.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = label
                            )
                        },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.secondary,
                            selectedTextColor = MaterialTheme.colorScheme.secondary,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            indicatorColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (permissionState == MediaPermissionState.GRANTED_PARTIAL &&
                (currentRoute == NxDestination.VIDEOS.route || currentRoute == NxDestination.FOLDERS.route)
            ) {
                PartialAccessBanner(
                    onManageAccess = {
                        permissionLauncher.launch(MediaPermissionHelper.requiredPermissions())
                    }
                )
            }

            NavHost(
                navController = navController,
                startDestination = NxDestination.VIDEOS.route,
                enterTransition = { fadeIn() },
                exitTransition = { fadeOut() },
                modifier = Modifier.weight(1f)
            ) {
                composable(NxDestination.VIDEOS.route) {
                    NxEmptyState(
                        icon = Icons.Rounded.PlayCircle,
                        title = stringResource(R.string.empty_videos_title),
                        subtitle = stringResource(R.string.empty_videos_body)
                    )
                }
                composable(NxDestination.FOLDERS.route) {
                    NxEmptyState(
                        icon = Icons.Rounded.Folder,
                        title = stringResource(R.string.empty_folders_title),
                        subtitle = stringResource(R.string.empty_folders_body)
                    )
                }
                composable(NxDestination.PLAYLISTS.route) {
                    NxEmptyState(
                        icon = Icons.Rounded.QueueMusic,
                        title = stringResource(R.string.empty_playlists_title),
                        subtitle = stringResource(R.string.empty_playlists_body)
                    )
                }
                composable(NxDestination.SETTINGS.route) {
                    SettingsScreen(
                        themeMode = themeMode,
                        onThemeChange = onThemeChange
                    )
                }
            }
        }
    }
}
