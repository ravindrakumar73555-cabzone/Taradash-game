package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SparkQuestColorScheme = darkColorScheme(
    primary = SunGold,
    onPrimary = StarlightIndigo,
    primaryContainer = SunGoldDark,
    onPrimaryContainer = MintCream,
    secondary = AquaMint,
    onSecondary = MidnightPlum,
    secondaryContainer = AquaDeep,
    onSecondaryContainer = MintCream,
    tertiary = CoralPop,
    onTertiary = MintCream,
    tertiaryContainer = CoralDeep,
    onTertiaryContainer = MintCream,
    background = MidnightPlum,
    onBackground = MintCream,
    surface = TwilightCard,
    onSurface = MintCream,
    surfaceVariant = TwilightCardElevated,
    onSurfaceVariant = SoftLavender,
    outline = TwilightBorder,
    error = CoralPop,
    onError = MintCream
)

val SparkQuestShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun SparkQuestTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SparkQuestColorScheme,
        typography = AppTypography,
        shapes = SparkQuestShapes,
        content = content
    )
}
