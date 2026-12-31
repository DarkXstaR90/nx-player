package com.nxplayer.app.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nxplayer.app.domain.model.AppThemeMode
import com.nxplayer.app.domain.model.GestureToggles
import com.nxplayer.app.domain.model.OrientationMode
import com.nxplayer.app.domain.model.SortOption
import com.nxplayer.app.domain.model.SubtitleStyle
import com.nxplayer.app.domain.model.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.nxDataStore: DataStore<Preferences> by preferencesDataStore(name = "nx_player_prefs")

@Singleton
class UserPreferencesRepository @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ORIENTATION_MODE = stringPreferencesKey("orientation_mode")
        val SEEK_STEP_SEC = intPreferencesKey("seek_step_sec")
        val AUTOPLAY_NEXT = booleanPreferencesKey("autoplay_next")
        val BACKGROUND_PLAY = booleanPreferencesKey("background_play")
        val IS_GRID_LAYOUT = booleanPreferencesKey("is_grid_layout")
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val SORT_ASC = booleanPreferencesKey("sort_asc")

        // Gestures
        val GESTURE_BRIGHTNESS = booleanPreferencesKey("gesture_brightness")
        val GESTURE_VOLUME = booleanPreferencesKey("gesture_volume")
        val GESTURE_HORIZONTAL_SEEK = booleanPreferencesKey("gesture_horizontal_seek")
        val GESTURE_DOUBLE_TAP = booleanPreferencesKey("gesture_double_tap")
        val GESTURE_PINCH = booleanPreferencesKey("gesture_pinch")
        val GESTURE_LONG_PRESS = booleanPreferencesKey("gesture_long_press")

        // Subtitles
        val SUB_FONT_SIZE = floatPreferencesKey("sub_font_size")
        val SUB_TEXT_COLOR = longPreferencesKey("sub_text_color")
        val SUB_BG_OPACITY = floatPreferencesKey("sub_bg_opacity")
        val SUB_BOTTOM_OFFSET = floatPreferencesKey("sub_bottom_offset")
        val SUB_DELAY_MS = longPreferencesKey("sub_delay_ms")
        val SUB_CHARSET = stringPreferencesKey("sub_charset")
    }

    val preferences: Flow<UserPreferences> = context.nxDataStore.data.map { prefs ->
        UserPreferences(
            themeMode = AppThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            orientationMode = OrientationMode.fromKey(prefs[Keys.ORIENTATION_MODE]),
            seekStepSeconds = prefs[Keys.SEEK_STEP_SEC] ?: 10,
            gestureToggles = GestureToggles(
                brightnessSwipe = prefs[Keys.GESTURE_BRIGHTNESS] ?: true,
                volumeSwipe = prefs[Keys.GESTURE_VOLUME] ?: true,
                horizontalSeek = prefs[Keys.GESTURE_HORIZONTAL_SEEK] ?: true,
                doubleTapSeek = prefs[Keys.GESTURE_DOUBLE_TAP] ?: true,
                pinchZoom = prefs[Keys.GESTURE_PINCH] ?: true,
                longPressSpeed = prefs[Keys.GESTURE_LONG_PRESS] ?: true
            ),
            subtitleStyle = SubtitleStyle(
                fontSizeSp = prefs[Keys.SUB_FONT_SIZE] ?: 18f,
                textColorArgb = prefs[Keys.SUB_TEXT_COLOR] ?: 0xFFFFFFFFL,
                backgroundOpacity = prefs[Keys.SUB_BG_OPACITY] ?: 0.55f,
                bottomOffsetPercent = prefs[Keys.SUB_BOTTOM_OFFSET] ?: 8f,
                delayMs = prefs[Keys.SUB_DELAY_MS] ?: 0L,
                charsetName = prefs[Keys.SUB_CHARSET] ?: "UTF-8"
            ),
            autoplayNext = prefs[Keys.AUTOPLAY_NEXT] ?: true,
            backgroundPlay = prefs[Keys.BACKGROUND_PLAY] ?: false,
            isGridLayout = prefs[Keys.IS_GRID_LAYOUT] ?: false,
            sortOption = SortOption.fromKey(prefs[Keys.SORT_OPTION]),
            sortAscending = prefs[Keys.SORT_ASC] ?: true
        )
    }

    val themeMode: Flow<AppThemeMode> = preferences.map { it.themeMode }

    suspend fun setThemeMode(mode: AppThemeMode) = edit { it[Keys.THEME_MODE] = mode.storageKey }
    suspend fun setOrientationMode(mode: OrientationMode) = edit { it[Keys.ORIENTATION_MODE] = mode.storageKey }
    suspend fun setSeekStepSeconds(seconds: Int) = edit { it[Keys.SEEK_STEP_SEC] = seconds.coerceIn(5, 60) }
    suspend fun setAutoplayNext(enabled: Boolean) = edit { it[Keys.AUTOPLAY_NEXT] = enabled }
    suspend fun setBackgroundPlay(enabled: Boolean) = edit { it[Keys.BACKGROUND_PLAY] = enabled }
    suspend fun setGridLayout(isGrid: Boolean) = edit { it[Keys.IS_GRID_LAYOUT] = isGrid }
    suspend fun setSortOption(option: SortOption, ascending: Boolean) = edit {
        it[Keys.SORT_OPTION] = option.storageKey
        it[Keys.SORT_ASC] = ascending
    }

    suspend fun updateGestures(toggles: GestureToggles) = edit {
        it[Keys.GESTURE_BRIGHTNESS] = toggles.brightnessSwipe
        it[Keys.GESTURE_VOLUME] = toggles.volumeSwipe
        it[Keys.GESTURE_HORIZONTAL_SEEK] = toggles.horizontalSeek
        it[Keys.GESTURE_DOUBLE_TAP] = toggles.doubleTapSeek
        it[Keys.GESTURE_PINCH] = toggles.pinchZoom
        it[Keys.GESTURE_LONG_PRESS] = toggles.longPressSpeed
    }

    suspend fun updateSubtitleStyle(style: SubtitleStyle) = edit {
        it[Keys.SUB_FONT_SIZE] = style.fontSizeSp.coerceIn(12f, 36f)
        it[Keys.SUB_TEXT_COLOR] = style.textColorArgb
        it[Keys.SUB_BG_OPACITY] = style.backgroundOpacity.coerceIn(0f, 1f)
        it[Keys.SUB_BOTTOM_OFFSET] = style.bottomOffsetPercent.coerceIn(2f, 35f)
        it[Keys.SUB_DELAY_MS] = style.delayMs.coerceIn(-30_000L, 30_000L)
        it[Keys.SUB_CHARSET] = style.charsetName
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.nxDataStore.edit(block)
    }
}
