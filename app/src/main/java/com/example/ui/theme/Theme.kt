package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ArenaDarkColorScheme = darkColorScheme(
    primary = ChungBright,
    onPrimary = InkPrimary,
    primaryContainer = ChungContainer,
    onPrimaryContainer = InkPrimary,
    secondary = GoldAmber,
    onSecondary = ArenaVoid,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = GoldAmberSoft,
    tertiary = HongBright,
    onTertiary = InkPrimary,
    tertiaryContainer = HongContainer,
    onTertiaryContainer = InkPrimary,
    background = ArenaVoid,
    onBackground = InkPrimary,
    surface = ArenaSurface,
    onSurface = InkPrimary,
    surfaceVariant = ArenaSurfaceElevated,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = ArenaVoid,
    surfaceContainerLow = ArenaSurface,
    surfaceContainer = ArenaSurfaceElevated,
    surfaceContainerHigh = ArenaSurfaceHigh,
    surfaceContainerHighest = ArenaBorder,
    outline = ArenaBorder,
    outlineVariant = ArenaBorderSubtle,
    error = CriticalRed,
    onError = InkPrimary,
    errorContainer = CriticalRedDeep,
    onErrorContainer = InkPrimary,
)

val ArenaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun TkdScoreTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ArenaDarkColorScheme,
        typography = TkdTypography,
        shapes = ArenaShapes,
        content = content,
    )
}
