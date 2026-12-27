package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    SYSTEM("System Default")
}

data class NexExtendedColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val cardBorder: Color,
    val isDark: Boolean
)

private val LightExtendedColors = NexExtendedColors(
    success = NexSuccess,
    successContainer = NexSuccessContainerLight,
    warning = NexWarning,
    warningContainer = NexWarningContainerLight,
    cardBorder = LightOutlineVariant,
    isDark = false
)

private val DarkExtendedColors = NexExtendedColors(
    success = NexSuccess,
    successContainer = NexSuccessContainerDark,
    warning = NexWarning,
    warningContainer = NexWarningContainerDark,
    cardBorder = DarkOutlineVariant,
    isDark = true
)

val LocalNexColors = staticCompositionLocalOf { LightExtendedColors }

private val NexLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE8FF),
    onPrimaryContainer = Color(0xFF28107A),
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6F0FF),
    onSecondaryContainer = Color(0xFF0A3270),
    tertiary = NexSuccess,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = NexError,
    onError = Color.White,
    errorContainer = NexErrorContainerLight,
    onErrorContainer = Color(0xFF7A1212)
)

private val NexDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2C1E63),
    onPrimaryContainer = Color(0xFFE8DFFF),
    secondary = DarkSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF152D5C),
    onSecondaryContainer = Color(0xFFD6E6FF),
    tertiary = NexSuccess,
    onTertiary = Color.White,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = NexError,
    onError = Color.White,
    errorContainer = NexErrorContainerDark,
    onErrorContainer = Color(0xFFFFD6D6)
)

val NexWalletShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object NexTheme {
    val colors: NexExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalNexColors.current
}

/**
 * NexWallet Material 3 Theme.
 * First launch strictly defaults to ThemeMode.LIGHT.
 */
@Composable
fun NexWalletTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) NexDarkColorScheme else NexLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalNexColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NexWalletTypography,
            shapes = NexWalletShapes,
            content = content
        )
    }
}
