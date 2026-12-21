package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class GlassTokens(
    val isDark: Boolean,
    val fillStart: Color,
    val fillEnd: Color,
    val borderTop: Color,
    val borderBottom: Color,
    val chipFill: Color,
    val navBarFill: Color,
    val navPillFill: Color,
    val subtleDivider: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val tertiaryText: Color,
    val accentBlue: Color,
    val cardTintBlue: Color
)

private val LightGlassTokens = GlassTokens(
    isDark = false,
    fillStart = FrostLightStart,
    fillEnd = FrostLightEnd,
    borderTop = FrostLightBorderTop,
    borderBottom = FrostLightBorderBottom,
    chipFill = FrostLightChip,
    navBarFill = Color(0xCCFFFFFF),
    navPillFill = Color(0x220A84FF),
    subtleDivider = Color(0x1F0F1C2E),
    primaryText = SlateInk,
    secondaryText = SlateSecondary,
    tertiaryText = SlateTertiary,
    accentBlue = SkyPrimary,
    cardTintBlue = Color(0x330A84FF)
)

private val DarkGlassTokens = GlassTokens(
    isDark = true,
    fillStart = FrostDarkStart,
    fillEnd = FrostDarkEnd,
    borderTop = FrostDarkBorderTop,
    borderBottom = FrostDarkBorderBottom,
    chipFill = FrostDarkChip,
    navBarFill = Color(0xCC122038),
    navPillFill = Color(0x385AC8FA),
    subtleDivider = Color(0x28FFFFFF),
    primaryText = DarkInk,
    secondaryText = DarkSecondary,
    tertiaryText = DarkTertiary,
    accentBlue = SkyPrimaryLight,
    cardTintBlue = Color(0x385AC8FA)
)

val LocalGlassTokens = staticCompositionLocalOf { LightGlassTokens }

private val LightColors = lightColorScheme(
    primary = SkyPrimary,
    onPrimary = Color.White,
    primaryContainer = SkyContainer,
    onPrimaryContainer = OnSkyContainer,
    secondary = MemberMint,
    onSecondary = Color.White,
    background = SurfaceLightBase,
    onBackground = SlateInk,
    surface = Color(0xD9FFFFFF),
    onSurface = SlateInk,
    surfaceVariant = Color(0xB3EBF3FC),
    onSurfaceVariant = SlateSecondary,
    error = DangerCoral,
    onError = Color.White,
    outline = Color(0x330F1C2E)
)

private val DarkColors = darkColorScheme(
    primary = SkyPrimaryLight,
    onPrimary = Color(0xFF002347),
    primaryContainer = Color(0xFF153A63),
    onPrimaryContainer = Color(0xFFD6E9FF),
    secondary = MemberMint,
    onSecondary = Color(0xFF00291D),
    background = SurfaceDarkBase,
    onBackground = DarkInk,
    surface = Color(0xB315233B),
    onSurface = DarkInk,
    surfaceVariant = Color(0x991E304F),
    onSurfaceVariant = DarkSecondary,
    error = DangerCoral,
    onError = Color.White,
    outline = Color(0x33FFFFFF)
)

val SoraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun SoraHomeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val glassTokens = if (darkTheme) DarkGlassTokens else LightGlassTokens

    CompositionLocalProvider(LocalGlassTokens provides glassTokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SoraTypography,
            shapes = SoraShapes,
            content = content
        )
    }
}
