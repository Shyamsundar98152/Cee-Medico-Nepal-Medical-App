package com.example.core.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.core.datastore.AccentPreset
import com.example.core.datastore.ThemeMode

private val CeeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CeeMedicoTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentPreset: AccentPreset = AccentPreset.DEFAULT,
    content: @Composable () -> Unit
) {
    val isDark = when {
        accentPreset == AccentPreset.MIDNIGHT -> true
        accentPreset == AccentPreset.HIGH_CONTRAST -> true
        accentPreset == AccentPreset.FOLLOW_DEVICE -> isSystemInDarkTheme()
        themeMode == ThemeMode.SYSTEM -> isSystemInDarkTheme()
        themeMode == ThemeMode.LIGHT -> false
        else -> true
    }

    val (primary, primaryDark, accent) = when (accentPreset) {
        AccentPreset.DEFAULT, AccentPreset.FOLLOW_DEVICE -> Triple(
            CeeColors.PrimaryBlue,
            CeeColors.PrimaryDark,
            CeeColors.AccentBlue
        )
        AccentPreset.OCEAN -> Triple(
            CeeColors.OceanPrimary,
            CeeColors.OceanDark,
            CeeColors.OceanAccent
        )
        AccentPreset.EMERALD -> Triple(
            CeeColors.EmeraldPrimary,
            CeeColors.EmeraldDark,
            CeeColors.EmeraldAccent
        )
        AccentPreset.LAVENDER -> Triple(
            CeeColors.LavenderPrimary,
            CeeColors.LavenderDark,
            CeeColors.LavenderAccent
        )
        AccentPreset.MIDNIGHT -> Triple(
            CeeColors.MidnightPrimary,
            CeeColors.MidnightDark,
            CeeColors.MidnightAccent
        )
        AccentPreset.HIGH_CONTRAST -> Triple(
            CeeColors.HighContrastPrimary,
            CeeColors.PrimaryDark,
            CeeColors.HighContrastPrimary
        )
    }

    val colorScheme = when {
        accentPreset == AccentPreset.HIGH_CONTRAST -> darkColorScheme(
            primary = CeeColors.HighContrastPrimary,
            onPrimary = Color.Black,
            primaryContainer = Color(0xFF0A2540),
            onPrimaryContainer = CeeColors.HighContrastText,
            secondary = CeeColors.HighContrastPrimary,
            onSecondary = Color.Black,
            secondaryContainer = CeeColors.HighContrastSurfaceVariant,
            onSecondaryContainer = CeeColors.HighContrastText,
            tertiary = Color(0xFF4ADE80),
            onTertiary = Color.Black,
            background = CeeColors.HighContrastBackground,
            onBackground = CeeColors.HighContrastText,
            surface = CeeColors.HighContrastSurface,
            onSurface = CeeColors.HighContrastText,
            surfaceVariant = CeeColors.HighContrastSurfaceVariant,
            onSurfaceVariant = CeeColors.HighContrastTextSecondary,
            outline = CeeColors.HighContrastBorder,
            error = Color(0xFFFF6B6B),
            onError = Color.Black,
            errorContainer = Color(0xFF5F0B0B),
            onErrorContainer = Color.White
        )
        isDark -> darkColorScheme(
            primary = accent,
            onPrimary = Color(0xFF001E30),
            primaryContainer = primaryDark,
            onPrimaryContainer = Color(0xFFE0F2FE),
            secondary = accent,
            onSecondary = Color(0xFF001E30),
            secondaryContainer = CeeColors.DarkSurfaceVariant,
            onSecondaryContainer = Color(0xFFBAE6FD),
            tertiary = CeeColors.Success,
            onTertiary = Color.White,
            background = CeeColors.DarkBackground,
            onBackground = CeeColors.DarkTextPrimary,
            surface = CeeColors.DarkSurface,
            onSurface = CeeColors.DarkTextPrimary,
            surfaceVariant = CeeColors.DarkSurfaceVariant,
            onSurfaceVariant = CeeColors.DarkTextSecondary,
            outline = Color(0xFF334155),
            error = Color(0xFFF87171),
            onError = Color(0xFF450A0A),
            errorContainer = Color(0xFF7F1D1D),
            onErrorContainer = Color(0xFFFEE2E2)
        )
        else -> lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.14f),
            onPrimaryContainer = primaryDark,
            secondary = accent,
            onSecondary = Color.White,
            secondaryContainer = accent.copy(alpha = 0.14f),
            onSecondaryContainer = primaryDark,
            tertiary = CeeColors.Success,
            onTertiary = Color.White,
            background = CeeColors.LightBackground,
            onBackground = CeeColors.MainText,
            surface = CeeColors.SurfaceWhite,
            onSurface = CeeColors.MainText,
            surfaceVariant = Color(0xFFE8F4FD),
            onSurfaceVariant = CeeColors.SecondaryText,
            outline = CeeColors.MutedBorder,
            error = CeeColors.Error,
            onError = Color.White,
            errorContainer = CeeColors.ErrorContainer,
            onErrorContainer = Color(0xFF7F1D1D)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CeeTypography,
        shapes = CeeShapes,
        content = content
    )
}
