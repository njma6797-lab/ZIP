package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val NegmDarkColorScheme =
  darkColorScheme(
    primary = NeonCyan,
    onPrimary = ObsidianBg,
    primaryContainer = DeepAzure,
    onPrimaryContainer = TextPrimary,
    secondary = ElectricBlue,
    onSecondary = TextPrimary,
    secondaryContainer = ObsidianElevated,
    onSecondaryContainer = NeonCyan,
    tertiary = EmeraldSuccess,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorderCyan,
    outlineVariant = GlassBorderSubtle,
    error = CrimsonError,
    onError = TextPrimary,
  )

@Composable
fun NegmBuilderTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = NegmDarkColorScheme,
    typography = NegmTypography,
    content = content,
  )
}
