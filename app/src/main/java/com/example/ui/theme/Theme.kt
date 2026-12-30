package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.example.R
import com.example.core.ThemeMode

val PlusJakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val HindSiliguri = FontFamily(
    Font(R.font.hind_siliguri, FontWeight.Normal),
    Font(R.font.hind_siliguri, FontWeight.Medium),
    Font(R.font.hind_siliguri, FontWeight.SemiBold),
    Font(R.font.hind_siliguri, FontWeight.Bold),
)

val AppDisplayFont = PlusJakartaSans
val AppBodyFont = HindSiliguri

private val DarkColors = darkColorScheme(
    primary = EmeraldDarkPrimary,
    onPrimary = Color(0xFF0C1912),
    primaryContainer = EmeraldDarkContainer,
    onPrimaryContainer = MintHighlight,
    secondary = EmeraldAccent,
    onSecondary = Color(0xFF0C1912),
    secondaryContainer = GraphiteSurface,
    onSecondaryContainer = PlatinumText,
    tertiary = StatusInfo,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF1B2E42),
    onTertiaryContainer = Color(0xFFD9EAFC),
    background = GraphiteBg,
    onBackground = PlatinumText,
    surface = GraphiteCard,
    onSurface = PlatinumText,
    surfaceVariant = GraphiteSurface,
    onSurfaceVariant = PlatinumMuted,
    outline = DarkBorder,
    outlineVariant = Color(0xFF233329),
    error = StatusError,
    onError = Color.White,
    errorContainer = Color(0xFF471F1F),
    onErrorContainer = Color(0xFFFCE4E4),
)

private val LightColors = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldSoft,
    onPrimaryContainer = DeepEmerald,
    secondary = EmeraldAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB8EBCF),
    onSecondaryContainer = DeepEmerald,
    tertiary = StatusInfo,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE5EFFA),
    onTertiaryContainer = Color(0xFF1E436D),
    background = LightBackground,
    onBackground = LightMainText,
    surface = LightMainCard,
    onSurface = LightMainText,
    surfaceVariant = LightSecondarySurface,
    onSurfaceVariant = LightSecondaryText,
    outline = LightBorder,
    outlineVariant = Color(0xFFD6E5DB),
    error = StatusError,
    onError = Color.White,
    errorContainer = RoseSoft,
    onErrorContainer = Color(0xFF7A2424),
)

val CoinMintTypography = Typography(
    displaySmall = TextStyle(fontFamily = AppDisplayFont, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 40.sp),
    headlineLarge = TextStyle(fontFamily = AppDisplayFont, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 34.sp),
    headlineMedium = TextStyle(fontFamily = AppDisplayFont, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = AppDisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = AppBodyFont, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontFamily = AppBodyFont, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = AppBodyFont, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = AppBodyFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = AppBodyFont, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = AppDisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, lineHeight = 14.sp),
)

val CoinMintShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun CoinMintTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = if (useDark) DarkColors else LightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !useDark
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !useDark
            }
        }
    }
    MaterialTheme(
        colorScheme = colors,
        typography = CoinMintTypography,
        shapes = CoinMintShapes,
        content = {
            CompositionLocalProvider(LocalContentColor provides colors.onBackground) {
                content()
            }
        },
    )
}
