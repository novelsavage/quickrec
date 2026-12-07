package com.novelsavage.quickrec.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val QuickRecLightScheme = lightColorScheme(
    primary = InkPrimary,
    onPrimary = PaperBackground,
    primaryContainer = CardMutedSurface,
    onPrimaryContainer = InkPrimary,
    secondary = InfoBlue,
    onSecondary = CardSurface,
    secondaryContainer = InfoBlueContainer,
    onSecondaryContainer = InfoBlue,
    tertiary = RecordRed,
    onTertiary = CardSurface,
    tertiaryContainer = RecordRedContainer,
    onTertiaryContainer = RecordRedOnContainer,
    background = PaperBackground,
    onBackground = InkPrimary,
    surface = CardSurface,
    onSurface = InkPrimary,
    surfaceVariant = CardMutedSurface,
    onSurfaceVariant = InkSecondary,
    outline = OutlineHairline,
    error = RecordRed,
    onError = CardSurface,
    errorContainer = RecordRedContainer,
    onErrorContainer = RecordRedOnContainer,
)

@Composable
fun QuickRecTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = QuickRecLightScheme,
        typography = Typography,
        content = content,
    )
}
