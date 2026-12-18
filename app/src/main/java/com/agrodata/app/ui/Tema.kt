package com.agrodata.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val VerdeCampo = Color(0xFF1F5A2E)
val VerdeNoite = Color(0xFF1E3323)

private val Claro = lightColorScheme(
    primary = VerdeCampo, onPrimary = Color.White,
    primaryContainer = Color(0xFFE3EEDC), onPrimaryContainer = Color(0xFF142016),
    secondary = Color(0xFFF2C230), onSecondary = Color(0xFF1B1400),
    secondaryContainer = Color(0xFFE3EEDC), onSecondaryContainer = Color(0xFF142016),
    background = Color(0xFFF4F6EF), onBackground = Color(0xFF142016),
    surface = Color.White, onSurface = Color(0xFF142016),
    surfaceVariant = Color(0xFFE3EEDC), onSurfaceVariant = Color(0xFF5B6B5C),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFAFBF7),
    surfaceContainer = Color(0xFFF0F3EB), surfaceContainerHigh = Color(0xFFEAEFE4),
    surfaceContainerHighest = Color(0xFFE4EADD),
    outline = Color(0xFFB9C4B3), outlineVariant = Color(0xFFD9E0D3),
    error = Color(0xFFB3261E),
)

private val Escuro = darkColorScheme(
    primary = Color(0xFF8FD19E), onPrimary = Color(0xFF0F1A12),
    primaryContainer = VerdeNoite, onPrimaryContainer = Color(0xFFE6EFE3),
    secondary = Color(0xFFF2C230), onSecondary = Color(0xFF1B1400),
    secondaryContainer = Color(0xFF2F4A34), onSecondaryContainer = Color(0xFFE6EFE3),
    background = Color(0xFF0F1A12), onBackground = Color(0xFFE6EFE3),
    surface = Color(0xFF172619), onSurface = Color(0xFFE6EFE3),
    surfaceVariant = VerdeNoite, onSurfaceVariant = Color(0xFF9FB39F),
    surfaceContainerLowest = Color(0xFF0B140D), surfaceContainerLow = Color(0xFF132016),
    surfaceContainer = Color(0xFF172619), surfaceContainerHigh = Color(0xFF1C2E1F),
    surfaceContainerHighest = Color(0xFF223725),
    outline = Color(0xFF3A523E), outlineVariant = Color(0xFF2A3D2D),
    error = Color(0xFFFF8A80),
)

@Composable
fun AgroTema(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Escuro else Claro, content = content)
}
