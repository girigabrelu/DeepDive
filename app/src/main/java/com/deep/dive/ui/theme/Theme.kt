package com.deep.dive.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DeepDiveColorScheme = darkColorScheme(
    primary = SoftTeal,
    onPrimary = DeepNavyBg,
    primaryContainer = SoftTealDim,
    onPrimaryContainer = SoftMint,
    secondary = SoftMint,
    onSecondary = DeepNavyBg,
    secondaryContainer = SoftMintDim,
    onSecondaryContainer = SoftMint,
    background = DeepNavyBg,
    onBackground = TextPrimary,
    surface = NavySurface,
    onSurface = TextPrimary,
    surfaceVariant = NavyCard,
    onSurfaceVariant = TextSecondary,
    outline = NavyBorder,
    outlineVariant = NavyBorderStrong,
    error = StatusError,
    onError = DeepNavyBg,
    errorContainer = StatusErrorDim,
    onErrorContainer = StatusError
)

@Composable
fun DeepDiveTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DeepDiveColorScheme,
        typography = DeepDiveTypography,
        content = content
    )
}
