package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CoinMintLightColors = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = MintSoft,
    onPrimaryContainer = EmeraldDeep,
    secondary = AmberGold,
    onSecondary = SlateInk,
    secondaryContainer = AmberLight,
    onSecondaryContainer = AmberDeep,
    tertiary = UsdtTeal,
    onTertiary = Color.White,
    background = BgLight,
    onBackground = SlateInk,
    surface = SurfaceWhite,
    onSurface = SlateInk,
    surfaceVariant = MintSurface,
    onSurfaceVariant = SlateMuted,
    outline = SlateBorder,
    outlineVariant = SlateBorder,
    error = ErrorCrimson,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = ErrorCrimson,
)

private val CoinMintDarkColors = darkColorScheme(
    primary = EmeraldBright,
    onPrimary = Color(0xFF042F22),
    primaryContainer = Color(0xFF064E3B),
    onPrimaryContainer = MintSoft,
    secondary = AmberGold,
    onSecondary = Color(0xFF2B1B00),
    secondaryContainer = Color(0xFF452D00),
    onSecondaryContainer = AmberLight,
    tertiary = UsdtTeal,
    onTertiary = Color(0xFF002119),
    background = BgDark,
    onBackground = MintTextDark,
    surface = SurfaceDark,
    onSurface = MintTextDark,
    surfaceVariant = SurfaceDarkElevated,
    onSurfaceVariant = SlateMutedDark,
    outline = BorderDark,
    outlineVariant = BorderDark,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFECACA),
)

val CoinMintShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CoinMintTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) CoinMintDarkColors else CoinMintLightColors,
        typography = Typography,
        shapes = CoinMintShapes,
        content = content
    )
}
