package com.novelsavage.quickrec.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val QuickRecDarkScheme = darkColorScheme(
    primary = TextPrimary,
    onPrimary = PureBlack,
    primaryContainer = SurfaceMuted,
    onPrimaryContainer = TextPrimary,
    secondary = RecordRed,
    onSecondary = TextPrimary,
    tertiary = ActiveGreen,
    onTertiary = PureBlack,
    background = PureBlack,
    onBackground = TextPrimary,
    surface = SheetBlack,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    error = RecordRed,
    onError = TextPrimary,
    errorContainer = RecordRedMuted,
    onErrorContainer = TextPrimary,
)

@Composable
fun QuickRecTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = QuickRecDarkScheme,
        typography = Typography,
        content = content,
    )
}
