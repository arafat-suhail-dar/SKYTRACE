package com.arafat.skytrace.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.arafat.skytrace.data.model.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = SkyBlueLight,
    onPrimary = DeepNavy,
    primaryContainer = NavyElevated,
    onPrimaryContainer = SkyBlueSoft,
    secondary = SkyBlue,
    onSecondary = DeepNavy,
    secondaryContainer = ColorTokens.DarkChip,
    onSecondaryContainer = PureWhite,
    background = DeepNavy,
    onBackground = PureWhite,
    surface = NavyPrimary,
    onSurface = PureWhite,
    surfaceVariant = NavyCardDark,
    onSurfaceVariant = SubtleGrey,
    outline = NavyBorderDark,
    outlineVariant = ColorTokens.DarkDivider,
    error = OfflineCoral,
    onError = PureWhite
)

private val LightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = PureWhite,
    primaryContainer = SkyBlueSoft,
    onPrimaryContainer = NavyPrimary,
    secondary = SkyBlueDeep,
    onSecondary = PureWhite,
    secondaryContainer = SoftGreySurface,
    onSecondaryContainer = NavyPrimary,
    background = IceBackground,
    onBackground = NavyPrimary,
    surface = PureWhite,
    onSurface = NavyPrimary,
    surfaceVariant = SoftGreySurface,
    onSurfaceVariant = SlateText,
    outline = SlateBorder,
    outlineVariant = ColorTokens.LightDivider,
    error = OfflineCoral,
    onError = PureWhite
)

private object ColorTokens {
    val DarkChip = androidx.compose.ui.graphics.Color(0xFF1A365D)
    val DarkDivider = androidx.compose.ui.graphics.Color(0xFF172D4B)
    val LightDivider = androidx.compose.ui.graphics.Color(0xFFE2E8F0)
}

private val SkytraceShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SkytraceTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = colorScheme.surface.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SkytraceTypography,
        shapes = SkytraceShapes,
        content = content
    )
}
