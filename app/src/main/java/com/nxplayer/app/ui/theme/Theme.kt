package com.nxplayer.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nxplayer.app.domain.model.AppThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = NxPrimary,
    onPrimary = Color.White,
    secondary = NxAccent,
    onSecondary = NxBackground,
    background = NxBackground,
    onBackground = NxText,
    surface = NxSurface,
    onSurface = NxText,
    surfaceVariant = NxSurfaceElevated,
    onSurfaceVariant = NxMutedText,
    error = NxError,
    onError = Color.White
)

private val AmoledColorScheme = darkColorScheme(
    primary = NxPrimary,
    onPrimary = Color.White,
    secondary = NxAccent,
    onSecondary = NxAmoledBackground,
    background = NxAmoledBackground,
    onBackground = NxText,
    surface = NxAmoledSurface,
    onSurface = NxText,
    surfaceVariant = NxAmoledSurfaceElevated,
    onSurfaceVariant = NxMutedText,
    error = NxError,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = NxPrimary,
    onPrimary = Color.White,
    secondary = NxAccent,
    onSecondary = NxLightText,
    background = NxLightBackground,
    onBackground = NxLightText,
    surface = NxLightSurface,
    onSurface = NxLightText,
    surfaceVariant = NxLightSurfaceElevated,
    onSurfaceVariant = NxLightMutedText,
    error = NxError,
    onError = Color.White
)

private val NxShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(28.dp)
)

@Composable
fun NxPlayerTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        AppThemeMode.DARK -> DarkColorScheme
        AppThemeMode.AMOLED -> AmoledColorScheme
        AppThemeMode.LIGHT -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NxTypography,
        shapes = NxShapes,
        content = content
    )
}
