package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val ExpressiveDarkColorScheme = darkColorScheme(
    primary = ElectricVioletLight,
    onPrimary = DeepVioletOnPrimary,
    primaryContainer = ElectricVioletContainer,
    onPrimaryContainer = ElectricVioletOnContainer,
    secondary = MintTealLight,
    onSecondary = DeepTealOnSecondary,
    secondaryContainer = MintTealContainer,
    onSecondaryContainer = MintTealOnContainer,
    tertiary = SoftCoralLight,
    onTertiary = DeepCoralOnTertiary,
    tertiaryContainer = SoftCoralContainer,
    onTertiaryContainer = SoftCoralOnContainer,
    background = DarkObsidianBackground,
    onBackground = DarkOnSurface,
    surface = DarkObsidianSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceContainerHigh,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
)

private val ExpressiveLightColorScheme = lightColorScheme(
    primary = ExpressiveVioletPrimary,
    onPrimary = ExpressiveVioletOnPrimary,
    primaryContainer = ExpressiveVioletContainer,
    onPrimaryContainer = ExpressiveVioletOnContainer,
    secondary = ExpressiveTealSecondary,
    onSecondary = ExpressiveTealOnSecondary,
    secondaryContainer = ExpressiveTealContainer,
    onSecondaryContainer = ExpressiveTealOnContainer,
    tertiary = ExpressiveCoralTertiary,
    onTertiary = ExpressiveCoralOnTertiary,
    tertiaryContainer = ExpressiveCoralContainer,
    onTertiaryContainer = ExpressiveCoralOnContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceContainerHigh,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
)

val GitPulseShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Immutable
data class DiffColorPalette(
    val addedBg: Color,
    val addedFg: Color,
    val removedBg: Color,
    val removedFg: Color,
    val headerBg: Color,
    val headerFg: Color,
)

val LocalDiffColors = staticCompositionLocalOf {
    DiffColorPalette(
        addedBg = DiffAddedBgDark,
        addedFg = DiffAddedFgDark,
        removedBg = DiffRemovedBgDark,
        removedFg = DiffRemovedFgDark,
        headerBg = DiffHeaderBgDark,
        headerFg = DiffHeaderFgDark,
    )
}

@Composable
fun GitPulseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> ExpressiveDarkColorScheme
        else -> ExpressiveLightColorScheme
    }

    val diffPalette = if (darkTheme) {
        DiffColorPalette(
            addedBg = DiffAddedBgDark,
            addedFg = DiffAddedFgDark,
            removedBg = DiffRemovedBgDark,
            removedFg = DiffRemovedFgDark,
            headerBg = DiffHeaderBgDark,
            headerFg = DiffHeaderFgDark,
        )
    } else {
        DiffColorPalette(
            addedBg = DiffAddedBgLight,
            addedFg = DiffAddedFgLight,
            removedBg = DiffRemovedBgLight,
            removedFg = DiffRemovedFgLight,
            headerBg = DiffHeaderBgLight,
            headerFg = DiffHeaderFgLight,
        )
    }

    CompositionLocalProvider(LocalDiffColors provides diffPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GitPulseTypography,
            shapes = GitPulseShapes,
            content = content,
        )
    }
}
