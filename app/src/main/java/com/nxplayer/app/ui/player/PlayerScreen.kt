package com.nxplayer.app.ui.player

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.media.AudioManager
import android.os.BatteryManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.nxplayer.app.domain.model.AspectMode
import com.nxplayer.app.domain.util.FormatUtils
import com.nxplayer.app.player.PlayerUiState
import com.nxplayer.app.player.PlayerViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    uiState: PlayerUiState,
    isInPipMode: Boolean,
    onBack: () -> Unit,
    onToggleOrientation: () -> Unit,
    onEnterPip: () -> Unit,
    onPickExternalSubtitle: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val density = LocalDensity.current
    val edgeMarginPx = with(density) { 24.dp.toPx() }
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    var controlsVisible by remember { mutableStateOf(true) }
    var activePanel by remember { mutableStateOf<PlayerPanelType?>(null) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var showRemainingTime by remember { mutableStateOf(false) }

    // Live clock & battery status for landscape top bar
    var clockText by remember { mutableStateOf(currentClockString()) }
    var batteryPct by remember { mutableIntStateOf(readBatteryPercent(context)) }
    LaunchedEffect(controlsVisible, isLandscape) {
        if (controlsVisible && isLandscape) {
            while (true) {
                clockText = currentClockString()
                batteryPct = readBatteryPercent(context)
                delay(15_000L)
            }
        }
    }

    // Pinch zoom & smooth clamped pan
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    // Gesture feedback overlays
    var seekRippleSide by remember { mutableIntStateOf(0) }
    var seekRippleAccumSec by remember { mutableIntStateOf(0) }
    var indicatorBrightness by remember { mutableStateOf<Float?>(null) }
    var indicatorVolume by remember { mutableStateOf<Float?>(null) }
    var dragSeekPreviewMs by remember { mutableStateOf<Long?>(null) }
    var lastTapTrigger by remember { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableFloatStateOf(0f) }

    val seekStepMs = uiState.preferences.seekStepSeconds * 1000L

    // Intercept system back cleanly when panel is open or screen is locked
    BackHandler(enabled = activePanel != null || uiState.isLocked) {
        when {
            activePanel != null -> activePanel = null
            uiState.isLocked -> controlsVisible = true
        }
    }

    // Auto-hide controls after 3s while playing
    LaunchedEffect(controlsVisible, uiState.isPlaying, activePanel, isScrubbing, lastTapTrigger) {
        if (controlsVisible && uiState.isPlaying && activePanel == null && !isScrubbing) {
            delay(3_000L)
            controlsVisible = false
        }
    }

    // Clear double-tap ripple
    LaunchedEffect(seekRippleAccumSec, seekRippleSide) {
        if (seekRippleSide != 0) {
            delay(650L)
            seekRippleSide = 0
            seekRippleAccumSec = 0
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { viewSize = it }
    ) {
        val screenAspect = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else 16f / 9f
        val videoContainerModifier = when (uiState.aspectMode) {
            AspectMode.RATIO_16_9 -> {
                val target = 16f / 9f
                if (screenAspect > target) {
                    Modifier.fillMaxHeight().aspectRatio(target, matchHeightConstraintsFirst = true)
                } else {
                    Modifier.fillMaxWidth().aspectRatio(target)
                }
            }
            AspectMode.RATIO_4_3 -> {
                val target = 4f / 3f
                if (screenAspect > target) {
                    Modifier.fillMaxHeight().aspectRatio(target, matchHeightConstraintsFirst = true)
                } else {
                    Modifier.fillMaxWidth().aspectRatio(target)
                }
            }
            else -> Modifier.fillMaxSize()
        }

        // Video Surface
        Box(
            modifier = videoContainerModifier
                .align(Alignment.Center)
                .graphicsLayer(
                    scaleX = zoomScale,
                    scaleY = zoomScale,
                    translationX = panOffset.x,
                    translationY = panOffset.y
                )
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        player = viewModel.player
                        setKeepContentOnPlayerReset(true)
                    }
                },
                update = { pv ->
                    pv.player = viewModel.player
                    pv.resizeMode = when (uiState.aspectMode) {
                        AspectMode.FIT, AspectMode.RATIO_16_9, AspectMode.RATIO_4_3 ->
                            AspectRatioFrameLayout.RESIZE_MODE_FIT
                        AspectMode.FILL ->
                            AspectRatioFrameLayout.RESIZE_MODE_FILL
                        AspectMode.CROP ->
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Gesture layer (disabled while in PiP)
        if (!isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(uiState.isLocked, uiState.preferences.gestureToggles, seekStepMs) {
                        detectTapGestures(
                            onTap = {
                                controlsVisible = !controlsVisible
                                if (!uiState.isLocked) lastTapTrigger++
                            },
                            onDoubleTap = { offset ->
                                if (uiState.isLocked || !uiState.preferences.gestureToggles.doubleTapSeek) return@detectTapGestures
                                val w = viewSize.width.toFloat().coerceAtLeast(1f)
                                val third = w / 3f
                                when {
                                    offset.x < third -> {
                                        viewModel.seekBy(-seekStepMs)
                                        seekRippleSide = -1
                                        seekRippleAccumSec -= uiState.preferences.seekStepSeconds
                                    }
                                    offset.x > third * 2f -> {
                                        viewModel.seekBy(seekStepMs)
                                        seekRippleSide = 1
                                        seekRippleAccumSec += uiState.preferences.seekStepSeconds
                                    }
                                    else -> {
                                        viewModel.togglePlayPause()
                                        controlsVisible = true
                                        lastTapTrigger++
                                    }
                                }
                            },
                            onLongPress = {
                                if (!uiState.isLocked && uiState.preferences.gestureToggles.longPressSpeed) {
                                    viewModel.setTemp2x(true)
                                }
                            },
                            onPress = {
                                tryAwaitRelease()
                                if (viewModel.uiState.value.isTemp2x) {
                                    viewModel.setTemp2x(false)
                                }
                            }
                        )
                    }
                    .pointerInput(uiState.isLocked, uiState.preferences.gestureToggles) {
                        if (uiState.isLocked) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val w = viewSize.width.toFloat().coerceAtLeast(1f)
                            val h = viewSize.height.toFloat().coerceAtLeast(1f)
                            if (down.position.x < edgeMarginPx || down.position.x > w - edgeMarginPx ||
                                down.position.y < edgeMarginPx || down.position.y > h - edgeMarginPx
                            ) {
                                return@awaitEachGesture
                            }

                            var mode = 0 // 0=undecided, 1=seek, 2=brightness, 3=volume, 4=pinch/pan
                            var accumX = 0f
                            var accumY = 0f
                            val startPosMs = viewModel.uiState.value.positionMs
                            val durMs = viewModel.uiState.value.durationMs
                            val startBrightness = activity?.window?.attributes?.screenBrightness
                                ?.takeIf { it >= 0f } ?: 0.5f
                            val startVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount == 0) {
                                    if (mode == 1) {
                                        dragSeekPreviewMs?.let { viewModel.seekTo(it) }
                                    }
                                    dragSeekPreviewMs = null
                                    indicatorBrightness = null
                                    indicatorVolume = null
                                    break
                                }

                                // Pinch zoom & clamped pan
                                if (pressedCount >= 2 && uiState.preferences.gestureToggles.pinchZoom) {
                                    mode = 4
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val newScale = (zoomScale * zoomChange).coerceIn(1f, 3f)
                                    zoomScale = newScale
                                    if (newScale <= 1.01f) {
                                        panOffset = Offset.Zero
                                    } else {
                                        val maxPanX = ((newScale - 1f) * w) / 2f
                                        val maxPanY = ((newScale - 1f) * h) / 2f
                                        panOffset = Offset(
                                            x = (panOffset.x + panChange.x).coerceIn(-maxPanX, maxPanX),
                                            y = (panOffset.y + panChange.y).coerceIn(-maxPanY, maxPanY)
                                        )
                                    }
                                    event.changes.forEach { it.consume() }
                                    continue
                                }

                                // Allow single-finger pan while zoomed in
                                val change = event.changes.first()
                                val delta = change.position - change.previousPosition
                                if (zoomScale > 1.05f && mode != 1 && mode != 2 && mode != 3) {
                                    mode = 4
                                    val maxPanX = ((zoomScale - 1f) * w) / 2f
                                    val maxPanY = ((zoomScale - 1f) * h) / 2f
                                    panOffset = Offset(
                                        x = (panOffset.x + delta.x).coerceIn(-maxPanX, maxPanX),
                                        y = (panOffset.y + delta.y).coerceIn(-maxPanY, maxPanY)
                                    )
                                    change.consume()
                                    continue
                                }

                                accumX += delta.x
                                accumY += delta.y

                                if (mode == 0 && (abs(accumX) > 20f || abs(accumY) > 20f)) {
                                    mode = if (abs(accumX) > abs(accumY)) {
                                        if (uiState.preferences.gestureToggles.horizontalSeek) 1 else -1
                                    } else {
                                        if (down.position.x < w / 2f) {
                                            if (uiState.preferences.gestureToggles.brightnessSwipe) 2 else -1
                                        } else {
                                            if (uiState.preferences.gestureToggles.volumeSwipe) 3 else -1
                                        }
                                    }
                                }

                                when (mode) {
                                    1 -> {
                                        val seekDelta = (accumX / w) * 90_000f
                                        val target = (startPosMs + seekDelta.toLong()).let {
                                            if (durMs > 0L) it.coerceIn(0L, durMs) else it.coerceAtLeast(0L)
                                        }
                                        dragSeekPreviewMs = target
                                        change.consume()
                                    }
                                    2 -> {
                                        val targetB = (startBrightness - (accumY / (h * 0.7f))).coerceIn(0.02f, 1f)
                                        activity?.window?.let { win ->
                                            val lp = win.attributes
                                            lp.screenBrightness = targetB
                                            win.attributes = lp
                                        }
                                        indicatorBrightness = targetB
                                        change.consume()
                                    }
                                    3 -> {
                                        val targetV = (startVol - (accumY / (h * 0.7f))).coerceIn(0f, 1f)
                                        val streamVol = (targetV * maxVolume).toInt().coerceIn(0, maxVolume)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, streamVol, 0)
                                        indicatorVolume = targetV
                                        change.consume()
                                    }
                                }
                            }
                        }
                    }
            )
        }

        // External Subtitle Overlay (Bengali, Hindi, Latin Unicode)
        val cueText = uiState.activeExternalCueText
        if (!cueText.isNullOrBlank()) {
            val subStyle = uiState.preferences.subtitleStyle
            val bottomPadding = ((subStyle.bottomOffsetPercent / 100f) *
                configuration.screenHeightDp).dp
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = bottomPadding)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = subStyle.backgroundOpacity))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = cueText,
                    color = Color(subStyle.textColorArgb),
                    fontSize = subStyle.fontSizeSp.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = (subStyle.fontSizeSp * 1.3f).sp
                )
            }
        }

        // Buffering Spinner
        if (uiState.isBuffering && uiState.errorMessage == null) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Reset Zoom Pill when pinched in
        if (zoomScale > 1.05f && !isInPipMode && !uiState.isLocked) {
            Surface(
                onClick = {
                    zoomScale = 1f
                    panOffset = Offset.Zero
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp),
                color = Color(0xCC0B0D12),
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.ZoomOutMap,
                        contentDescription = "Reset zoom",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f× · Reset", zoomScale),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // 2x long-press indicator
        if (uiState.isTemp2x && !isInPipMode) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 28.dp),
                color = Color(0xCC0B0D12),
                shape = RoundedCornerShape(20.dp)
            ) {
                Text(
                    text = "2× Speed",
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }

        // Double-tap seek ripple badge
        if (seekRippleSide != 0 && !isInPipMode) {
            val alignment = if (seekRippleSide < 0) Alignment.CenterStart else Alignment.CenterEnd
            Surface(
                modifier = Modifier
                    .align(alignment)
                    .padding(horizontal = 48.dp),
                color = Color(0xAA0B0D12),
                shape = CircleShape
            ) {
                val sign = if (seekRippleAccumSec > 0) "+" else ""
                Text(
                    text = "${sign}${seekRippleAccumSec}s",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                )
            }
        }

        // Drag-seek preview pill
        dragSeekPreviewMs?.let { previewMs ->
            Surface(
                modifier = Modifier.align(Alignment.Center),
                color = Color(0xCC0B0D12),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = "${FormatUtils.formatDuration(previewMs)} / ${FormatUtils.formatDuration(uiState.durationMs)}",
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }
        }

        // Brightness / Volume vertical indicator
        indicatorBrightness?.let { b ->
            VerticalGestureIndicator(
                icon = Icons.Rounded.BrightnessMedium,
                value = b,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 36.dp)
            )
        }
        indicatorVolume?.let { v ->
            VerticalGestureIndicator(
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                value = v,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 36.dp)
            )
        }

        // Resume "Start over" banner
        if (uiState.showStartOverBanner && !isInPipMode && !uiState.isLocked) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 20.dp, bottom = 110.dp),
                color = Color(0xDD151922),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Resumed from ${FormatUtils.formatDuration(uiState.resumePositionMs)}",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(onClick = viewModel::startOver) {
                        Text("Start over", color = MaterialTheme.colorScheme.secondary)
                    }
                    TextButton(onClick = viewModel::dismissStartOver) {
                        Text("OK", color = Color(0xFF9AA4B2))
                    }
                }
            }
        }

        // Controls Overlay
        if (!isInPipMode) {
            AnimatedVisibility(
                visible = controlsVisible && uiState.errorMessage == null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                if (uiState.isLocked) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .displayCutoutPadding()
                            .padding(20.dp)
                    ) {
                        Surface(
                            onClick = viewModel::toggleLock,
                            shape = CircleShape,
                            color = Color(0xBB151922),
                            modifier = Modifier.align(Alignment.CenterStart)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LockOpen,
                                contentDescription = "Unlock screen",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier
                                    .padding(14.dp)
                                    .size(28.dp)
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.65f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.72f)
                                    )
                                )
                            )
                            .displayCutoutPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        // TOP BAR: back, title, clock/battery (landscape), audio, subtitles, more
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }
                            Text(
                                text = uiState.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isLandscape) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(end = 6.dp)
                                ) {
                                    Text(
                                        text = clockText,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                    if (batteryPct >= 0) {
                                        Icon(
                                            Icons.Rounded.BatteryStd,
                                            contentDescription = "Battery",
                                            tint = Color.White.copy(alpha = 0.85f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "$batteryPct%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                            }
                            IconButton(onClick = { activePanel = PlayerPanelType.AUDIO }) {
                                Icon(Icons.Rounded.Audiotrack, contentDescription = "Audio track", tint = Color.White)
                            }
                            IconButton(onClick = { activePanel = PlayerPanelType.SUBTITLES }) {
                                Icon(Icons.Rounded.Subtitles, contentDescription = "Subtitles", tint = Color.White)
                            }
                            IconButton(onClick = { activePanel = PlayerPanelType.MORE }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "More options", tint = Color.White)
                            }
                        }

                        // CENTER: previous, rewind, play/pause, forward, next
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 24.dp else 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = viewModel::playPrevious,
                                enabled = uiState.hasPrevious,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.SkipPrevious,
                                    contentDescription = "Previous video",
                                    tint = if (uiState.hasPrevious) Color.White else Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                            IconButton(
                                onClick = { viewModel.seekBy(-seekStepMs) },
                                modifier = Modifier.size(52.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Replay10,
                                    contentDescription = "Rewind ${uiState.preferences.seekStepSeconds} seconds",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                            Surface(
                                onClick = viewModel::togglePlayPause,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(68.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                                        tint = Color.White,
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { viewModel.seekBy(seekStepMs) },
                                modifier = Modifier.size(52.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Forward10,
                                    contentDescription = "Forward ${uiState.preferences.seekStepSeconds} seconds",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                            IconButton(
                                onClick = viewModel::playNext,
                                enabled = uiState.hasNext,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.SkipNext,
                                    contentDescription = "Next video",
                                    tint = if (uiState.hasNext) Color.White else Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }

                        // BOTTOM: Seek bar + quick actions row
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val displayedPos = if (isScrubbing) scrubPositionMs.toLong() else uiState.positionMs
                                Text(
                                    text = FormatUtils.formatDuration(displayedPos),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val dur = uiState.durationMs.coerceAtLeast(1L).toFloat()
                                    val bufferedFrac = (uiState.bufferedPositionMs.toFloat() / dur).coerceIn(0f, 1f)
                                    LinearProgressIndicator(
                                        progress = { bufferedFrac },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp)),
                                        color = Color.White.copy(alpha = 0.45f),
                                        trackColor = Color.White.copy(alpha = 0.18f)
                                    )
                                    Slider(
                                        value = displayedPos.toFloat().coerceIn(0f, dur),
                                        onValueChange = {
                                            isScrubbing = true
                                            scrubPositionMs = it
                                        },
                                        onValueChangeFinished = {
                                            viewModel.seekTo(scrubPositionMs.toLong())
                                            isScrubbing = false
                                        },
                                        valueRange = 0f..dur,
                                        colors = SliderDefaults.colors(
                                            thumbColor = MaterialTheme.colorScheme.secondary,
                                            activeTrackColor = MaterialTheme.colorScheme.secondary,
                                            inactiveTrackColor = Color.Transparent
                                        )
                                    )
                                }
                                val rightTimeText = if (showRemainingTime && uiState.durationMs > 0L) {
                                    "-${FormatUtils.formatDuration((uiState.durationMs - displayedPos).coerceAtLeast(0L))}"
                                } else {
                                    FormatUtils.formatDuration(uiState.durationMs)
                                }
                                Text(
                                    text = rightTimeText,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.clickable { showRemainingTime = !showRemainingTime }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlayerBottomAction(Icons.Rounded.Lock, "Lock", viewModel::toggleLock)
                                PlayerBottomAction(Icons.Rounded.ScreenRotation, "Rotate", onToggleOrientation)
                                PlayerBottomAction(Icons.Rounded.AspectRatio, uiState.aspectMode.label, viewModel::cycleAspectMode)
                                PlayerBottomAction(Icons.Rounded.Speed, "${uiState.speed}x") {
                                    activePanel = PlayerPanelType.SPEED
                                }
                                PlayerBottomAction(Icons.Rounded.PictureInPictureAlt, "PiP", onEnterPip)
                            }
                        }
                    }
                }
            }
        }

        // Codec / File Error Card (never crashes!)
        uiState.errorMessage?.let { msg ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xEE0B0D12)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "Playback Error",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick = viewModel::retryPlayback) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry")
                            }
                            Button(
                                onClick = onBack,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Text("Go back")
                            }
                        }
                    }
                }
            }
        }

        // Adaptive tracks / subtitles / speed / more panel
        activePanel?.let { panel ->
            AdaptivePlayerPanel(
                panelType = panel,
                isLandscape = isLandscape,
                uiState = uiState,
                onDismiss = { activePanel = null },
                onSelectAudio = viewModel::selectAudioTrack,
                onSelectSubtitle = viewModel::selectSubtitleTrack,
                onPickExternalSubtitle = onPickExternalSubtitle,
                onUpdateSubtitleStyle = viewModel::updateSubtitleStyle,
                onSelectSpeed = viewModel::setSpeed,
                onToggleLoop = viewModel::toggleLoop,
                onSetRepeatA = viewModel::setRepeatA,
                onSetRepeatB = viewModel::setRepeatB,
                onClearRepeatAB = viewModel::clearRepeatAB,
                onSetSleepTimer = viewModel::setSleepTimer
            )
        }
    }
}

@Composable
private fun PlayerBottomAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun VerticalGestureIndicator(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Color(0xCC0B0D12),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp))
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(110.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = 0.25f))
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(value.coerceIn(0f, 1f))
                        .clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.secondary)
                )
            }
            Text(
                text = "${(value * 100).toInt()}%",
                color = Color.White,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

private fun currentClockString(): String =
    SimpleDateFormat("h:mm", Locale.getDefault()).format(Date())

private fun readBatteryPercent(context: Context): Int {
    return runCatching {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else -1
    }.getOrDefault(-1)
}
