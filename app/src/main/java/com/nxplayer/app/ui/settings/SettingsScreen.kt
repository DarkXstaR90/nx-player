package com.nxplayer.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nxplayer.app.BuildConfig
import com.nxplayer.app.R
import com.nxplayer.app.domain.model.AppThemeMode
import com.nxplayer.app.domain.model.GestureToggles
import com.nxplayer.app.domain.model.OrientationMode
import com.nxplayer.app.domain.model.SubtitleStyle
import com.nxplayer.app.domain.model.UserPreferences
import com.nxplayer.app.domain.util.SubtitleParser

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    onThemeChange: (AppThemeMode) -> Unit,
    onOrientationChange: (OrientationMode) -> Unit,
    onSeekStepChange: (Int) -> Unit,
    onAutoplayChange: (Boolean) -> Unit,
    onBackgroundPlayChange: (Boolean) -> Unit,
    onGesturesChange: (GestureToggles) -> Unit,
    onSubtitleStyleChange: (SubtitleStyle) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showClearHistoryConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.nav_settings),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))
        }

        // Playback
        item {
            SectionTitle("Playback")
            SettingsCard {
                SwitchRow("Autoplay next video", preferences.autoplayNext, onAutoplayChange)
                SwitchRow("Background audio play", preferences.backgroundPlay, onBackgroundPlayChange)
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(
                        text = "Seek step: ${preferences.seekStepSeconds} seconds",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 30).forEach { step ->
                            OutlinedButton(onClick = { onSeekStepChange(step) }) {
                                Text(
                                    text = "${step}s",
                                    color = if (preferences.seekStepSeconds == step) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Orientation
        item {
            SectionTitle("Orientation")
            SettingsCard {
                OrientationMode.entries.forEach { mode ->
                    RadioRow(
                        label = mode.label,
                        selected = preferences.orientationMode == mode,
                        onClick = { onOrientationChange(mode) }
                    )
                }
            }
        }

        // Gestures
        item {
            SectionTitle("Gestures")
            val g = preferences.gestureToggles
            SettingsCard {
                SwitchRow("Left swipe brightness", g.brightnessSwipe) { onGesturesChange(g.copy(brightnessSwipe = it)) }
                SwitchRow("Right swipe volume", g.volumeSwipe) { onGesturesChange(g.copy(volumeSwipe = it)) }
                SwitchRow("Horizontal swipe seek", g.horizontalSeek) { onGesturesChange(g.copy(horizontalSeek = it)) }
                SwitchRow("Double-tap seek / play", g.doubleTapSeek) { onGesturesChange(g.copy(doubleTapSeek = it)) }
                SwitchRow("Pinch zoom & pan", g.pinchZoom) { onGesturesChange(g.copy(pinchZoom = it)) }
                SwitchRow("Long-press 2× speed", g.longPressSpeed) { onGesturesChange(g.copy(longPressSpeed = it)) }
            }
        }

        // Subtitles encoding default
        item {
            SectionTitle("Subtitles default encoding")
            val s = preferences.subtitleStyle
            SettingsCard {
                SubtitleParser.supportedCharsets.take(4).forEach { (code, label) ->
                    RadioRow(
                        label = label,
                        selected = s.charsetName == code,
                        onClick = { onSubtitleStyleChange(s.copy(charsetName = code)) }
                    )
                }
            }
        }

        // Appearance / Theme
        item {
            SectionTitle(stringResource(R.string.settings_appearance))
            SettingsCard {
                RadioRow(stringResource(R.string.theme_dark), preferences.themeMode == AppThemeMode.DARK) {
                    onThemeChange(AppThemeMode.DARK)
                }
                RadioRow(stringResource(R.string.theme_amoled), preferences.themeMode == AppThemeMode.AMOLED) {
                    onThemeChange(AppThemeMode.AMOLED)
                }
                RadioRow(stringResource(R.string.theme_light), preferences.themeMode == AppThemeMode.LIGHT) {
                    onThemeChange(AppThemeMode.LIGHT)
                }
            }
        }

        // History
        item {
            SectionTitle("History")
            SettingsCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showClearHistoryConfirm = true }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Clear watch history & resume positions",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        // About & Licenses
        item {
            SectionTitle(stringResource(R.string.settings_about))
            SettingsCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        stringResource(R.string.settings_offline_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Decoder note: Hardware & AndroidX Media3 codecs enabled. Optional FFmpeg extension (LGPLv2.1+) can be bundled when building with AC3/EAC3/DTS requirements.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showClearHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirm = false },
            title = { Text("Clear history?") },
            text = { Text("This removes all saved resume positions and Continue Watching entries.") },
            confirmButton = {
                TextButton(onClick = {
                    onClearHistory()
                    showClearHistoryConfirm = false
                }) { Text("Clear", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            content()
        }
    }
}

@Composable
private fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
