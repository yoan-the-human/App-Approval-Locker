package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Elegant Natural Tones Dark Theme
private val DarkColorScheme = darkColorScheme(
    primary = NaturalPrimaryContainer, // Swap light and dark elements so it remains legible
    onPrimary = NaturalOnPrimaryContainer,
    primaryContainer = NaturalPrimary,
    onPrimaryContainer = NaturalOnPrimary,
    secondary = NaturalSecondary,
    onSecondary = NaturalOnSecondary,
    background = Color(0xFF131716), // Dark Moss Soil
    onBackground = Color(0xFFF0F5F2),
    surface = Color(0xFF1A1F1D),
    onSurface = Color(0xFFF0F5F2),
    surfaceVariant = Color(0xFF3F4946),
    onSurfaceVariant = Color(0xFFBEC9C6)
)

// Elegant Natural Tones Light Theme
private val LightColorScheme = lightColorScheme(
    primary = NaturalPrimary,
    onPrimary = NaturalOnPrimary,
    primaryContainer = NaturalPrimaryContainer,
    onPrimaryContainer = NaturalOnPrimaryContainer,
    secondary = NaturalSecondary,
    onSecondary = NaturalOnSecondary,
    secondaryContainer = NaturalSecondaryContainer,
    onSecondaryContainer = NaturalOnSecondaryContainer,
    background = NaturalBackground,
    onBackground = NaturalOnBackground,
    surface = NaturalSurface,
    onSurface = NaturalOnSurface,
    surfaceVariant = NaturalSurfaceVariant,
    onSurfaceVariant = NaturalOnSurfaceVariant
)

// Add specific color scheme additions if needed
val ColorScheme.slateBgColor: Color
    @Composable get() = Color(0xFF1E2422) // Organic sand grey accent for dark theme

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true, // Force to true by default
    dynamicColor: Boolean = false, // Set to false to strictly honor our custom Natural Tones aesthetic
    content: @Composable () -> Unit,
) {
    val colorScheme = DarkColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
