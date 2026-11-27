package com.bookorbit.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val DarkColors =
    darkColorScheme(
        primary = Accent,
        onPrimary = Color(0xFF211B38),
        primaryContainer = Color(0xFF28243E),
        onPrimaryContainer = Color(0xFFEAE3FF),
        secondary = Color(0xFFA9B6C8),
        onSecondary = Color(0xFF16202E),
        secondaryContainer = Color(0xFF2B3646),
        onSecondaryContainer = Color(0xFFDCE6F3),
        tertiary = Color(0xFFFFB070),
        onTertiary = Color(0xFF3A1A00),
        tertiaryContainer = Color(0xFF5A2E0B),
        onTertiaryContainer = Color(0xFFFFDCC2),
        background = Background,
        onBackground = TextPrimary,
        surface = Surface,
        onSurface = TextPrimary,
        surfaceVariant = Color(0xFF26262A),
        onSurfaceVariant = Color(0xFFB0B0B8),
        surfaceContainerLowest = Background,
        surfaceContainerLow = Color(0xFF131315),
        surfaceContainer = Color(0xFF1A1A1D),
        surfaceContainerHigh = Color(0xFF222226),
        surfaceContainerHighest = Color(0xFF2A2A2E),
        outline = Color(0xFF6E727C),
        outlineVariant = Border,
        error = ErrorRed,
    )

private val LightColors =
    lightColorScheme(
        primary = Color(0xFF6358A8),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE7E1F7),
        onPrimaryContainer = Color(0xFF29204D),
        secondary = Color(0xFF475569),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE2E8F0),
        onSecondaryContainer = Color(0xFF1E293B),
        tertiary = Color(0xFFB4531A),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFBE3D3),
        onTertiaryContainer = Color(0xFF4A1D05),
        background = LightBackground,
        onBackground = LightTextPrimary,
        surface = LightSurface,
        onSurface = LightTextPrimary,
        surfaceVariant = Color(0xFFECEEF2),
        onSurfaceVariant = LightTextSecondary,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF3F5F8),
        surfaceContainer = Color(0xFFEEF1F6),
        surfaceContainerHigh = Color(0xFFE8ECF2),
        surfaceContainerHighest = Color(0xFFE1E6EE),
        outline = Color(0xFF8A8F99),
        outlineVariant = LightBorder,
        error = ErrorRed,
    )

@Composable
fun BookOrbitTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    /** Use the wallpaper-derived Material You palette instead of BookOrbit's (Android 12+ only). */
    dynamicColor: Boolean = false,
    finish: com.bookorbit.core.settings.AppFinish = com.bookorbit.core.settings.AppFinish.ORBIT,
    content: @Composable () -> Unit,
) {
    val colorScheme =
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            darkTheme -> DarkColors
            else -> LightColors
        }
    val finishedColors = finishColors(colorScheme, finish, darkTheme, dynamicColor)
    MaterialTheme(
        colorScheme = finishedColors,
        typography = BookOrbitTypography,
        shapes =
            androidx.compose.material3.Shapes(
                extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                medium = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                large = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
            ),
    ) {
        // Surface establishes the app background and the default LocalContentColor (onBackground),
        // so bare Text() renders in the foreground color instead of the Material default black.
        Surface(
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) {
            androidx.compose.foundation.layout.Box {
                OrbitBackdrop(finish)
                content()
            }
        }
    }
}

internal fun appFinishPreview(finish: com.bookorbit.core.settings.AppFinish, dark: Boolean) =
    finishColors(if (dark) DarkColors else LightColors, finish, dark, false)
