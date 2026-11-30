package com.bookorbit.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.bookorbit.core.settings.AppFinish

private val referenceFinishes =
    mapOf(
        AppFinish.BRASS to Pair(0xFFD4B57E, 0xFF15120C),
        AppFinish.GOLD to Pair(0xFFEDD050, 0xFF121108),
        AppFinish.VELLUM to Pair(0xFFE1D8C7, 0xFF15140F),
        AppFinish.ELECTRUM to Pair(0xFFD6D986, 0xFF14140C),
        AppFinish.COPPER to Pair(0xFFEE8750, 0xFF190E0B),
        AppFinish.ROSE_GOLD to Pair(0xFFF29A90, 0xFF191111),
        AppFinish.GARNET to Pair(0xFFE84A77, 0xFF170A10),
        AppFinish.VERDIGRIS to Pair(0xFF44CDB2, 0xFF0D1715),
        AppFinish.MALACHITE to Pair(0xFF45CA77, 0xFF0B1711),
        AppFinish.STEEL_BLUE to Pair(0xFF66B4F0, 0xFF0C121C),
        AppFinish.LAPIS to Pair(0xFF7195FF, 0xFF0B0E1B),
        AppFinish.TITANIUM to Pair(0xFFC679F2, 0xFF140E1B),
        AppFinish.AMETHYST to Pair(0xFFAC82F3, 0xFF110E1C),
        AppFinish.SILVER to Pair(0xFFC4D1DD, 0xFF14191E),
        AppFinish.PEWTER to Pair(0xFFCBC9C0, 0xFF161511),
        AppFinish.GUNMETAL to Pair(0xFFAAB7BF, 0xFF14171B),
        AppFinish.NIELLO to Pair(0xFFBCC0CC, 0xFF101014),
        AppFinish.IRON_GALL to Pair(0xFFC6A6B7, 0xFF130F16),
        AppFinish.OBSIDIAN to Pair(0xFFADA399, 0xFF11100D),
    )

private fun referenceColors(
    base: ColorScheme,
    finish: AppFinish,
    dark: Boolean,
    dynamic: Boolean,
): ColorScheme {
    val palette = referenceFinishes[finish] ?: return base
    val accent = if (dark) Color(palette.first) else lerp(Color(palette.first), Color.Black, .5f)
    val bg = if (dark) Color(palette.second) else Color(0xFFFAF8F2)
    val fg = if (dark) Color(0xFFF4F0E8) else Color(0xFF211E19)
    val card =
        if (dark) lerp(lerp(bg, Color(palette.first), .055f), Color.White, .045f) else Color.White
    val selected = if (dark) lerp(bg, accent, .20f) else lerp(bg, accent, .12f)
    return base.copy(
        primary = if (dynamic) base.primary else accent,
        onPrimary = if (dynamic) base.onPrimary else if (dark) Color(0xFF080808) else Color.White,
        primaryContainer = if (dynamic) base.primaryContainer else selected,
        onPrimaryContainer = if (dynamic) base.onPrimaryContainer else if (dark) accent else fg,
        background = bg,
        onBackground = fg,
        surface = bg,
        onSurface = fg,
        onSurfaceVariant = lerp(fg, bg, .32f),
        surfaceContainerLowest = bg,
        surfaceContainerLow = card,
        surfaceContainer = card,
        surfaceContainerHigh = card,
        surfaceContainerHighest = card,
        surfaceVariant = card,
        outline = lerp(fg, bg, .55f),
        outlineVariant = lerp(bg, accent, .20f),
        secondary = accent,
        onSecondary = if (dark) Color.Black else Color.White,
    )
}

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
            else -> return referenceColors(base, finish, dark, dynamic)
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
