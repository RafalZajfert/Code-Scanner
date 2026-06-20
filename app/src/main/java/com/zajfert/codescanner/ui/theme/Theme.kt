package com.zajfert.codescanner.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val MonochromeColorScheme = lightColorScheme(
    primary = InkBlack,
    onPrimary = InkWhite,
    secondary = InkBlack,
    onSecondary = InkWhite,
    tertiary = InkBlack,
    onTertiary = InkWhite,
    background = InkWhite,
    onBackground = InkBlack,
    surface = InkWhite,
    onSurface = InkBlack,
    surfaceVariant = InkBlack,
    onSurfaceVariant = InkWhite,
    outline = InkBlack,
    outlineVariant = InkBlack,
)

@Composable
fun CodeScannerTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = MonochromeColorScheme,
        typography = Typography,
        content = content,
    )
}

