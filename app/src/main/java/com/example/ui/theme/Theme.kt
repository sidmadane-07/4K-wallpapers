package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val PinspirationLightColorScheme = lightColorScheme(
    primary = CrimsonPrimary,
    onPrimary = PureWhite,
    primaryContainer = CrimsonSoftContainer,
    onPrimaryContainer = CrimsonDeep,
    secondary = ObsidianBlack,
    onSecondary = PureWhite,
    secondaryContainer = WarmMist,
    onSecondaryContainer = ObsidianBlack,
    tertiary = AmberGold,
    onTertiary = PureWhite,
    background = PureWhite,
    onBackground = ObsidianBlack,
    surface = PureWhite,
    onSurface = ObsidianBlack,
    surfaceVariant = SoftAlabaster,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = SoftAlabaster,
    surfaceContainer = WarmMist,
    surfaceContainerHigh = HairlineLight,
    outline = HairlineLight,
    outlineVariant = WarmMist,
    error = CrimsonDeep,
    onError = PureWhite
)

private val PinspirationDarkColorScheme = darkColorScheme(
    primary = CrimsonDarkAccent,
    onPrimary = PureWhite,
    primaryContainer = CrimsonDarkContainer,
    onPrimaryContainer = CrimsonSoftContainer,
    secondary = PureWhite,
    onSecondary = ObsidianBlack,
    secondaryContainer = DarkSurfaceElevated,
    onSecondaryContainer = DarkOnSurface,
    tertiary = AmberGold,
    onTertiary = ObsidianBlack,
    background = DarkCanvas,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkOnSurfaceMuted,
    surfaceContainerLowest = DarkCanvas,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceElevated,
    surfaceContainerHigh = DarkHairline,
    outline = DarkHairline,
    outlineVariant = DarkSurfaceElevated,
    error = CrimsonDarkAccent,
    onError = ObsidianBlack
)

val PinspirationShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PinspirationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) PinspirationDarkColorScheme else PinspirationLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PinspirationTypography,
        shapes = PinspirationShapes,
        content = content
    )
}
