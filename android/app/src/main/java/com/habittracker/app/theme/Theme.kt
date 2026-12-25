package com.habittracker.app.theme

import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

/** Every role is set, so no stock Material purple shows up in pickers, menus or switches. */
private val LightColorScheme = lightColorScheme(
    primary = CobaltBlue,
    onPrimary = CobaltLabel,
    primaryContainer = BlueTint,
    onPrimaryContainer = CobaltBlue,
    secondary = CobaltBlue,
    onSecondary = CobaltLabel,
    secondaryContainer = BlueTint,
    onSecondaryContainer = CobaltBlue,
    tertiary = CobaltBlue,
    onTertiary = CobaltLabel,
    tertiaryContainer = BlueTint,
    onTertiaryContainer = CobaltBlue,
    background = WallpaperTheme.options.first().groundColor,
    onBackground = PrimaryText,
    surface = CardSurface,
    onSurface = PrimaryText,
    surfaceVariant = FieldSurface,
    onSurfaceVariant = SecondaryText,
    surfaceTint = CardSurface,
    surfaceContainerLowest = CardSurface,
    surfaceContainerLow = CardSurface,
    surfaceContainer = CardSurface,
    surfaceContainerHigh = CardSurface,
    surfaceContainerHighest = FieldSurface,
    error = NegativeRed,
    onError = CobaltLabel,
    errorContainer = RedTint,
    onErrorContainer = NegativeRed,
    outline = TrackSurface,
    outlineVariant = Hairline
)

private val AppTypography = Typography(
    displayLarge = AppType.Figure,
    displayMedium = AppType.Figure,
    displaySmall = AppType.Figure,
    headlineLarge = AppType.Title,
    headlineMedium = AppType.Title,
    headlineSmall = AppType.Heading,
    titleLarge = AppType.Heading,
    titleMedium = AppType.Section,
    titleSmall = AppType.LabelStrong,
    bodyLarge = AppType.Body,
    bodyMedium = AppType.Label,
    bodySmall = AppType.Caption,
    labelLarge = AppType.Button,
    labelMedium = AppType.Caption,
    labelSmall = AppType.Caption
)

@Composable
fun HabitTrackerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LightColorScheme, typography = AppTypography) {
        CompositionLocalProvider(
            LocalContentColor provides PrimaryText,
            LocalTextSelectionColors provides TextSelectionColors(
                handleColor = CobaltBlue,
                backgroundColor = CobaltBlue.copy(alpha = 0.22f)
            ),
            content = content
        )
    }
}
