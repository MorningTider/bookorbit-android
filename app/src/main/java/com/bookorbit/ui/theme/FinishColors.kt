package com.bookorbit.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.bookorbit.core.settings.AppFinish

internal fun finishColors(
    base: ColorScheme,
    finish: AppFinish,
    dark: Boolean,
    dynamic: Boolean,
): ColorScheme {
    val (accent, background, surface) =
        when (finish) {
            AppFinish.ORBIT -> return base
            AppFinish.PAPER ->
                if (dark) Triple(0xFFE0C997, 0xFF171510, 0xFF25221B)
                else Triple(0xFF705B32, 0xFFFAF4E7, 0xFFF1E8D7)
            AppFinish.FOREST ->
                if (dark) Triple(0xFFA3D4B1, 0xFF0D1712, 0xFF1A2920)
                else Triple(0xFF336449, 0xFFF3F8F1, 0xFFE5EFE3)
            AppFinish.MIDNIGHT ->
                if (dark) Triple(0xFFABC7F5, 0xFF080F1C, 0xFF142238)
                else Triple(0xFF345C91, 0xFFF1F5FD, 0xFFE0E9F7)
        }
    val bg = Color(background)
    val card = Color(surface)
    val fg = if (dark) Color(0xFFF1F1EA) else Color(0xFF20241F)
    return base.copy(
        primary = if (dynamic) base.primary else Color(accent),
        onPrimary = if (dynamic) base.onPrimary else if (dark) bg else Color.White,
        primaryContainer = if (dynamic) base.primaryContainer else card,
        onPrimaryContainer = if (dynamic) base.onPrimaryContainer else fg,
        background = bg,
        onBackground = fg,
        surface = bg,
        onSurface = fg,
        surfaceContainerLowest = bg,
        surfaceContainerLow = card,
        surfaceContainer = card,
        surfaceContainerHigh = card,
        surfaceContainerHighest = card,
        surfaceVariant = card,
    )
}
