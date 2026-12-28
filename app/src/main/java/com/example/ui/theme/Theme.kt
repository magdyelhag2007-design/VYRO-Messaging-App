package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val VyroDarkColorScheme = darkColorScheme(
    primary = VyroEmeraldLight,
    onPrimary = Color(0xFF042217),
    primaryContainer = VyroEmeraldContainerDark,
    onPrimaryContainer = Color(0xFFC6F9E2),
    secondary = VyroTealAccentLight,
    onSecondary = Color(0xFF042625),
    secondaryContainer = VyroTealContainerDark,
    onSecondaryContainer = Color(0xFFA7F3EE),
    tertiary = VyroAmber,
    onTertiary = Color(0xFF1F1600),
    background = DarkBackground,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkMuted,
    surfaceContainer = DarkSurfaceContainer,
    outline = DarkOutline,
    outlineVariant = Color(0xFF1C3328),
    error = VyroCoralDark,
    onError = Color(0xFF3A000A)
)

private val VyroLightColorScheme = lightColorScheme(
    primary = VyroEmerald,
    onPrimary = Color.White,
    primaryContainer = VyroEmeraldContainerLight,
    onPrimaryContainer = VyroEmeraldDeep,
    secondary = VyroTealAccent,
    onSecondary = Color.White,
    secondaryContainer = VyroTealContainerLight,
    onSecondaryContainer = Color(0xFF054B48),
    tertiary = VyroAmber,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightInkMuted,
    surfaceContainer = LightSurfaceContainer,
    outline = LightOutline,
    outlineVariant = Color(0xFFD9EAE0),
    error = VyroCoral,
    onError = Color.White
)

private val VyroShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VyroTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isArabic: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) VyroDarkColorScheme else VyroLightColorScheme
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = vyroTypography(isArabic),
            shapes = VyroShapes,
            content = content
        )
    }
}
