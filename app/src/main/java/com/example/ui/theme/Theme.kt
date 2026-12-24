package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SjivoDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = TextOnCyan,
    primaryContainer = CyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = SapphireBlue,
    onSecondary = Color.White,
    secondaryContainer = SapphireContainer,
    onSecondaryContainer = Color(0xFFBFDBFE),
    tertiary = KirinAmber,
    onTertiary = Color(0xFF231600),
    tertiaryContainer = KirinAmberContainer,
    onTertiaryContainer = Color(0xFFFDE68A),
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurfaceVariant,
    surfaceContainerHigh = SlateSurfaceHigh,
    surfaceContainerHighest = Color(0xFF283856),
    outline = OutlineBright,
    outlineVariant = OutlineSubtle,
    error = RoseError,
    onError = Color.White,
    errorContainer = RoseContainer,
    onErrorContainer = Color(0xFFFECDD3)
)

private val SjivoLightColorScheme = lightColorScheme(
    primary = CyanPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = Color(0xFF003642),
    secondary = SapphireLight,
    onSecondary = Color.White,
    secondaryContainer = SapphireContainerLight,
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = AmberLight,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = Color(0xFF451A03),
    background = IceBg,
    onBackground = TextPrimaryLight,
    surface = WhiteSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = MistSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = WhiteSurface,
    surfaceContainerLow = Color(0xFFF8FAFE),
    surfaceContainer = MistSurfaceVariant,
    surfaceContainerHigh = MistSurfaceHigh,
    surfaceContainerHighest = Color(0xFFD0DBEE),
    outline = Color(0xFF8AA0C4),
    outlineVariant = LightOutline,
    error = Color(0xFFBE123C),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Color(0xFF4C0519)
)

val SjivoShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun SjivoOSTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) SjivoDarkColorScheme else SjivoLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = SjivoTypography,
        shapes = SjivoShapes,
        content = content
    )
}
