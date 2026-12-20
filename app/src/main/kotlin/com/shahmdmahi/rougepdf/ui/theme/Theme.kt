package com.shahmdmahi.rougepdf.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT,
}

private val LightColorScheme = lightColorScheme(
    primary = RougeColors.LightPrimary,
    onPrimary = RougeColors.LightOnPrimary,
    primaryContainer = RougeColors.LightPrimaryContainer,
    onPrimaryContainer = RougeColors.LightOnPrimaryContainer,
    secondary = RougeColors.LightSecondary,
    onSecondary = RougeColors.LightOnSecondary,
    secondaryContainer = RougeColors.LightSecondaryContainer,
    onSecondaryContainer = RougeColors.LightOnSecondaryContainer,
    background = RougeColors.LightBackground,
    onBackground = RougeColors.LightOnBackground,
    surface = RougeColors.LightSurface,
    onSurface = RougeColors.LightOnSurface,
    surfaceVariant = RougeColors.LightSurfaceVariant,
    onSurfaceVariant = RougeColors.LightOnSurfaceVariant,
    outline = RougeColors.LightOutline,
    outlineVariant = RougeColors.LightOutlineVariant,
    error = RougeColors.LightError,
    onError = RougeColors.LightOnError,
)

private val DarkColorScheme = darkColorScheme(
    primary = RougeColors.DarkPrimary,
    onPrimary = RougeColors.DarkOnPrimary,
    primaryContainer = RougeColors.DarkPrimaryContainer,
    onPrimaryContainer = RougeColors.DarkOnPrimaryContainer,
    secondary = RougeColors.DarkSecondary,
    onSecondary = RougeColors.DarkOnSecondary,
    secondaryContainer = RougeColors.DarkSecondaryContainer,
    onSecondaryContainer = RougeColors.DarkOnSecondaryContainer,
    background = RougeColors.DarkBackground,
    onBackground = RougeColors.DarkOnBackground,
    surface = RougeColors.DarkSurface,
    onSurface = RougeColors.DarkOnSurface,
    surfaceVariant = RougeColors.DarkSurfaceVariant,
    onSurfaceVariant = RougeColors.DarkOnSurfaceVariant,
    outline = RougeColors.DarkOutline,
    outlineVariant = RougeColors.DarkOutlineVariant,
    error = RougeColors.DarkError,
    onError = RougeColors.DarkOnError,
)

private val RougeShapes = Shapes(
    small = RougeRadii.Small,
    medium = RougeRadii.Medium,
    large = RougeRadii.Large,
)

@Composable
fun RougePdfTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme

        else -> LightColorScheme
    }
    val locale = LocalConfiguration.current.locales.get(0)
    val isBengali = locale?.language?.equals("bn", ignoreCase = true) == true

    MaterialTheme(
        colorScheme = colorScheme,
        typography = rougeTypography(useBengaliFont = isBengali),
        shapes = RougeShapes,
        content = content,
    )
}
