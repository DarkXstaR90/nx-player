package com.nxplayer.app.player

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.nxplayer.app.R
import com.nxplayer.app.data.datastore.UserPreferencesRepository
import com.nxplayer.app.domain.util.OrientationResolver
import com.nxplayer.app.domain.util.ResolvedOrientation
import com.nxplayer.app.ui.player.PlayerScreen
import com.nxplayer.app.ui.theme.NxPlayerTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@AndroidEntryPoint
class PlayerActivity : ComponentActivity() {

    private val viewModel: PlayerViewModel by viewModels()

    @Inject
    lateinit var preferencesRepository: UserPreferencesRepository

    @Inject
    lateinit var playerQueue: PlayerQueue

    private var previousOrientation: Int = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    private var isInPipMode by mutableStateOf(false)
    private var receiverRegistered = false

    private val externalSubtitlePicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            viewModel.loadExternalSubtitle(uri)
        }
    }

    private val pipReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_PIP_PLAY_PAUSE -> viewModel.togglePlayPause()
                ACTION_PIP_REWIND -> viewModel.seekBy(-10_000L)
                ACTION_PIP_FORWARD -> viewModel.seekBy(10_000L)
            }
            updatePipParams()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // CRITICAL: Hilt injects @Inject fields inside super.onCreate().
        // Never access playerQueue or preferencesRepository before this call!
        previousOrientation = requestedOrientation
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        applyDisplayCutoutAndImmersive()

        val externalUri: Uri? = if (intent?.action == Intent.ACTION_VIEW) intent.data else null
        val targetEntry = playerQueue.current
        val targetUri = externalUri ?: targetEntry?.uri

        // Fast orientation resolution using cached MediaStore dimensions first (no main-thread block),
        // falling back to MediaMetadataRetriever off the main thread for external/unknown videos.
        if (targetUri != null) {
            resolveAndApplyOrientation(targetUri, targetEntry?.width ?: 0, targetEntry?.height ?: 0)
        }

        viewModel.initializeIfNeeded(externalUri)

        val filter = IntentFilter().apply {
            addAction(ACTION_PIP_PLAY_PAUSE)
            addAction(ACTION_PIP_REWIND)
            addAction(ACTION_PIP_FORWARD)
        }
        runCatching {
            ContextCompat.registerReceiver(this, pipReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            receiverRegistered = true
        }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(uiState.isPlaying, uiState.videoWidth, uiState.videoHeight) {
                updatePipParams()
            }

            NxPlayerTheme(themeMode = uiState.preferences.themeMode) {
                PlayerScreen(
                    viewModel = viewModel,
                    uiState = uiState,
                    isInPipMode = isInPipMode,
                    onBack = { finish() },
                    onToggleOrientation = ::toggleManualOrientation,
                    onEnterPip = ::enterPipSafely,
                    onPickExternalSubtitle = {
                        runCatching { externalSubtitlePicker.launch(arrayOf("*/*")) }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val externalUri: Uri? = if (intent.action == Intent.ACTION_VIEW) intent.data else null
        if (externalUri != null) {
            resolveAndApplyOrientation(externalUri, 0, 0)
            viewModel.openExternalUri(externalUri)
        }
    }

    private fun resolveAndApplyOrientation(uri: Uri, cachedWidth: Int, cachedHeight: Int) {
        lifecycleScope.launch {
            val prefs = runCatching { preferencesRepository.preferences.first() }.getOrNull()
                ?: return@launch
            val (w, h, rot) = if (cachedWidth > 0 && cachedHeight > 0) {
                Triple(cachedWidth, cachedHeight, 0)
            } else {
                withContext(Dispatchers.IO) {
                    PlayerViewModel.readVideoDimensionsSync(this@PlayerActivity, uri)
                }
            }
            applyResolvedOrientation(OrientationResolver.resolve(prefs.orientationMode, w, h, rot))
        }
    }

    private fun applyResolvedOrientation(resolved: ResolvedOrientation) {
        runCatching {
            requestedOrientation = when (resolved) {
                ResolvedOrientation.SENSOR_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                ResolvedOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                ResolvedOrientation.FOLLOW_DEVICE -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    private fun toggleManualOrientation() {
        val currentIsLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        runCatching {
            requestedOrientation = if (currentIsLandscape) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            } else {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        }
    }

    private fun applyDisplayCutoutAndImmersive() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun isPipSupported(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }

    private fun buildPipParams(): PictureInPictureParams? {
        if (!isPipSupported()) return null
        val state = viewModel.uiState.value
        val playing = state.isPlaying
        val ratio = if (state.videoWidth > 0 && state.videoHeight > 0) {
            val aspect = state.videoWidth.toFloat() / state.videoHeight.toFloat()
            val clamped = aspect.coerceIn(0.5f, 2.39f)
            Rational((clamped * 1000).toInt(), 1000)
        } else {
            Rational(16, 9)
        }

        val actions = listOf(
            createRemoteAction(
                R.drawable.ic_pip_rewind,
                "Rewind 10s",
                ACTION_PIP_REWIND,
                101
            ),
            createRemoteAction(
                if (playing) R.drawable.ic_pip_pause else R.drawable.ic_pip_play,
                if (playing) "Pause" else "Play",
                ACTION_PIP_PLAY_PAUSE,
                102
            ),
            createRemoteAction(
                R.drawable.ic_pip_forward,
                "Forward 10s",
                ACTION_PIP_FORWARD,
                103
            )
        )
        return PictureInPictureParams.Builder()
            .setAspectRatio(ratio)
            .setActions(actions)
            .build()
    }

    private fun createRemoteAction(iconRes: Int, title: String, action: String, reqCode: Int): RemoteAction {
        val intent = Intent(action).setPackage(packageName)
        val pi = PendingIntent.getBroadcast(
            this,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return RemoteAction(Icon.createWithResource(this, iconRes), title, title, pi)
    }

    private fun updatePipParams() {
        if (isPipSupported()) {
            buildPipParams()?.let { runCatching { setPictureInPictureParams(it) } }
        }
    }

    private fun enterPipSafely() {
        if (isPipSupported()) {
            buildPipParams()?.let { runCatching { enterPictureInPictureMode(it) } }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (viewModel.uiState.value.isPlaying && !viewModel.uiState.value.preferences.backgroundPlay) {
            enterPipSafely()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
        if (!isInPictureInPictureMode) {
            applyDisplayCutoutAndImmersive()
        }
    }

    override fun onResume() {
        super.onResume()
        if (!isInPipMode) {
            applyDisplayCutoutAndImmersive()
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.saveCurrentPosition()
        if (!isInPipMode && !viewModel.uiState.value.preferences.backgroundPlay) {
            viewModel.player?.pause()
        }
    }

    override fun onDestroy() {
        if (receiverRegistered) {
            runCatching { unregisterReceiver(pipReceiver) }
            receiverRegistered = false
        }
        runCatching { requestedOrientation = previousOrientation }
        super.onDestroy()
    }

    companion object {
        private const val ACTION_PIP_PLAY_PAUSE = "com.nxplayer.app.PIP_PLAY_PAUSE"
        private const val ACTION_PIP_REWIND = "com.nxplayer.app.PIP_REWIND"
        private const val ACTION_PIP_FORWARD = "com.nxplayer.app.PIP_FORWARD"

        fun createIntent(context: Context): Intent = Intent(context, PlayerActivity::class.java)
    }
}
