package com.nxplayer.app.ui.player

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nxplayer.app.domain.model.SubtitleStyle
import com.nxplayer.app.domain.model.TrackOption
import com.nxplayer.app.domain.util.FormatUtils
import com.nxplayer.app.domain.util.SubtitleParser
import com.nxplayer.app.player.PlayerUiState
import kotlin.math.roundToInt

enum class PlayerPanelType {
    AUDIO,
    SUBTITLES,
    SPEED,
    MORE
}

@Composable
fun AdaptivePlayerPanel(
    panelType: PlayerPanelType,
    isLandscape: Boolean,
    uiState: PlayerUiState,
    onDismiss: () -> Unit,
    onSelectAudio: (TrackOption) -> Unit,
    onSelectSubtitle: (TrackOption?) -> Unit,
    onPickExternalSubtitle: () -> Unit,
    onUpdateSubtitleStyle: (SubtitleStyle) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onToggleLoop: () -> Unit,
    onSetRepeatA: () -> Unit,
    onSetRepeatB: () -> Unit,
    onClearRepeatAB: () -> Unit,
    onSetSleepTimer: (Int?) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(onClick = onDismiss)
    ) {
        val panelModifier = if (isLandscape) {
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(340.dp)
        } else {
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(top = 120.dp)
        }

        Surface(
            modifier = panelModifier.clickable(enabled = false) {},
            color = Color(0xEE151922),
            shape = if (isLandscape) {
                RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp)
            } else {
                RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            }
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val title = when (panelType) {
                        PlayerPanelType.AUDIO -> "Audio track"
                        PlayerPanelType.SUBTITLES -> "Subtitles"
                        PlayerPanelType.SPEED -> "Playback speed"
                        PlayerPanelType.MORE -> "More options"
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close panel", tint = Color.White)
                    }
                }

                when (panelType) {
                    PlayerPanelType.AUDIO -> {
                        if (uiState.audioTracks.isEmpty()) {
                            Text(
                                text = "No alternate audio tracks found in this video.",
                                color = Color(0xFF9AA4B2),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else {
                            uiState.audioTracks.forEach { track ->
                                TrackRow(
                                    label = track.label,
                                    selected = track.isSelected,
                                    onClick = {
                                        onSelectAudio(track)
                                        onDismiss()
                                    }
                                )
                            }
                        }
                    }

                    PlayerPanelType.SUBTITLES -> {
                        OutlinedButton(
                            onClick = onPickExternalSubtitle,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Open subtitle file (SRT / VTT / ASS)")
                        }

                        if (uiState.externalSubName != null) {
                            Text(
                                text = "External: ${uiState.externalSubName} (${uiState.externalSubCues.size} cues)",
                                color = MaterialTheme.colorScheme.secondary,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        TrackRow(
                            label = "Off",
                            selected = uiState.externalSubUri == null && uiState.subtitleTracks.none { it.isSelected },
                            onClick = { onSelectSubtitle(null) }
                        )
                        uiState.subtitleTracks.forEach { track ->
                            TrackRow(
                                label = track.label,
                                selected = uiState.externalSubUri == null && track.isSelected,
                                onClick = { onSelectSubtitle(track) }
                            )
                        }

                        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                        Text("Subtitle style", style = MaterialTheme.typography.titleMedium, color = Color.White)

                        val style = uiState.preferences.subtitleStyle
                        Text("Font size: ${style.fontSizeSp.roundToInt()} sp", color = Color(0xFF9AA4B2))
                        Slider(
                            value = style.fontSizeSp,
                            onValueChange = { onUpdateSubtitleStyle(style.copy(fontSizeSp = it)) },
                            valueRange = 12f..36f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.secondary,
                                activeTrackColor = MaterialTheme.colorScheme.secondary
                            )
                        )

                        Text("Background opacity: ${(style.backgroundOpacity * 100).roundToInt()}%", color = Color(0xFF9AA4B2))
                        Slider(
                            value = style.backgroundOpacity,
                            onValueChange = { onUpdateSubtitleStyle(style.copy(backgroundOpacity = it)) },
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.secondary,
                                activeTrackColor = MaterialTheme.colorScheme.secondary
                            )
                        )

                        Text("Vertical position: ${style.bottomOffsetPercent.roundToInt()}%", color = Color(0xFF9AA4B2))
                        Slider(
                            value = style.bottomOffsetPercent,
                            onValueChange = { onUpdateSubtitleStyle(style.copy(bottomOffsetPercent = it)) },
                            valueRange = 2f..35f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.secondary,
                                activeTrackColor = MaterialTheme.colorScheme.secondary
                            )
                        )

                        Text("Sync delay: ${style.delayMs} ms", color = Color(0xFF9AA4B2))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onUpdateSubtitleStyle(style.copy(delayMs = style.delayMs - 500L)) }) {
                                Text("-0.5s")
                            }
                            OutlinedButton(onClick = { onUpdateSubtitleStyle(style.copy(delayMs = 0L)) }) {
                                Text("Reset")
                            }
                            OutlinedButton(onClick = { onUpdateSubtitleStyle(style.copy(delayMs = style.delayMs + 500L)) }) {
                                Text("+0.5s")
                            }
                        }

                        Text("Text color", color = Color(0xFF9AA4B2))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(
                                0xFFFFFFFFL to "White",
                                0xFFFFEB3BL to "Yellow",
                                0xFF22D3EEL to "Cyan",
                                0xFF86EFACL to "Green"
                            ).forEach { (argb, name) ->
                                val selected = style.textColorArgb == argb
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) Color.White.copy(alpha = 0.2f) else Color.Transparent)
                                        .clickable { onUpdateSubtitleStyle(style.copy(textColorArgb = argb)) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(name, color = Color(argb.toInt()), style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }

                        Text("Encoding (for Bengali/Hindi or older files)", color = Color(0xFF9AA4B2))
                        SubtitleParser.supportedCharsets.forEach { (code, desc) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onUpdateSubtitleStyle(style.copy(charsetName = code)) }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = style.charsetName == code, onClick = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(desc, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }

                    PlayerPanelType.SPEED -> {
                        val presets = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 2.5f, 3.0f)
                        presets.forEach { spd ->
                            TrackRow(
                                label = "${spd}x",
                                selected = kotlin.math.abs(uiState.speed - spd) < 0.01f,
                                onClick = {
                                    onSelectSpeed(spd)
                                    onDismiss()
                                }
                            )
                        }
                    }

                    PlayerPanelType.MORE -> {
                        Text("Loop video", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Button(
                            onClick = onToggleLoop,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (uiState.isLooping) MaterialTheme.colorScheme.primary else Color(0xFF232836)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (uiState.isLooping) "Loop: ON" else "Loop: OFF")
                        }

                        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                        Text("A-B Repeat", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = onSetRepeatA, modifier = Modifier.weight(1f)) {
                                Text(uiState.repeatAMs?.let { "A: ${FormatUtils.formatDuration(it)}" } ?: "Set A")
                            }
                            OutlinedButton(onClick = onSetRepeatB, modifier = Modifier.weight(1f)) {
                                Text(uiState.repeatBMs?.let { "B: ${FormatUtils.formatDuration(it)}" } ?: "Set B")
                            }
                            OutlinedButton(onClick = onClearRepeatAB) {
                                Text("Clear")
                            }
                        }

                        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                        Text("Sleep timer", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        uiState.sleepTimerRemainingMs?.let { rem ->
                            Text(
                                text = "Stops in ${FormatUtils.formatDuration(rem)}",
                                color = MaterialTheme.colorScheme.secondary,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(15 to "15m", 30 to "30m", 60 to "60m", 0 to "Off").forEach { (mins, label) ->
                                OutlinedButton(
                                    onClick = { onSetSleepTimer(if (mins == 0) null else mins) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(label)
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun TrackRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Color.White.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = if (selected) MaterialTheme.colorScheme.secondary else Color.White,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.secondary
            )
        }
    }
}
