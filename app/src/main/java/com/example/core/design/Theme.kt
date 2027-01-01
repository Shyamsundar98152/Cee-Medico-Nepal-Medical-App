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
    accentPreset: AccentPreset = AccentPreset.OCEAN_BLUE,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val (primary, primaryDark, accent) = when (accentPreset) {
        AccentPreset.OCEAN_BLUE -> Triple(
            CeeColors.PrimaryBlue,
            CeeColors.PrimaryDark,
            CeeColors.AccentBlue
        )
        AccentPreset.MEDICAL_TEAL -> Triple(
            CeeColors.TealPrimary,
            CeeColors.TealDark,
            CeeColors.TealAccent
        )
        AccentPreset.INDIGO_NAVY -> Triple(
            CeeColors.IndigoPrimary,
            CeeColors.IndigoDark,
            CeeColors.IndigoAccent
        )
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color(0xFF001E30),
            primaryContainer = primaryDark,
            onPrimaryContainer = Color(0xFFE0F2FE),
            secondary = CeeColors.AccentBlue,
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
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = CeeColors.SoftBlueContainer,
            onPrimaryContainer = CeeColors.SoftBlueText,
            secondary = accent,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE0F2FE),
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
