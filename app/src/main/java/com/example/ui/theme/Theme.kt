package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryPurple,
    onPrimary = OnPrimaryPurple,
    primaryContainer = PrimaryPurpleContainer,
    onPrimaryContainer = OnPrimaryPurpleContainer,
    secondary = SecondaryRose,
    onSecondary = Color(0xFF601410),
    secondaryContainer = AccentPurpleContainer,
    onSecondaryContainer = OnPrimaryPurpleContainer,
    tertiary = StatusSuccess,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnBackground,
    surfaceVariant = DarkCardSurface,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkBorderOutline
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryPurpleContainer,
    onPrimary = Color.White,
    primaryContainer = OnPrimaryPurpleContainer,
    onPrimaryContainer = OnPrimaryPurple,
    secondary = SecondaryRose,
    onSecondary = Color.Black,
    secondaryContainer = LightCardSurface,
    onSecondaryContainer = LightOnBackground,
    tertiary = StatusSuccess,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnBackground,
    surfaceVariant = LightCardSurface,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = DarkBorderOutline
)

@Composable
fun MeetSyncTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

