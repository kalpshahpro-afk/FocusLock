package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FocusLockDarkColorScheme = darkColorScheme(
    primary = ElectricIndigo,
    onPrimary = Color.White,
    primaryContainer = ElectricIndigoContainer,
    onPrimaryContainer = OnElectricIndigoContainer,
    secondary = SoftTeal,
    onSecondary = Color(0xFF06201E),
    secondaryContainer = SoftTealContainer,
    onSecondaryContainer = OnSoftTealContainer,
    tertiary = WarmAmber,
    onTertiary = Color(0xFF1F1605),
    tertiaryContainer = WarmAmberContainer,
    onTertiaryContainer = Color(0xFFFDE68A),
    background = CharcoalBackground,
    onBackground = TextPrimary,
    surface = CharcoalBackground,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedCardSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = CharcoalBackground,
    surfaceContainerLow = Color(0xFF13151B),
    surfaceContainer = ElevatedCardSurface,
    surfaceContainerHigh = SurfaceContainerHigh,
    surfaceContainerHighest = SurfaceContainerHighest,
    outline = SubtleOutline,
    outlineVariant = SubtleOutlineVariant,
    error = CoralDanger,
    onError = Color.White,
    errorContainer = CoralDangerContainer,
    onErrorContainer = OnCoralDangerContainer
)

val FocusLockShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun FocusLockTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = FocusLockDarkColorScheme,
        typography = FocusLockTypography,
        shapes = FocusLockShapes,
        content = content
    )
}
